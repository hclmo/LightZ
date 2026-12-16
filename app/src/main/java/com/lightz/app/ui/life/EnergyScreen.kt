package com.lightz.app.ui.life

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.ChoiceStrip
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SmartisanTextField
import com.lightz.app.ui.theme.SubPage
import com.lightz.core.energy.EnergyBinding
import com.lightz.core.energy.EnergyMeter
import com.lightz.core.service.EnergyMeterReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 宿舍电费：照明/空调分表读数与统计。无云端来源时支持手动记录当前读数。 */
@Composable
fun EnergyScreen(graph: AppGraph, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var roomId by rememberSaveable { mutableStateOf("") }
    var meterIndex by rememberSaveable { mutableIntStateOf(0) }
    var readingText by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<EnergyMeterReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        val room = roomId.trim()
        if (room.isEmpty()) {
            report = null
            return
        }
        loading = true
        try {
            val now = System.currentTimeMillis()
            val binding = EnergyBinding(room, EnergyMeter.entries[meterIndex])
            report = withContext(Dispatchers.IO) {
                graph.sdk.energy.meterReport(binding, now - 30L * 86400000L, now + 1L, now)
            }
            error = null
        } catch (e: Exception) {
            error = graph.friendlyError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(roomId, meterIndex) { load() }

    SubPage(
        title = "电费",
        onBack = onBack,
        actions = { BarAction("刷新", enabled = !loading) { scope.launch { load() } } },
    ) {
        error?.let { NoticeCard(it) }
        NoticeCard("当前未接入经核实的轻大宿舍电费数据源，不会显示虚假余额。可输入房间号并手动记录电表读数，由 Core 计算每日用量、估算标记与剩余天数。")
        SectionLabel("房间与分表")
        GroupCard {
            Column(Modifier.padding(14.dp)) {
                SmartisanTextField("房间号", roomId, { roomId = it }, placeholder = "例如：6#512")
                Spacer(Modifier.height(8.dp))
                ChoiceStrip(listOf("照明", "空调"), meterIndex, { meterIndex = it })
            }
        }
        if (roomId.isBlank()) {
            NoticeCard("输入房间号后可查看该分表的统计。")
            return@SubPage
        }
        val meter = EnergyMeter.entries[meterIndex]
        SectionLabel("记录当前读数")
        GroupCard {
            Column(Modifier.padding(14.dp)) {
                SmartisanTextField("剩余电量（度）", readingText, { readingText = it }, keyboardType = KeyboardType.Decimal, placeholder = "例如 12.5")
                Spacer(Modifier.height(8.dp))
                val value = readingText.toDoubleOrNull()
                PrimaryButton(
                    text = "记录读数",
                    enabled = value != null && value.isFinite() && value >= 0 && !loading,
                ) {
                    val reading = value ?: return@PrimaryButton
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                graph.sdk.energy.recordBalance(meter.key, roomId.trim(), reading, System.currentTimeMillis())
                            }
                            readingText = ""
                            load()
                        } catch (e: Exception) {
                            error = graph.friendlyError(e)
                        }
                    }
                }
            }
        }
        val current = report
        SectionLabel("${meter.name} · 最近 30 天")
        GroupCard {
            val latest = current?.latest
            if (latest == null) {
                ListRow("暂无读数", "记录一次当前读数后开始统计；至少两次读数才会计算消耗")
            } else {
                ListRow("最近读数", "%.2f 度".format(latest.kwh))
                if (current.lowBalance == true) {
                    com.lightz.app.ui.theme.LineDivider()
                    ListRow("低余额提醒", "当前电量不高于 10 度，请及时充值")
                }
                current.daysLeft?.let { days ->
                    com.lightz.app.ui.theme.LineDivider()
                    ListRow("预计可用", "约 %.1f 天（按近期日均推算）".format(days))
                }
                current.total?.let { total ->
                    com.lightz.app.ui.theme.LineDivider()
                    ListRow("区间消耗", "%.2f 度".format(total))
                }
            }
        }
        if (current != null && current.daily.isNotEmpty()) {
            SectionLabel("每日用量")
            GroupCard {
                val daily = current.daily
                val estimated = current.estimated
                daily.entries.sortedByDescending { it.key }.take(14).forEachIndexed { index, entry ->
                    val day = entry.key
                    val usage = entry.value
                    if (index > 0) com.lightz.app.ui.theme.LineDivider()
                    val estimate = if (day in estimated) " · 含跨日估算" else ""
                    ListRow(day.toString(), "%.2f 度%s".format(usage, estimate))
                }
            }
        }
    }
}
