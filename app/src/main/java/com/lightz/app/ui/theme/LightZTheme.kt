package com.lightz.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Smartisan OS 色值，对齐 lemonteaau/smartisan-ui-skill tokens 与 docs/design.md。 */
data class LightZColors(
    val page: Color = Color(0xFFF5F5F5),
    val card: Color = Color.White,
    val title: Color = Color(0xFF636363),
    val body: Color = Color(0xFF333333),
    val muted: Color = Color(0xFF7F7F7F),
    val accent: Color = Color(0xFF5B87EB),
    val accentDeep: Color = Color(0xFF4772E6),
    val line: Color = Color(0xFFE2E2E2),
    val danger: Color = Color(0xFFC4473A),
)

val LocalLightZColors = staticCompositionLocalOf { LightZColors() }

@Composable
fun LightZTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLightZColors provides LightZColors(), content = content)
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
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFAFAFA))))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { start() }
        Text(title, color = LightZTheme.colors.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { end() }
    }
}

@Composable
fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(1.dp, shape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(shape)
            .background(Color.White)
            .border(0.8.dp, LightZTheme.colors.line, shape),
        content = content,
    )
}

@Composable
fun ListRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(if (subtitle == null) 60.dp else 68.dp)
            .clickable(enabled = onClick != null, role = Role.Button, onClick = { onClick?.invoke() })
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, color = LightZTheme.colors.body, fontSize = 16.sp)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = LightZTheme.colors.muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val brush = if (enabled) {
        Brush.verticalGradient(listOf(Color(0xFF5B87EB), Color(0xFF5883EB)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFB9C4DC), Color(0xFFB9C4DC)))
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .shadow(if (enabled) 2.dp else 0.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(brush)
            .border(0.8.dp, Color(0x335073C8), RoundedCornerShape(10.dp))
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
        color = LightZTheme.colors.title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf("今天", "课表", "功能", "我的")
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(Color.White)
            .border(0.8.dp, LightZTheme.colors.line),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, label ->
            val active = index == selected
            Column(
                Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clickable(role = Role.Tab, onClick = { onSelect(index) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (active) LightZTheme.colors.accent else Color(0xFFBABABA)),
                )
                Text(
                    label,
                    color = if (active) LightZTheme.colors.accent else LightZTheme.colors.muted,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}
