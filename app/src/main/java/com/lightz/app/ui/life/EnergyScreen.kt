package com.lightz.app.ui.life

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.formatSyncTime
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
import com.lightz.core.energy.EnergySamplingPlan
import com.lightz.core.energy.EnergyStats
import com.lightz.core.service.EnergyMeterReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

private data class MeterState(
    val binding: EnergyBinding,
    val report: EnergyMeterReport,
    val plan: EnergySamplingPlan,
)

/** 宿舍电费：照明/空调两套独立分表，支持房间号、读数记录、统计与采样计划。 */
@Composable
fun EnergyScreen(graph: AppGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { context.getSharedPreferences("lightz_energy_rooms", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var lightRoom by rememberSaveable { mutableStateOf(store.getString("light", "").orEmpty()) }
    var acRoom by rememberSaveable { mutableStateOf(store.getString("ac", "").orEmpty()) }
    var meterIndex by rememberSaveable { mutableIntStateOf(0) }
    var readingText by remember { mutableStateOf("") }
    var lightState by remember { mutableStateOf<MeterState?>(null) }
    var acState by remember { mutableStateOf<MeterState?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lightRoom) { store.edit().putString("light", lightRoom.trim()).apply() }
    LaunchedEffect(acRoom) { store.edit().putString("ac", acRoom.trim()).apply() }

    suspend fun load() {
        val now = System.currentTimeMillis()
        loading = true
        try {
            val loaded = withContext(Dispatchers.IO) {
                suspend fun state(room: String, meter: EnergyMeter): MeterState? {
                    if (room.isBlank()) return null
                    val binding = EnergyBinding(room.trim(), meter)
                    return MeterState(
                        binding = binding,
                        report = graph.sdk.energy.meterReport(binding, now - 30L * 86_400_000L, now + 1L, now),
                        plan = graph.sdk.energy.samplingPlan(binding, now),
                    )
                }
                state(lightRoom, EnergyMeter.LIGHT) to state(acRoom, EnergyMeter.AC)
            }
            lightState = loaded.first
            acState = loaded.second
            error = null
        } catch (e: Exception) {
            error = graph.friendlyError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(lightRoom, acRoom) { load() }

    SubPage(
        title = "电费",
        onBack = onBack,
        actions = { BarAction(if (loading) "读取中" else "刷新", enabled = !loading) { scope.launch { load() } } },
    ) {
        error?.let { NoticeCard(it) }
        NoticeCard("照明与空调是两套独立电表（余额不能互抵）。当前未配置已核实的轻大在线电费令牌/地址；Core 已接入上游一卡通只读查询（`EcardClient`、分表读数、绑定房间、房间树、采样计划），本页先以本机记录读数驱动统计，不显示虚假余额。")
        SectionLabel("宿舍房间")
        GroupCard {
            Column(Modifier.padding(14.dp)) {
                SmartisanTextField(
                    label = "照明电表房间号",
                    value = lightRoom,
                    onValueChange = { lightRoom = it },
                    placeholder = "例如 99-16--32-8101",
                )
                Spacer(Modifier.height(10.dp))
                SmartisanTextField(
                    label = "空调电表房间号",
                    value = acRoom,
                    onValueChange = { acRoom = it },
                    placeholder = "例如 99-16--33-8101（没有则留空）",
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "两路可以指向不同楼栋。学校账户的绑定房间与在线选房间能力已在 Core 的只读客户端中提供，接入令牌后无需手填。",
                    color = LightZTheme.colors.muted,
                    fontSize = 12.sp,
                )
            }
        }

        MeterSection("照明", lightState, loading)
        MeterSection("空调", acState, loading)

        val bothDaily = mergedDaily(lightState?.report, acState?.report)
        if (bothDaily.isNotEmpty()) {
            SectionLabel("每日用量 · 最近 14 天")
            GroupCard {
                val estimated = (lightState?.report?.estimated.orEmpty() + acState?.report?.estimated.orEmpty())
                bothDaily.entries.sortedByDescending { it.key }.take(14).forEachIndexed { index, entry ->
                    if (index > 0) com.lightz.app.ui.theme.LineDivider()
                    val (light, ac) = entry.value
                    val total = light + ac
                    val detail = buildString {
                        append("%.2f 度".format(total))
                        if (light > 0.001) append(" · 照明 %.2f".format(light))
                        if (ac > 0.001) append(" · 空调 %.2f".format(ac))
                        if (entry.key in estimated) append(" · 含跨日估算")
                    }
                    ListRow(entry.key.toString(), detail)
                }
            }
        }

        SectionLabel("记录当前读数")
        GroupCard {
            Column(Modifier.padding(14.dp)) {
                ChoiceStrip(listOf("照明", "空调"), meterIndex, { meterIndex = it })
                Spacer(Modifier.height(8.dp))
                SmartisanTextField(
                    label = "剩余电量（度）",
                    value = readingText,
                    onValueChange = { readingText = it },
                    keyboardType = KeyboardType.Decimal,
                    placeholder = "例如 12.5",
                )
                Spacer(Modifier.height(8.dp))
                val meter = EnergyMeter.entries[meterIndex]
                val selectedRoom = if (meter == EnergyMeter.LIGHT) lightRoom.trim() else acRoom.trim()
                val value = readingText.toDoubleOrNull()
                PrimaryButton(
                    text = "记录读数",
                    enabled = selectedRoom.isNotBlank() && value != null && value.isFinite() && value >= 0 && !loading,
                ) {
                    val reading = value ?: return@PrimaryButton
                    if (selectedRoom.isBlank()) {
                        error = "请先填写该分表的房间号"
                        return@PrimaryButton
                    }
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                graph.sdk.energy.recordBalance(meter.key, selectedRoom, reading, System.currentTimeMillis())
                            }
                            readingText = ""
                            load()
                        } catch (e: Exception) {
                            error = graph.friendlyError(e)
                        }
                    }
                }
                if (selectedRoom.isBlank()) {
                    Text(
                        "所选分表还没有房间号。",
                        modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                        color = LightZTheme.colors.muted,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun MeterSection(title: String, state: MeterState?, loading: Boolean) {
    SectionLabel("$title · 最近 30 天")
    GroupCard {
        val report = state?.report
        val latest = report?.latest
        if (state == null) {
            ListRow("未设置$title 房间号", "填写后显示该分表统计")
        } else if (latest == null) {
            ListRow("暂无读数", "记录一次当前读数后开始统计；至少两次读数才会计算消耗")
        } else {
            val now = System.currentTimeMillis()
            val today = EnergyStats.dayKey(now, 480)
            val todayUsage = report.daily[today] ?: 0.0
            val avgDaily = EnergyStats.averageDailyKwh(report.daily)
            ListRow("最近读数", "%.2f 度".format(latest.kwh))
            com.lightz.app.ui.theme.LineDivider()
            ListRow("今日消耗", "%.2f 度".format(todayUsage))
            com.lightz.app.ui.theme.LineDivider()
            ListRow("区间日均", "%.2f 度/天".format(avgDaily))
            if (report.daysLeft != null) {
                com.lightz.app.ui.theme.LineDivider()
                ListRow("预计可用", "约 %.1f 天（按近 7 天日均推算）".format(report.daysLeft))
            }
            if (report.lowBalance == true) {
                com.lightz.app.ui.theme.LineDivider()
                ListRow("低余额提醒", "当前电量不高于 10 度，请及时充值")
            }
            com.lightz.app.ui.theme.LineDivider()
            ListRow(
                "下次采样",
                if (state.plan.due) "现在可采样" else "建议 ${formatSyncTime(state.plan.nextAt)} 后采样",
            )
            if (loading) {
                Text("正在刷新…", modifier = Modifier.padding(start = 18.dp, bottom = 8.dp), color = LightZTheme.colors.muted, fontSize = 12.sp)
            }
        }
    }
}

private fun mergedDaily(light: EnergyMeterReport?, ac: EnergyMeterReport?): Map<LocalDate, Pair<Double, Double>> {
    val keys = (light?.daily?.keys.orEmpty() + ac?.daily?.keys.orEmpty()).toSet()
    return keys.associateWith { day ->
        (light?.daily?.get(day) ?: 0.0) to (ac?.daily?.get(day) ?: 0.0)
    }
}
