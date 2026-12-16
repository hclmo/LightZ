package com.lightz.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel

/**
 * 今天页只排版调用方传入的结果。教学周、下一节和失败分类由 Core 计算，页面不另算。
 */
enum class TodayStatus {
    NoCache,
    HasCourses,
    EmptyDay,
    Failed,
}

data class TodayCourseUi(
    val id: String,
    val name: String,
    val timeText: String,
    val roomText: String,
    val groupLabel: String,
)

data class TodayUiState(
    val weekLabel: String,
    val dateLabel: String,
    val status: TodayStatus,
    val featured: TodayCourseUi? = null,
    val remaining: List<TodayCourseUi> = emptyList(),
    val bookmark: String = "下一节",
    val syncText: String? = null,
    val failureText: String? = null,
)

@Composable
fun TodayScreen(
    state: TodayUiState,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onCourse: (TodayCourseUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(LightZTheme.colors.page),
    ) {
        LightZTopBar(
            title = state.dateLabel,
            start = {
                Text(
                    state.weekLabel,
                    color = LightZTheme.colors.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            end = {
                val refreshSource = remember { MutableInteractionSource() }
                Text(
                    "刷新",
                    modifier = Modifier
                        .clickable(
                            interactionSource = refreshSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onRefresh,
                        )
                        .padding(vertical = 8.dp),
                    color = LightZTheme.colors.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 18.dp),
        ) {
            when (state.status) {
                TodayStatus.NoCache -> NoCacheContent(onConnect)
                TodayStatus.Failed -> FailedContent(state, onConnect, onRefresh)
                TodayStatus.EmptyDay -> EmptyDayContent(state.syncText)
                TodayStatus.HasCourses -> CourseContent(state, onCourse)
            }
        }
    }
}

@Composable
private fun NoCacheContent(onConnect: () -> Unit) {
    SectionLabel("还没有课表")
    GroupCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("今天", color = LightZTheme.colors.body, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "连接教务后，这里会显示下一节课的时间和教室。没有缓存时不会猜测你有没有课。",
                color = LightZTheme.colors.muted,
                fontSize = 14.sp,
            )
        }
    }
    Column(Modifier.padding(top = 12.dp)) {
        PrimaryButton(text = "连接教务", onClick = onConnect)
    }
}

@Composable
private fun FailedContent(state: TodayUiState, onConnect: () -> Unit, onRefresh: () -> Unit) {
    SectionLabel("没能更新课表")
    GroupCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                state.failureText ?: "同步没有完成，不能据此判断今天有没有课。",
                color = LightZTheme.colors.body,
                fontSize = 15.sp,
            )
            Text(
                "已有缓存会继续显示。没有可靠排课信息时，不把失败写成没课。",
                color = LightZTheme.colors.muted,
                fontSize = 14.sp,
            )
            state.syncText?.let { Text(it, color = LightZTheme.colors.title, fontSize = 13.sp) }
        }
    }
    Column(Modifier.padding(top = 12.dp)) {
        PrimaryButton(text = "重新连接", onClick = onConnect)
    }
}

@Composable
private fun EmptyDayContent(syncText: String?) {
    SectionLabel("今日课程")
    GroupCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "今天没有已同步的课程",
                color = LightZTheme.colors.body,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "这是已同步课表里的空课，不是同步失败。",
                color = LightZTheme.colors.muted,
                fontSize = 14.sp,
            )
            syncText?.let { Text(it, color = LightZTheme.colors.title, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun CourseContent(state: TodayUiState, onCourse: (TodayCourseUi) -> Unit) {
    val featured = state.featured
    if (featured != null) {
        SectionLabel(state.bookmark)
        GroupCard {
            val featuredSource = remember { MutableInteractionSource() }
            Column(
                Modifier
                    .clickable(
                        interactionSource = featuredSource,
                        indication = null,
                        role = Role.Button,
                        onClick = { onCourse(featured) },
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Bookmark(state.bookmark)
                Text(
                    featured.name,
                    color = LightZTheme.colors.body,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${featured.timeText}  ${featured.roomText}",
                    color = LightZTheme.colors.accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
    state.syncText?.let {
        Text(
            it,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
            color = LightZTheme.colors.title,
            fontSize = 13.sp,
        )
    }
    val groups = state.remaining.groupBy { it.groupLabel }
    groups.forEach { (label, courses) ->
        SectionLabel(label)
        GroupCard {
            courses.forEachIndexed { index, course ->
                if (index > 0) {
                    HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                }
                ListRow(
                    title = course.name,
                    subtitle = "${course.timeText} · ${course.roomText}",
                    onClick = { onCourse(course) },
                )
            }
        }
    }
}

@Composable
private fun Bookmark(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 2.dp))
            .background(Color(0xFFC4473A))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun TodayCoursesPreview() {
    LightZTheme {
        TodayScreen(
            state = TodayUiState(
                weekLabel = "第 3 周",
                dateLabel = "3 月 16 日",
                status = TodayStatus.HasCourses,
                featured = TodayCourseUi("1", "合成课程", "08:00–09:40", "示意教室", "上午"),
                remaining = listOf(
                    TodayCourseUi("2", "合成实验", "10:00–11:40", "示意教室", "上午"),
                    TodayCourseUi("3", "合成研讨", "14:00–15:40", "示意教室", "下午"),
                ),
                bookmark = "下一节",
                syncText = "最近同步：合成时间",
            ),
            onConnect = {},
            onRefresh = {},
            onCourse = {},
        )
    }
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun TodayEmptyPreview() {
    LightZTheme {
        TodayScreen(
            state = TodayUiState(
                weekLabel = "第 3 周",
                dateLabel = "3 月 16 日",
                status = TodayStatus.EmptyDay,
                syncText = "最近同步：合成时间",
            ),
            onConnect = {},
            onRefresh = {},
            onCourse = {},
        )
    }
}
