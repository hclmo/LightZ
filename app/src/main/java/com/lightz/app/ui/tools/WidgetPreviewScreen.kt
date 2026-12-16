package com.lightz.app.ui.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.AppUiState
import com.lightz.app.platform.formatClock
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SubPage
import com.lightz.core.widgets.WidgetNextClassPlan
import com.lightz.core.widgets.WidgetRefresh
import com.lightz.core.widgets.WidgetTwoDayPlan
import com.lightz.core.widgets.widgetRefresh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** 预览 Core 提供的三种桌面组件内容，不含重复计算。 */
@Composable
fun WidgetPreviewScreen(graph: AppGraph, state: AppUiState, onBack: () -> Unit) {
    var next by remember { mutableStateOf<WidgetNextClassPlan?>(null) }
    var twoDay by remember { mutableStateOf<WidgetTwoDayPlan?>(null) }
    var refresh by remember { mutableStateOf<WidgetRefresh?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(state.lastSyncAt) {
        loading = true
        try {
            val now = Clock.System.now().toLocalDateTime(TimeZone.of("Asia/Shanghai"))
            val minute = now.hour * 60 + now.minute
            val result = withContext(Dispatchers.IO) {
                val agenda = graph.sdk.agenda
                Triple(
                    agenda.nextClassPlan(now.date, minute, previewRows = 1),
                    agenda.twoDayPlan(now.date, minute, maxRows = 2),
                    agenda.widgetRefresh(System.currentTimeMillis()),
                )
            }
            next = result.first
            twoDay = result.second
            refresh = result.third
            error = null
        } catch (e: Exception) {
            error = graph.friendlyError(e)
        } finally {
            loading = false
        }
    }

    SubPage("桌面组件预览", onBack) {
        NoticeCard("这里预览「下一节课」「今日课程」「今明课表」三种桌面组件的内容。实际桌面组件隐私可在「外观设置」中关闭课程详情；无缓存时不会显示成没课。")
        error?.let { NoticeCard("读取失败：$it") }
        if (loading) NoticeCard("正在计算组件内容…")
        SectionLabel("下一节课 · 2×2")
        GroupCard {
            val p = next
            if (p == null) {
                ListRowText("尚未读取组件内容")
            } else {
                Column(Modifier.padding(16.dp)) {
                    if (p.isStatus) {
                        Text(p.statusTitle, color = LightZTheme.colors.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(p.statusMessage, color = LightZTheme.colors.muted, fontSize = 13.sp)
                    } else {
                        Text(p.header.ifBlank { "下一节课" }, color = LightZTheme.colors.muted, fontSize = 12.sp)
                        Text(p.name, color = LightZTheme.colors.body, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("${p.timeRange} · ${p.place.ifBlank { "地点待定" }}", color = LightZTheme.colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        if (p.preview.isNotBlank()) Text(p.preview, color = LightZTheme.colors.muted, fontSize = 13.sp)
                    }
                }
            }
        }
        SectionLabel("今日课程 · 4×2")
        GroupCard {
            val p = twoDay
            if (p == null) {
                ListRowText("尚未读取组件内容")
            } else {
                Column(Modifier.padding(16.dp)) {
                    if (p.hasOverlay) {
                        Text(p.overlayTitle, color = LightZTheme.colors.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(p.overlayMessage, color = LightZTheme.colors.muted, fontSize = 13.sp)
                    } else {
                        Text(p.week.ifBlank { "教学周待定" }, color = LightZTheme.colors.muted, fontSize = 12.sp)
                        Text(p.today.header, color = LightZTheme.colors.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        if (p.today.rows.isEmpty()) {
                            Text(p.today.emptyText.ifBlank { "今天没有余下课程" }, color = LightZTheme.colors.muted, fontSize = 13.sp)
                        } else {
                            p.today.rows.forEach { row ->
                                Text("${row.timeRange}  ${row.course.name}  ${row.place}", color = LightZTheme.colors.body, fontSize = 14.sp)
                            }
                        }
                        if (p.today.footer.isNotBlank()) Text(p.today.footer, color = LightZTheme.colors.muted, fontSize = 12.sp)
                    }
                }
            }
        }
        SectionLabel("今明课表 · 4×2")
        GroupCard {
            val p = twoDay
            if (p == null) {
                ListRowText("尚未读取组件内容")
            } else if (p.hasOverlay) {
                Column(Modifier.padding(16.dp)) {
                    Text(p.overlayTitle, color = LightZTheme.colors.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(p.overlayMessage, color = LightZTheme.colors.muted, fontSize = 13.sp)
                }
            } else {
                Column(Modifier.padding(16.dp)) {
                    Text(p.tomorrow.header, color = LightZTheme.colors.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    if (p.tomorrow.rows.isEmpty()) {
                        Text(p.tomorrow.emptyText.ifBlank { "明天没有已排课程" }, color = LightZTheme.colors.muted, fontSize = 13.sp)
                    } else {
                        p.tomorrow.rows.forEach { row ->
                            Text("${row.timeRange}  ${row.course.name}  ${row.place}", color = LightZTheme.colors.body, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        refresh?.let {
            Text(
                "下一次内容刷新：${formatClock(it.nextMillis)}",
                modifier = Modifier.padding(start = 4.dp, top = 12.dp),
                color = LightZTheme.colors.muted,
                fontSize = 12.sp,
            )
        }
        if (state.prefs.showWidgetDetails) {
            Text("当前隐私：显示课程详情", modifier = Modifier.padding(start = 4.dp, top = 4.dp), color = LightZTheme.colors.muted, fontSize = 12.sp)
        } else {
            Text("当前隐私：桌面组件隐藏课程详情（可在外观设置调整）", modifier = Modifier.padding(start = 4.dp, top = 4.dp), color = LightZTheme.colors.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ListRowText(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth().padding(16.dp), color = LightZTheme.colors.muted, fontSize = 14.sp)
}

@Suppress("unused")
@Composable
private fun WidgetHeader(text: String) {
    Text(text, color = LightZTheme.colors.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
}
