package com.lightz.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.AtomicFile
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.core.preferences.*
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private fun wallpaper(context: Context) = AtomicFile(File(context.noBackupFilesDir, "schedule-background.jpg"))

private var wallpaperRevision by mutableIntStateOf(0)

@Synchronized
fun clearWallpaper(context: Context) {
    wallpaper(context).delete()
    wallpaperRevision++
}

private suspend fun readWallpaper(context: Context): Bitmap? = withContext(Dispatchers.IO) {
    try {
        wallpaper(context).openRead().use { BitmapFactory.decodeStream(it) }
    } catch (_: java.io.IOException) {
        null
    }
}

private suspend fun decodePhoto(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val scale = minOf(1f, 1920f / maxOf(info.size.width, info.size.height))
        decoder.setTargetSize((info.size.width * scale).roundToInt().coerceAtLeast(1),
            (info.size.height * scale).roundToInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

private data class Crop(val zoom: Float = 1f, val horizontal: Float = 0.5f, val vertical: Float = 0.5f) {
    fun bounds(bitmap: Bitmap, ratio: Float): Pair<IntOffset, IntSize> {
        val width = (minOf(bitmap.width.toFloat(), bitmap.height * ratio) / zoom).roundToInt().coerceAtLeast(1)
        val height = (minOf(bitmap.height.toFloat(), bitmap.width / ratio) / zoom).roundToInt().coerceAtLeast(1)
        val left = ((bitmap.width - width) * horizontal).roundToInt()
        val top = ((bitmap.height - height) * vertical).roundToInt()
        return IntOffset(left, top) to IntSize(width, height)
    }
}

private const val PortraitRatio = 9f / 16f

@Synchronized
private fun writeWallpaper(context: Context, bitmap: Bitmap, crop: Crop, revision: Int) {
    check(wallpaperRevision == revision)
    val (offset, size) = crop.bounds(bitmap, PortraitRatio)
    val result = Bitmap.createBitmap(bitmap, offset.x, offset.y, size.width, size.height)
    val file = wallpaper(context)
    val stream = file.startWrite()
    try {
        check(result.compress(Bitmap.CompressFormat.JPEG, 90, stream))
        file.finishWrite(stream)
        wallpaperRevision++
    } catch (failure: Exception) {
        file.failWrite(stream)
        throw failure
    }
}

@Composable
internal fun ScheduleWallpaper(prefs: UiPrefs) {
    val context = LocalContext.current
    key(wallpaperRevision) {
        val bitmap by produceState<Bitmap?>(null) { value = readWallpaper(context) }
        bitmap?.let { WallpaperImage(it, prefs, Crop()) }
    }
}

@Composable
private fun WallpaperImage(bitmap: Bitmap, prefs: UiPrefs, crop: Crop) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val page = LightZTheme.colors.page
    Canvas(Modifier.fillMaxSize().background(page).blur(prefs.backgroundBlur.dp)) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val (offset, sourceSize) = crop.bounds(bitmap, size.width / size.height)
        drawImage(image, srcOffset = offset, srcSize = sourceSize,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = prefs.backgroundOpacity)
        drawRect(page.copy(alpha = prefs.backgroundScrim))
    }
}

@Composable
fun AppearanceScreen(prefs: UiPrefs, save: (UiPrefs) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(prefs.normalized()) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var changed by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf(Crop()) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val revision = remember { wallpaperRevision }
    LaunchedEffect(context) {
        image = readWallpaper(context)
        busy = false
    }
    BackHandler { if (!busy) back() }
    fun perform(message: String, operation: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                operation()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                error = message
            } finally {
                busy = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) perform("无法读取这张图片，请重新选择。") {
            image = decodePhoto(context, uri)
            crop = Crop()
            changed = true
        }
    }
    Column(Modifier.fillMaxSize().background(LightZTheme.colors.page)) {
        LightZTopBar("课表外观", start = { BarAction("取消", !busy, back) }, end = {
            BarAction("保存", !busy) {
                val selected = image
                val selection = crop
                val value = draft
                perform("未能保存外观，请检查可用空间后重试。") {
                    if (changed) withContext(Dispatchers.IO) {
                        if (selected == null) clearWallpaper(context) else writeWallpaper(context, selected, selection, revision)
                    }
                    save(value)
                    back()
                }
            }
        })
        error?.let { Text(it, Modifier.padding(12.dp), color = LightZTheme.colors.danger) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            SectionLabel("课表背景")
            GroupCard {
                if (busy) Text("正在处理图片…", Modifier.padding(18.dp), color = LightZTheme.colors.title)
                image?.let { photo ->
                    Box(Modifier.align(Alignment.CenterHorizontally).padding(12.dp).width(162.dp)
                        .aspectRatio(PortraitRatio).clip(RoundedCornerShape(8.dp))) {
                        WallpaperImage(photo, draft, crop)
                    }
                    if (changed) {
                        Adjust("缩放", crop.zoom, 1f..3f) { crop = crop.copy(zoom = it) }
                        Adjust("横向取景", crop.horizontal) { crop = crop.copy(horizontal = it) }
                        Adjust("纵向取景", crop.vertical) { crop = crop.copy(vertical = it) }
                    }
                    Adjust("不透明度", draft.backgroundOpacity) { draft = draft.copy(backgroundOpacity = it) }
                    Adjust("模糊", draft.backgroundBlur, 0f..30f) { draft = draft.copy(backgroundBlur = it) }
                    Adjust("遮罩", draft.backgroundScrim) { draft = draft.copy(backgroundScrim = it) }
                }
                if (!busy) {
                    ListRow(if (image == null) "选择图片" else "更换图片", "仅在本机保留裁剪后的图片，退出账号时清除。") {
                        try {
                            picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                        } catch (_: android.content.ActivityNotFoundException) {
                            error = "未找到系统图片选择器。"
                        }
                    }
                    if (image != null) ListRow("移除背景") {
                        image = null
                        changed = true
                    }
                }
            }
            StyleSettings(draft) { draft = it }
        }
    }
}

