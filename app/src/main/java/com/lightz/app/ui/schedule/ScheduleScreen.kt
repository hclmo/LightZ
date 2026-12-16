package com.lightz.app.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppUiState
import com.lightz.app.platform.roomOrPending
import com.lightz.app.platform.sessionWeekdayName
import com.lightz.app.platform.sessionTimeLabel
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.core.plans.PlanColor
import com.lightz.core.preferences.BlockBorder
import com.lightz.core.preferences.CourseColorMode
import com.lightz.core.preferences.CourseTextMode
import com.lightz.core.preferences.GridDensity
import com.lightz.core.preferences.UiPrefs
import com.lightz.core.schedule.Session
import com.lightz.core.widgets.WidgetSchedule

private val Palettes = mapOf(
    "CANDY" to listOf(0xFFE8EEF8, 0xFFFCE8E6, 0xFFEAF6E9, 0xFFFFF4D9, 0xFFF0E8F8, 0xFFE4F5F5),
    "PASTEL" to listOf(0xFFE9EFF7, 0xFFF7EAE9, 0xFFEBF4EA, 0xFFF8F2E4, 0xFFF1ECF7, 0xFFE8F4F4),
    "VIVID" to listOf(0xFFD6E4FA, 0xFFFAD8D5, 0xFFD6EFD4, 0xFFFCE8C0, 0xFFE4D6FA, 0xFFD2EFEF),
)

@Composable
private fun blockColors(session: Session, prefs: UiPrefs, dark: Boolean): Pair<Color, Color> {
    val colors = LightZTheme.colors
    val base = if (prefs.colorMode == CourseColorMode.SINGLE) {
        colors.course
    } else {
        val plan = session.color?.let { PlanColor.of(it) }
        val argb = plan?.argb ?: run {
            val palette = Palettes[prefs.palettePreset.name] ?: Palettes.getValue("CANDY")
            palette[(session.courseName.hashCode().let { if (it < 0) -it else it }) % palette.size].toLong()
        }
        val c = Color(argb)
        val brightness = (prefs.paletteBrightness / 100f).coerceIn(-0.5f, 0.5f)
        val adjusted = if (brightness >= 0f) lerp(c, Color.White, brightness) else lerp(c, Color.Black, -brightness)
        if (dark) lerp(adjusted, Color(0xFF202226), 0.65f) else adjusted
    }
    val text = if (dark) Color(0xFFF0F0F1) else lerp(base, Color.Black, 0.72f)
    return base to text
}

private fun clusterSessions(sessions: List<Session>): List<List<Session>> {
    val out = mutableListOf<MutableList<Session>>()
    for (session in sessions.sortedWith(compareBy({ it.startUnit }, { it.endUnit }))) {
        val last = out.lastOrNull()
        if (last != null && session.startUnit <= last.maxOf { it.endUnit }) {
            last += session
        } else {
            out += mutableListOf(session)
        }
    }
    return out
}

