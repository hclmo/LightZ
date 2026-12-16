package com.lightz.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LineDivider() {
    HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
}

@Composable
fun SmartisanTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                label,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
                color = LightZTheme.colors.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(LightZTheme.colors.card)
                .border(0.8.dp, LightZTheme.colors.line, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(placeholder, color = LightZTheme.colors.muted, fontSize = 15.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(color = LightZTheme.colors.body, fontSize = 15.sp),
                cursorBrush = SolidColor(LightZTheme.colors.accent),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 单选分段：蓝色下划线/文字表示选中，不使用颜色作为唯一线索，选中项加粗并带「·」。 */
@Composable
fun ChoiceStrip(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val source = remember { MutableInteractionSource() }
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (selected) LightZTheme.colors.course else LightZTheme.colors.card)
                    .border(0.8.dp, if (selected) LightZTheme.colors.accent else LightZTheme.colors.line, shape)
                    .clickable(source, null, role = Role.RadioButton) { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (selected) "· $label" else label,
                    color = if (selected) LightZTheme.colors.accent else LightZTheme.colors.body,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = LightZTheme.colors.body, fontSize = 16.sp)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = LightZTheme.colors.muted, fontSize = 13.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = LightZTheme.colors.accent,
                uncheckedThumbColor = LightZTheme.colors.page,
                uncheckedTrackColor = LightZTheme.colors.line,
            ),
        )
    }
}

@Composable
fun ValueRow(
    title: String,
    value: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val pressed = onClick != null && source.pressed()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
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
        Text(
            value,
            modifier = Modifier.padding(start = 8.dp),
            color = if (pressed) Color.White else LightZTheme.colors.muted,
            fontSize = 14.sp,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
fun SelectorRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    subtitle: String? = null,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        Text(title, color = LightZTheme.colors.body, fontSize = 16.sp)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = LightZTheme.colors.muted, fontSize = 13.sp)
        }
        ChoiceStrip(options = options, selectedIndex = selectedIndex, onSelect = onSelect, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun StepperRow(
    title: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    subtitle: String? = null,
    canMinus: Boolean = true,
    canPlus: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = LightZTheme.colors.body, fontSize = 16.sp)
            if (!subtitle.isNullOrBlank()) Text(subtitle, color = LightZTheme.colors.muted, fontSize = 13.sp)
        }
        BarAction("−", enabled = canMinus, onClick = onMinus)
        Text(valueText, color = LightZTheme.colors.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
        BarAction("+", enabled = canPlus, onClick = onPlus)
    }
}

@Composable
fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    valueLabel: String,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = LightZTheme.colors.body, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(valueLabel, color = LightZTheme.colors.muted, fontSize = 14.sp)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = LightZTheme.colors.accent, activeTrackColor = LightZTheme.colors.accent),
        )
    }
}

@Composable
fun SubPage(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(LightZTheme.colors.page)) {
        LightZTopBar(title = title, start = { BarAction("返回", onClick = onBack) }, end = actions)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 22.dp),
            content = content,
        )
    }
}

@Composable
fun NoticeCard(text: String, modifier: Modifier = Modifier) {
    Box(modifier) {
        GroupCard {
            Text(
                text,
                modifier = Modifier.padding(16.dp),
                color = LightZTheme.colors.muted,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
fun FormFieldSpacer() {
    Box(Modifier.width(1.dp).padding(vertical = 4.dp))
}
