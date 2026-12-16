package com.lightz.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppUiState
import com.lightz.app.platform.dayPartLabel
import com.lightz.app.platform.formatSyncTime
import com.lightz.app.platform.roomOrPending
import com.lightz.app.platform.sessionTimeLabel
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.core.schedule.Session
import com.lightz.core.widgets.WidgetSchedule

/**
 * 今天页只展示 SDK 计算出的教学周、当前/下一节与余下课程。
 * 失败或无缓存时明确说明，绝不把未知状态写成「今天没课」。
 */
@Composable
fun TodayScreen(
    state: AppUiState,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onCourse: (List<Session>) -> Unit,
) {
    val day = state.day
    val sessions = state.todaySessions
    val date = day?.date
    val dateLabel = date?.let { WidgetSchedule.dateHeader("", it).trim() } ?: "今天"
    val weekLabel = WidgetSchedule.weekLabel(day?.week).ifBlank { "周次待定" }

    Column(Modifier.fillMaxSize().background(LightZTheme.colors.page)) {
        LightZTopBar(
            title = dateLabel,
            start = {
                Text(weekLabel, color = LightZTheme.colors.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            },
            end = { BarAction(if (state.syncing) "同步中" else "刷新", enabled = !state.syncing, onClick = onRefresh) },
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 24.dp),
        ) {
            val hasTerm = day?.semester != null
            val hasCache = day?.fetchedAt != null
            when {
                !hasTerm || (!hasCache && sessions.isEmpty()) -> TodayNoCache(
                    state = state,
                    onConnect = onConnect,
                    onRefresh = onRefresh,
                )
                sessions.isNotEmpty() -> TodayCourses(state, sessions, onCourse)
                else -> TodayEmpty(state, onConnect, onRefresh)
            }
            state.error?.let { error ->
                if (hasTerm && hasCache) {
                    NoticeCard("同步提示：$error（已保留上次缓存）")
                }
            }
        }
    }
}

@Composable
private fun TodayNoCache(state: AppUiState, onConnect: () -> Unit, onRefresh: () -> Unit) {
    SectionLabel("还没有课表")
    GroupCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("打开就能知道下一节课在哪", color = LightZTheme.colors.body, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "连接教务后，这里会显示正在上或下一节课、今日余下课程与最近同步时间。没有缓存时不会猜测你有没有课。",
                color = LightZTheme.colors.muted,
                fontSize = 14.sp,
            )
            if (state.syncMessage.isNotBlank()) {
                Text(state.syncMessage, color = LightZTheme.colors.title, fontSize = 13.sp)
            }
        }
    }
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryButton("连接教务", enabled = !state.syncing, onClick = onConnect)
        if (state.authKind != null) {
            ListRow("重新同步", state.syncMessage.ifBlank { "读取云端课表并缓存到本机" }, onClick = onRefresh)
        }
    }
}

@Composable
private fun TodayEmpty(state: AppUiState, onConnect: () -> Unit, onRefresh: () -> Unit) {
    val day = state.day
    SectionLabel("今日课程")
    GroupCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val text = when {
                day?.finished == true -> "今天的课程已结束"
                day?.week == null -> "当前日期不在所选教学周内"
                day?.fetchedAt == null -> "教务尚未同步"
                state.needsReconnect -> "登录会话已失效，无法确认今天是否有课"
                else -> "今天没有已排课程"
            }
            Text(text, color = LightZTheme.colors.body, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                when {
                    day?.finished == true -> "可以查看下一次上课日期，或切换到课表页规划日程。"
                    state.needsReconnect -> "已保留上次缓存，重新连接后更新判断。"
                    else -> "这是已同步课表里的空课，不是同步失败。"
                },
                color = LightZTheme.colors.muted,
                fontSize = 14.sp,
            )
            day?.following?.let { (nextDate, session) ->
                Text(
                    "下一次 · ${WidgetSchedule.dateHeader("", nextDate).trim()} · ${session.courseName} · ${sessionTimeLabel(session, state.periods)} · ${roomOrPending(session)}",
                    color = LightZTheme.colors.accent,
                    fontSize = 14.sp,
                )
            }
        }
    }
    if (state.needsReconnect) {
        Column(Modifier.padding(top = 12.dp)) {
            PrimaryButton("重新连接教务", enabled = !state.syncing, onClick = onConnect)
        }
    } else {
        Column(Modifier.padding(top = 12.dp)) {
            ListRow("刷新课表", state.syncMessage.ifBlank { "从教务云端拉取最新数据" }, onClick = onRefresh)
        }
    }
    SyncFooter(state)
}

@Composable
private fun TodayCourses(state: AppUiState, sessions: List<Session>, onCourse: (List<Session>) -> Unit) {
    val day = state.day
    val currentIds = day?.currentIds.orEmpty()
    val featured = sessions.first()
    val rest = sessions.drop(1)
    val bookmark = if (featured.id in currentIds) "正在上课" else "下一节"

    SectionLabel(bookmark)
    GroupCard {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bookmark(bookmark)
                if (state.needsReconnect) {
                    Text("缓存", color = LightZTheme.colors.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(featured.courseName, color = LightZTheme.colors.body, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "${sessionTimeLabel(featured, state.periods)} · 第${featured.startUnit}–${featured.endUnit}节",
                color = LightZTheme.colors.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "${roomOrPending(featured)} · ${featured.teacherName?.takeIf { it.isNotBlank() } ?: "教师待定"}",
                color = LightZTheme.colors.muted,
                fontSize = 14.sp,
            )
            ListRow("查看课程详情", "${featured.courseName} · 第${featured.weekIndex}周", onClick = { onCourse(listOf(featured)) })
        }
    }
    if (rest.isNotEmpty()) {
        val groups = rest.groupBy { dayPartLabel(it, state.periods) }
        groups.forEach { (label, items) ->
            SectionLabel("今日余下 · $label")
            GroupCard {
                items.forEachIndexed { index, item ->
                    if (index > 0) com.lightz.app.ui.theme.LineDivider()
                    val current = if (item.id in currentIds) " · 正在上课" else ""
                    ListRow(
                        title = item.courseName,
                        subtitle = "${sessionTimeLabel(item, state.periods)} · ${roomOrPending(item)}$current",
                        onClick = { onCourse(listOf(item)) },
                    )
                }
            }
        }
    }
    day?.following?.let { (nextDate, session) ->
        SectionLabel("下一次课")
        GroupCard {
            ListRow(
                title = session.courseName,
                subtitle = "${WidgetSchedule.dateHeader("", nextDate).trim()} · ${sessionTimeLabel(session, state.periods)} · ${roomOrPending(session)}",
                onClick = { onCourse(listOf(session)) },
            )
        }
    }
    if (state.needsReconnect) {
        SectionLabel("连接状态")
        GroupCard {
            ListRow("登录会话已失效", "当前显示本机缓存，需要重新连接教务才能更新。", onClick = {})
        }
    }
    SyncFooter(state)
}

@Composable
private fun SyncFooter(state: AppUiState) {
    val fetched = state.day?.fetchedAt ?: state.lastSyncAt
    val line = buildString {
        append("最近同步：${formatSyncTime(fetched)}")
        if (state.syncMessage.isNotBlank()) append(" · ${state.syncMessage}")
    }
    Text(
        line,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp),
        color = LightZTheme.colors.title,
        fontSize = 13.sp,
    )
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