@Composable
fun ScheduleScreen(
    state: AppUiState,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSemester: () -> Unit,
    onOverview: () -> Unit,
    onOpenSlot: (List<Session>) -> Unit,
    onAddPlan: (Int, Int) -> Unit,
) {
    val term = state.currentTerm
    val prefs = state.prefs
    val colors = LightZTheme.colors
    val dark = colors.page.luminance() < 0.5f
    val days = if (prefs.showWeekend) 7 else 5
    val rowCount = state.periods.size.takeIf { it > 0 } ?: 10
    val cellHeight = when (prefs.density) {
        GridDensity.COMPACT -> 50.dp
        GridDensity.STANDARD -> 58.dp
        GridDensity.COMFORTABLE -> 66.dp
    }
    val dayWidth = when (prefs.density) {
        GridDensity.COMPACT -> 54.dp
        GridDensity.STANDARD -> 62.dp
        GridDensity.COMFORTABLE -> 70.dp
    }
    val weekLabel = when {
        term == null -> "设置学期"
        state.week in term.weekIndices -> WidgetSchedule.weekLabel(state.week)
        else -> WidgetSchedule.weekLabel(state.week).ifBlank { "第 ${state.week} 周" }
    }

    Column(Modifier.fillMaxSize().background(colors.page)) {
        LightZTopBar(
            title = weekLabel,
            start = {
                BarAction(
                    "上一周",
                    enabled = term != null && (state.week - 1) in term.weekIndices,
                    onClick = onPrevWeek,
                )
            },
            end = {
                BarAction(
                    "下一周",
                    enabled = term != null && (state.week + 1) in term.weekIndices,
                    onClick = onNextWeek,
                )
            },
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarAction("学期", onClick = onSemester)
            BarAction("总览", onClick = onOverview)
            BarAction(if (state.syncing) "同步中" else "刷新", enabled = !state.syncing, onClick = onRefresh)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 22.dp),
        ) {
            if (term == null) {
                Column(Modifier.padding(12.dp)) {
                    NoticeCard("还没有可显示的课表。连接教务并同步后，这里按教学周排列课程、节次、地点与同节冲突；点空格可添加自定义日程。")
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("连接教务", enabled = !state.syncing, onClick = onConnect)
                }
                return@Column
            }
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(Modifier.width(36.dp)) {
                    HeaderCell("节次", 34.dp)
                    for (period in 1..rowCount) {
                        val info = state.periods.firstOrNull { it.indexNo == period }
                        Box(Modifier.width(36.dp).height(cellHeight), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$period", color = colors.title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                if (info != null && prefs.density != GridDensity.COMPACT) {
                                    Text(info.startText, color = colors.muted, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
                for (weekday in 1..days) {
                    Column(Modifier.width(dayWidth)) {
                        HeaderCell(sessionWeekdayName(weekday), 34.dp)
                        val daySessions = state.weekSessions.filter { it.weekday == weekday }
                        val clusters = clusterSessions(daySessions)
                        val covered = daySessions.flatMap { it.startUnit..it.endUnit }.toSet()
                        Box(Modifier.width(dayWidth).height((cellHeight.value * rowCount).dp)) {
                            Column(Modifier.fillMaxSize()) {
                                for (period in 1..rowCount) {
                                    val free = period !in covered
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(cellHeight)
                                            .padding(1.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (free) colors.page else colors.card)
                                            .then(
                                                if (free) Modifier.clickable { onAddPlan(weekday, period) }
                                                else Modifier,
                                            ),
                                    )
                                }
                            }
                            clusters.forEach { cluster ->
                                val start = cluster.minOf { it.startUnit }.coerceIn(1, rowCount)
                                val end = cluster.maxOf { it.endUnit }.coerceIn(start, rowCount)
                                val first = cluster.first()
                                val live = cluster.any { it.id in state.day?.currentIds.orEmpty() }
                                val (background, textColor) = blockColors(first, prefs, dark)
                                val borderColor = when {
                                    live && prefs.liveOutlineEnabled -> colors.accent
                                    prefs.blockBorder == BlockBorder.NONE -> Color.Transparent
                                    else -> colors.line
                                }
                                val borderWidth = if (live && prefs.liveOutlineEnabled) (prefs.liveOutlineWidth / 1.5f).coerceAtLeast(1f).dp else 1.dp
                                val label = blockLabel(cluster, prefs, cellHeight)
                                Box(
                                    Modifier
                                        .offset(y = cellHeight * (start - 1).toFloat() + 2.dp)
                                        .width(dayWidth)
                                        .height(cellHeight * (end - start + 1).toFloat() - 4.dp)
                                        .padding(horizontal = 2.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(background)
                                        .border(borderWidth, borderColor, RoundedCornerShape(6.dp))
                                        .clickable { onOpenSlot(cluster) }
                                        .padding(horizontal = 4.dp, vertical = 3.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.Top) {
                                        if (cluster.size > 1) {
                                            Text("共${cluster.size}门", color = textColor.copy(alpha = 0.85f), fontSize = 9.sp, maxLines = 1)
                                        }
                                        if (live) {
                                            Text("现在", color = colors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                        Text(label, color = textColor, fontSize = if (prefs.density == GridDensity.COMPACT) 11.sp else 12.sp,
                                            fontWeight = FontWeight.Bold, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (state.weekSessions.isEmpty()) {
                NoticeCard("第 ${state.week} 周没有已排课程。点空白格子可以添加自定义日程，或刷新刷新教务课表。")
            }
            if (state.needsReconnect) {
                NoticeCard("登录会话已失效，当前显示本机缓存。重新连接教务后才能更新。")
            }
            SectionLabel("按天查看")
            for (weekday in 1..days) {
                val items = state.weekSessions.filter { it.weekday == weekday }.sortedBy { it.startUnit }
                if (items.isEmpty()) continue
                Text(
                    sessionWeekdayName(weekday),
                    modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 4.dp),
                    color = colors.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                GroupCard {
                    items.forEachIndexed { index, item ->
                        if (index > 0) com.lightz.app.ui.theme.LineDivider()
                        val tag = if (item.source == "custom") "自定义日程 · " else ""
                        ListRow(
                            title = "${tag}${item.courseName}",
                            subtitle = "第${item.startUnit}–${item.endUnit}节 · ${sessionTimeLabel(item, state.periods)} · ${roomOrPending(item)}",
                            onClick = { onOpenSlot(listOf(item)) },
                        )
                    }
                }
            }
        }
    }
}

private fun blockLabel(cluster: List<Session>, prefs: UiPrefs, cellHeight: Dp): String {
    val first = cluster.first()
    val compact = prefs.density == GridDensity.COMPACT
    val room = roomOrPending(first)
    val teacher = first.teacherName?.takeIf { it.isNotBlank() } ?: "教师待定"
    val base = when (prefs.courseTextMode) {
        CourseTextMode.NAME_ROOM -> if (compact) first.courseName else "${first.courseName}\n$room"
        CourseTextMode.NAME_TEACHER -> if (compact) first.courseName else "${first.courseName}\n$teacher"
        CourseTextMode.NAME_ONLY -> first.courseName
        CourseTextMode.ROOM_ONLY -> room
    }
    return base
}

@Composable
private fun HeaderCell(text: String, height: Dp) {
    Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        Text(text, color = LightZTheme.colors.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

private fun Color.luminance(): Float = (0.2126f * red + 0.7152f * green + 0.0722f * blue)
