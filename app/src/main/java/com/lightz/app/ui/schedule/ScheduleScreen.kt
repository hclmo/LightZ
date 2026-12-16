package com.lightz.app.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.SectionLabel

/**
 * 周课表只排版传入的合成或快照数据。切周、冲突和节次由调用方决定，页面不计算教学周。
 */
data class ScheduleCourseUi(
    val id: String,
    val name: String,
    val weekday: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val roomText: String,
    val marked: Boolean = false,
    val conflictCount: Int = 1,
)

data class ScheduleUiState(
    val weekLabel: String,
    val canPrevious: Boolean = true,
    val canNext: Boolean = true,
    val courses: List<ScheduleCourseUi> = emptyList(),
    val periodCount: Int = 10,
)

private val Weekdays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onEmptyCell: (weekday: Int, period: Int) -> Unit,
    onCourse: (List<ScheduleCourseUi>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(LightZTheme.colors.page),
    ) {
        LightZTopBar(
            title = state.weekLabel,
            start = {
                WeekStep("上一周", state.canPrevious, onPreviousWeek)
            },
            end = {
                WeekStep("下一周", state.canNext, onNextWeek)
            },
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp),
        ) {
            WeekGrid(state, onEmptyCell, onCourse)
            DayList(state, onCourse)
        }
    }
}

@Composable
private fun WeekStep(label: String, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Text(
        label,
        modifier = Modifier
            .clickable(
                enabled = enabled,
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 8.dp),
        color = if (enabled) LightZTheme.colors.accent else LightZTheme.colors.muted,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun WeekGrid(
    state: ScheduleUiState,
    onEmptyCell: (weekday: Int, period: Int) -> Unit,
    onCourse: (List<ScheduleCourseUi>) -> Unit,
) {
    val hScroll = rememberScrollState()
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(hScroll)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Column {
            HeaderCell("节次", 36)
            for (period in 1..state.periodCount) {
                HeaderCell(period.toString(), 56)
            }
        }
        Weekdays.forEachIndexed { index, label ->
            val weekday = index + 1
            Column {
                HeaderCell(label, 36)
                var period = 1
                while (period <= state.periodCount) {
                    val starting = state.courses.filter { course ->
                        course.weekday == weekday && course.startPeriod == period
                    }
                    if (starting.isEmpty()) {
                        EmptyCell(weekday, period, onEmptyCell)
                        period += 1
                    } else {
                        val span = starting.maxOf { (it.endPeriod - it.startPeriod + 1).coerceAtLeast(1) }
                        CourseCell(starting, span, onCourse)
                        period += span
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, heightDp: Int) {
    Box(Modifier.width(72.dp).height(heightDp.dp), contentAlignment = Alignment.Center) {
        Text(text, color = LightZTheme.colors.title, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyCell(weekday: Int, period: Int, onEmptyCell: (Int, Int) -> Unit) {
    Box(
        Modifier
            .padding(2.dp)
            .width(68.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(LightZTheme.colors.card)
            .border(0.8.dp, LightZTheme.colors.line, RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = { onEmptyCell(weekday, period) },
            )
            .semantics { contentDescription = "${Weekdays[weekday - 1]}第${period}节，空闲，可新增日程" },
    )
}

@Composable
private fun CourseCell(
    courses: List<ScheduleCourseUi>,
    span: Int,
    onCourse: (List<ScheduleCourseUi>) -> Unit,
) {
    val first = courses.first()
    val conflict = courses.maxOf { it.conflictCount }.coerceAtLeast(courses.size)
    val marked = courses.any { it.marked }
    val description = buildString {
        append(first.name)
        append("，")
        append(first.roomText)
        if (conflict > 1) append("，同节 $conflict 门")
        if (marked) append("，当前或下一节")
    }
    Column(
        Modifier
            .padding(2.dp)
            .width(68.dp)
            .height((56 * span - 4).dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (marked) LightZTheme.colors.accent.copy(alpha = 0.16f) else ColorBlock)
            .border(0.8.dp, LightZTheme.colors.line, RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = { onCourse(courses) },
            )
            .padding(4.dp)
            .semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            first.name,
            color = LightZTheme.colors.body,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(first.roomText, color = LightZTheme.colors.title, fontSize = 10.sp, maxLines = 1)
        if (conflict > 1) {
            Text("$conflict 门", color = LightZTheme.colors.body, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (marked) {
            Text("当前", color = LightZTheme.colors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private val ColorBlock = Color(0xFFE8EEF8)

@Composable
private fun DayList(state: ScheduleUiState, onCourse: (List<ScheduleCourseUi>) -> Unit) {
    SectionLabel("按日列表")
    Weekdays.forEachIndexed { index, label ->
        val weekday = index + 1
        val dayCourses = state.courses.filter { it.weekday == weekday }.sortedBy { it.startPeriod }
        Text(
            label,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
            color = LightZTheme.colors.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        if (dayCourses.isEmpty()) {
            Text(
                "这天没有已同步的课程",
                modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
                color = LightZTheme.colors.muted,
                fontSize = 13.sp,
            )
        } else {
            dayCourses.forEach { course ->
                val conflict = course.conflictCount.coerceAtLeast(1)
                val extra = if (conflict > 1) "，同节 $conflict 门" else ""
                val sameSlot = dayCourses.filter {
                    it.startPeriod == course.startPeriod && it.endPeriod == course.endPeriod
                }
                Text(
                    "${course.startPeriod}–${course.endPeriod} 节  ${course.name}  ${course.roomText}$extra",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onCourse(sameSlot) },
                        )
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    color = LightZTheme.colors.body,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun SchedulePreview() {
    LightZTheme {
        ScheduleScreen(
            state = ScheduleUiState(
                weekLabel = "第 3 周",
                courses = listOf(
                    ScheduleCourseUi("1", "合成课程", 1, 1, 2, "示意教室", marked = true),
                    ScheduleCourseUi("2", "合成实验", 1, 3, 4, "示意教室", conflictCount = 2),
                    ScheduleCourseUi("3", "合成研讨", 1, 3, 4, "示意教室", conflictCount = 2),
                    ScheduleCourseUi("4", "合成课程", 6, 5, 6, "示意教室"),
                ),
            ),
            onPreviousWeek = {},
            onNextWeek = {},
            onEmptyCell = { _, _ -> },
            onCourse = {},
        )
    }
}
