package com.lightz.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

data class LightZColors(
    val page: Color = Color(0xFFF5F5F5),
    val card: Color = Color.White,
    val title: Color = Color(0xFF636363),
    val body: Color = Color(0xFF333333),
    val muted: Color = Color(0xFF6B6B6B),
    val accent: Color = Color(0xFF365EB9),
    val accentDeep: Color = Color(0xFF4772E6),
    val line: Color = Color(0xFFE2E2E2),
    val danger: Color = Color(0xFFB23C31),
    val divider: Color = Color(0xFFF2F2F2),
    val course: Color = Color(0xFFE8EEF8),
)

private val NightColors = LightZColors(
    page = Color(0xFF191A1D), card = Color(0xFF25262A),
    title = Color(0xFFD5D6DA), body = Color(0xFFF0F0F1),
    muted = Color(0xFFB4B5BB), accent = Color(0xFFA4C2FF),
    accentDeep = Color(0xFF82A8FF), line = Color(0xFF42444B),
    danger = Color(0xFFFF9D96), divider = Color(0xFF35373D), course = Color(0xFF2B3649),
)

val LocalLightZColors = staticCompositionLocalOf { LightZColors() }

@Composable
fun LightZTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) NightColors else LightZColors()
    val base = if (dark) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalLightZColors provides colors) {
        MaterialTheme(
            colorScheme = base.copy(
                primary = colors.accent, background = colors.page, onBackground = colors.body,
                surface = colors.card, onSurface = colors.body, error = colors.danger,
            ),
            content = content,
        )
    }
}

object LightZTheme {
    val colors: LightZColors
        @Composable get() = LocalLightZColors.current
}

@Composable
fun LightZTopBar(
    title: String,
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).zIndex(1f)
            .drawBehind {
                val depth = 14.dp.toPx()
                drawRect(
                    Brush.verticalGradient(listOf(Color(0x20000000), Color.Transparent), size.height, size.height + depth),
                    topLeft = Offset(0f, size.height), size = Size(size.width, depth),
                )
            }
            .background(Brush.verticalGradient(listOf(LightZTheme.colors.card, LightZTheme.colors.page)))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(3f), contentAlignment = Alignment.CenterStart) { start() }
        Text(
            title, Modifier.weight(5f).semantics { heading() }, color = LightZTheme.colors.title,
            fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        )
        Box(Modifier.weight(3f), contentAlignment = Alignment.CenterEnd) { end() }
    }
}

@Composable
internal fun MutableInteractionSource.pressed(): Boolean {
    var highlighted by remember(this) { mutableStateOf(false) }
    LaunchedEffect(this) {
        interactions.filterIsInstance<PressInteraction>().collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> highlighted = true
                is PressInteraction.Release -> {
                    delay(64)
                    highlighted = false
                }
                is PressInteraction.Cancel -> highlighted = false
                else -> Unit
            }
        }
    }
    return highlighted
}

@Composable
fun BarAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val colors = LightZTheme.colors
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> colors.muted
                source.pressed() -> colors.body
                else -> colors.accent
            },
            fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth()
            .shadow(2.dp, shape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(shape).background(LightZTheme.colors.card).border(0.8.dp, LightZTheme.colors.line, shape),
        content = content,
    )
}

@Composable
fun ListRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null) {
    val source = remember { MutableInteractionSource() }
    val pressed = onClick != null && source.pressed()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .background(if (pressed) Color(0xFF5985EB) else Color.Transparent)
            .then(if (onClick == null) Modifier else Modifier.clickable(source, null, role = Role.Button, onClick = onClick))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (pressed) Color.White else LightZTheme.colors.body, fontSize = 16.sp)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = if (pressed) Color.White else LightZTheme.colors.muted, fontSize = 13.sp)
            }
        }
        if (onClick != null) {
            Icon(Icons.Rounded.ChevronRight, null, tint = if (pressed) Color.White else LightZTheme.colors.muted)
        }
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed = source.pressed()
    val shape = RoundedCornerShape(10.dp)
    val stops = when {
        !enabled -> List(2) { LightZTheme.colors.muted }
        pressed -> List(2) { Color(0xFF4772E6) }
        else -> listOf(Color(0xFF5B87EB), Color(0xFF5883EB))
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .shadow(if (enabled && !pressed) 3.dp else 0.dp, shape).clip(shape)
            .background(Brush.verticalGradient(stops))
            .border(0.8.dp, if (enabled) Color(0xFF3F68E2) else LightZTheme.colors.line, shape)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Color.White else LightZTheme.colors.card, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text, Modifier.padding(start = 6.dp, top = 18.dp, bottom = 6.dp).semantics { heading() },
        color = LightZTheme.colors.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        "今天" to Icons.Rounded.WbSunny, "课表" to Icons.Rounded.CalendarMonth,
        "功能" to Icons.Rounded.GridView, "我的" to Icons.Rounded.Person,
    )
    Row(
        Modifier.fillMaxWidth().selectableGroup().background(LightZTheme.colors.card)
            .navigationBarsPadding().border(0.8.dp, LightZTheme.colors.line),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, (label, icon) ->
            val source = remember { MutableInteractionSource() }
            val active = index == selected
            val tint = if (active || source.pressed()) LightZTheme.colors.accent else LightZTheme.colors.muted
            Column(
                Modifier.weight(1f).heightIn(min = 54.dp)
                    .selectable(active, source, null, role = Role.Tab, onClick = { onSelect(index) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, Modifier.size(24.dp), tint = tint)
                Text(label, color = tint, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