@Composable
private fun StyleSettings(prefs: UiPrefs, change: (UiPrefs) -> Unit) {
    SectionLabel("界面")
    GroupCard {
        Options("深浅模式", prefs.darkMode, DarkMode.SYSTEM to "跟随系统", DarkMode.LIGHT to "浅色", DarkMode.DARK to "深色") {
            change(prefs.copy(darkMode = it))
        }
        Options("周末", prefs.showWeekend, true to "始终显示", false to "有课时显示") { change(prefs.copy(showWeekend = it)) }
        Options("桌面组件隐私", prefs.showWidgetDetails, false to "隐藏课程详情", true to "显示课程详情") {
            change(prefs.copy(showWidgetDetails = it))
        }
        Options("布局密度", prefs.density, GridDensity.COMPACT to "紧凑", GridDensity.STANDARD to "标准", GridDensity.COMFORTABLE to "宽松") {
            change(prefs.copy(density = it))
        }
    }
    SectionLabel("课程块")
    GroupCard {
        Options("显示内容", prefs.courseTextMode, CourseTextMode.NAME_ROOM to "名称与教室", CourseTextMode.NAME_TEACHER to "名称与教师",
            CourseTextMode.NAME_ONLY to "仅名称", CourseTextMode.ROOM_ONLY to "仅教室") { change(prefs.copy(courseTextMode = it)) }
        Options("边框", prefs.blockBorder, BlockBorder.NONE to "无", BlockBorder.SOLID to "实线", BlockBorder.DASHED to "虚线") {
            change(prefs.copy(blockBorder = it))
        }
        Options("正在上课的描边", prefs.liveOutlineEnabled, true to "开启", false to "关闭") { change(prefs.copy(liveOutlineEnabled = it)) }
        if (prefs.liveOutlineEnabled) {
            Adjust("线宽", prefs.liveOutlineWidth.toFloat(), 1f..5f, steps = 3) { change(prefs.copy(liveOutlineWidth = it.roundToInt())) }
        }
        Options("配色", prefs.colorMode, CourseColorMode.COLORFUL to "多色", CourseColorMode.SINGLE to "统一灰蓝") {
            change(prefs.copy(colorMode = it))
        }
        if (prefs.colorMode == CourseColorMode.COLORFUL) {
            Options("色板", prefs.palettePreset, CoursePalettePreset.PASTEL to "柔和", CoursePalettePreset.CANDY to "糖果", CoursePalettePreset.VIVID to "鲜明") {
                change(prefs.copy(palettePreset = it))
            }
            Adjust("明度", prefs.paletteBrightness.toFloat(), -50f..50f) { change(prefs.copy(paletteBrightness = it.roundToInt())) }
        }
    }
}

@Composable
private fun <Value> Options(label: String, current: Value, vararg choices: Pair<Value, String>, choose: (Value) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(label, color = LightZTheme.colors.title, fontSize = 14.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
            choices.forEach { (value, title) ->
                val active = value == current
                val source = remember { MutableInteractionSource() }
                val colors = LightZTheme.colors
                Box(Modifier.heightIn(min = 48.dp)
                    .background(if (active || source.pressed()) colors.course else colors.card, RoundedCornerShape(6.dp))
                    .selectable(active, source, null, role = Role.RadioButton) { choose(value) }
                    .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(if (active) "✓ $title" else title, color = if (active) colors.accent else colors.body, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun Adjust(label: String, value: Float, range: ClosedFloatingPointRange<Float> = 0f..1f, steps: Int = 0, change: (Float) -> Unit) {
    val display = if (range.endInclusive <= 3f) "${(value * 100).roundToInt()}%" else value.roundToInt().toString()
    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text("$label · $display", color = LightZTheme.colors.title, fontSize = 14.sp)
        Slider(value, change, Modifier.semantics { contentDescription = label }, valueRange = range, steps = steps)
    }
}
