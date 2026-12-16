package com.lightz.app.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppUiState
import com.lightz.app.platform.roomOrPending
import com.lightz.app.platform.sessionTimeLabel
import com.lightz.app.platform.sessionWeekdayLabel
import com.lightz.app.platform.teacherOrPending
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.SubPage
import com.lightz.core.schedule.Session

@Composable
fun CourseDetailScreen(
    state: AppUiState,
    sessions: List<Session>,
    onBack: () -> Unit,
    onEditPlan: (com.lightz.core.plans.Plan) -> Unit,
    onDeletePlan: (com.lightz.core.plans.Plan) -> Unit,
) {
    var deleteTarget by remember { mutableStateOf<com.lightz.core.plans.Plan?>(null) }
    SubPage("课程详情", onBack) {
        if (sessions.isEmpty()) {
            NoticeCard("没有可显示的课程。")
            return@SubPage
        }
        sessions.forEach { session ->
            val plan = if (session.source == "custom") state.plans.firstOrNull { it.code == session.courseCode } else null
            GroupCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(session.courseName, color = LightZTheme.colors.body, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (session.source == "custom") "自定义日程" else "教务课程",
                        color = LightZTheme.colors.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    DetailLine("周次", "第 ${session.weekIndex} 周")
                    DetailLine("星期", sessionWeekdayLabel(session.weekday))
                    DetailLine("节次", "第 ${session.startUnit}–${session.endUnit} 节")
                    DetailLine("时间", sessionTimeLabel(session, state.periods))
                    DetailLine("地点", roomOrPending(session))
                    DetailLine("教师", teacherOrPending(session))
                    if (session.source == "custom" && plan != null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            BarAction("编辑日程") { onEditPlan(plan) }
                            BarAction("删除日程") { deleteTarget = plan }
                        }
                    }
                }
            }
            if (deleteTarget?.code == session.courseCode) {
                NoticeCard("删除「${session.courseName}」的自定义日程？只会影响本机日程，不影响教务课表。")
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BarAction("确认删除", onClick = {
                        deleteTarget?.let(onDeletePlan)
                        deleteTarget = null
                    })
                    BarAction("取消", onClick = { deleteTarget = null })
                }
            }
        }
        if (sessions.size > 1) {
            ListRow("同节或同一时段共 ${sessions.size} 门", "课表会全部保留，不合并也不隐藏。")
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text("$label：", color = LightZTheme.colors.muted, fontSize = 14.sp)
        Text(value, color = LightZTheme.colors.body, fontSize = 14.sp)
    }
}
