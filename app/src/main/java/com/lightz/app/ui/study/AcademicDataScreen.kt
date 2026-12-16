package com.lightz.app.ui.study

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.AppUiState
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SubPage
import com.lightz.core.profile.maskExamNo
import com.lightz.core.profile.maskIdCard

/**
 * 成绩、考试、学籍与空教室：页面只展示 Core 已读取并校验过的只读结果。
 * 没有读取到或确认无记录分别说明；学籍敏感字段默认遮蔽。
 */
@Composable
fun AcademicDataScreen(
    kind: String,
    state: AppUiState,
    graph: AppGraph,
    onBack: () -> Unit,
    onConnect: () -> Unit,
) {
    var showSensitive by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(kind, state.authKind) {
        if (state.authKind == null) return@LaunchedEffect
        val alreadyLoaded = when (kind) {
            "成绩" -> state.grades != null
            "考试" -> state.exams != null
            "学籍" -> state.profile != null
            "空教室" -> state.rooms != null
            else -> true
        }
        if (!alreadyLoaded && state.reportLoading == null && state.reportError == null) {
            graph.loadReport(kind)
        }
    }
    SubPage(
        title = kind,
        onBack = onBack,
        actions = {
            if (state.authKind != null) {
                BarAction(
                    if (state.reportLoading == kind) "读取中" else "刷新",
                    enabled = state.reportLoading == null,
                ) { graph.loadReport(kind) }
            }
        },
    ) {
        if (state.authKind == null) {
            NoticeCard("读取$kind 需要先连接教务。")
            Column(Modifier.padding(top = 12.dp)) {
                PrimaryButton("连接教务", onClick = onConnect)
            }
            return@SubPage
        }
        state.reportError?.let { error ->
            NoticeCard("读取失败：$error")
        }
        if (state.reportLoading == kind) {
            NoticeCard("正在读取$kind …")
        }
        when (kind) {
            "成绩" -> GradesContent(state)
            "考试" -> ExamsContent(state)
            "学籍" -> ProfileContent(state, showSensitive) { showSensitive = !showSensitive }
            "空教室" -> RoomsContent(state, graph)
        }
    }
}

@Composable
private fun GradesContent(state: AppUiState) {
    val grades = state.grades
    when {
        grades == null && state.reportLoading == null -> NoticeCard("尚未读取成绩。点击右上角刷新按学期读取。")
        grades == null -> Unit
        grades.isEmpty() -> NoticeCard("教务系统确认当前没有成绩记录。")
        else -> {
            grades.forEach { group ->
                SectionLabel(group.term)
                GroupCard {
                    group.items.forEachIndexed { index, item ->
                        if (index > 0) com.lightz.app.ui.theme.LineDivider()
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Text(item.course, color = LightZTheme.colors.body, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            val fields = listOf(
                                "学分" to item.credits,
                                "类别" to item.category,
                                "平时" to item.usual,
                                "期中" to item.mid,
                                "期末" to item.final,
                                "综合" to item.total,
                                "备注" to item.remark,
                            ).filter { it.second.isNotBlank() }
                            if (fields.isNotEmpty()) {
                                Text(
                                    fields.joinToString(" · ") { "${it.first} ${it.second}" },
                                    color = LightZTheme.colors.muted,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamsContent(state: AppUiState) {
    val exams = state.exams
    when {
        exams == null && state.reportLoading == null -> NoticeCard("尚未读取考试安排。点击右上角刷新。")
        exams == null -> Unit
        exams.isEmpty() -> NoticeCard("教务系统确认当前学期暂无考试安排。")
        else -> {
            SectionLabel("当前学期考试")
            GroupCard {
                exams.forEachIndexed { index, exam ->
                    if (index > 0) com.lightz.app.ui.theme.LineDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        Text(exam.course, color = LightZTheme.colors.body, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        val fields = listOf(
                            "时间" to exam.time,
                            "地点" to exam.place,
                            "座位" to exam.seat,
                            "备注" to exam.extra,
                        ).filter { it.second.isNotBlank() }
                        if (fields.isNotEmpty()) {
                            fields.forEach { (label, value) ->
                                Text("$label：$value", color = LightZTheme.colors.muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileContent(state: AppUiState, showSensitive: Boolean, onToggleSensitive: () -> Unit) {
    val profile = state.profile
    if (profile == null) {
        if (state.reportLoading == null) NoticeCard("尚未读取学籍信息。点击右上角刷新。")
        return
    }
    SectionLabel("基本信息")
    GroupCard {
        val fields = listOf(
            "姓名" to profile.name,
            "学号" to profile.studentId,
            "性别" to profile.gender,
            "院系" to profile.department,
            "专业" to profile.major,
            "班级" to profile.className,
            "层次" to profile.level,
            "学制" to profile.duration,
            "入学日期" to profile.enrollDate,
            "生源学校" to profile.sourceSchool,
        )
        fields.forEachIndexed { index, (label, value) ->
            if (index > 0) com.lightz.app.ui.theme.LineDivider()
            ListRow(label, value.ifBlank { "待定" })
        }
    }
    SectionLabel("敏感字段")
    GroupCard {
        ListRow(
            title = "证件号码",
            subtitle = if (showSensitive) profile.idCard.ifBlank { "待定" }
            else maskIdCard(profile.idCard).ifBlank { "待定" },
        )
        com.lightz.app.ui.theme.LineDivider()
        ListRow(
            title = "考生号",
            subtitle = if (showSensitive) profile.examNo.ifBlank { "待定" }
            else maskExamNo(profile.examNo).ifBlank { "待定" },
        )
        com.lightz.app.ui.theme.LineDivider()
        ListRow(
            title = if (showSensitive) "隐藏证件号和考生号" else "显示完整证件号和考生号",
            subtitle = "默认遮蔽，只在当前页面显示，不写入日志",
            onClick = onToggleSensitive,
        )
    }
}

@Composable
private fun RoomsContent(state: AppUiState, graph: AppGraph) {
    NoticeCard("空教室查询读取教务系统公开的教学楼空闲教室表；返回结果按教室与容量展示，未标注不代表实时空闲。")
    val rooms = state.rooms
    when {
        rooms == null && state.reportLoading == null -> {
            Column(Modifier.padding(top = 12.dp)) {
                PrimaryButton("查询空教室") { graph.loadReport("空教室") }
            }
        }
        rooms == null -> Unit
        rooms.isEmpty() -> NoticeCard("教务系统未返回符合条件的空闲教室。")
        else -> {
            SectionLabel("查询结果 · 共 ${rooms.size} 间")
            GroupCard {
                rooms.forEachIndexed { index, room ->
                    if (index > 0) com.lightz.app.ui.theme.LineDivider()
                    ListRow(title = room.name, subtitle = "容量 ${room.capacity.ifBlank { "待定" }} 人")
                }
            }
        }
    }
}

@Suppress("unused")
@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text("$label：", color = LightZTheme.colors.muted, fontSize = 14.sp)
        Text(value, color = LightZTheme.colors.body, fontSize = 14.sp)
    }
}
