package com.lightz.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.core.focus.FocusHeatmap
import com.lightz.core.android.net.calendarFeeds
import com.lightz.core.overview.HolidayDay
import com.lightz.core.overview.Weather
import com.lightz.core.overview.WeatherCity
import com.lightz.core.focus.FocusStats
import com.lightz.core.focus.PomodoroClock
import com.lightz.core.focus.TimerSnapshot
import com.lightz.core.overview.Overview
import com.lightz.core.overview.YearMonth
import com.lightz.core.service.LightZClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

@Composable
fun CalendarScreen(back: () -> Unit) {
    val zone = remember { TimeZone.of("Asia/Shanghai") }
    var today by remember { mutableStateOf(Clock.System.todayIn(zone)) }
    LaunchedEffect(zone) {
        while (true) {
            today = Clock.System.todayIn(zone)
            delay(30_000)
        }
    }
    var monthly by rememberSaveable { mutableStateOf(true) }
    var offset by rememberSaveable { mutableStateOf(0) }
    val month = today.plus(offset, DateTimeUnit.MONTH)
    val year = if (monthly) month.year else today.year
    var holidays by remember { mutableStateOf(emptyList<HolidayDay>()) }
    val weeks = remember(today, monthly, month) {
        if (monthly) Overview.monthGrid(YearMonth(month.year, month.month), today)
        else Overview.threeWeekGrid(today)
    }
    val colors = LightZTheme.colors
    Column(Modifier.fillMaxSize()) {
        LightZTopBar("日历", start = { BarAction("返回", onClick = back) }, end = {
            BarAction(if (monthly) "三周" else "整月") { monthly = !monthly }
        })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
            GroupCard {
                if (monthly) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        BarAction("上月") { offset-- }
                        Text("${month.year} 年 ${month.monthNumber} 月", Modifier.weight(1f),
                            color = colors.body, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        BarAction("下月") { offset++ }
                    }
                } else {
                    ListRow("上周、本周与下周", "${weeks.first().first().date} 至 ${weeks.last().last().date}")
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cell = maxOf(maxWidth / 7, 32.dp * LocalDensity.current.fontScale)
                    Column(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
                        Row {
                            "一二三四五六日".forEach { weekday ->
                                Text("$weekday", Modifier.width(cell).padding(vertical = 6.dp),
                                    color = colors.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                            }
                        }
                        weeks.forEach { week ->
                            Row {
                                week.forEach { day ->
                                    val holiday = holidays.firstOrNull { it.date == day.date }
                                    val marker = when (holiday?.isOff) { true -> "休"; false -> "班"; null -> "" }
                                    val label = if (day.isToday) "今天" else ""
                                    Box(
                                        Modifier.width(cell).heightIn(min = 42.dp).padding(2.dp)
                                            .background(if (day.isToday) colors.course else Color.Transparent, RoundedCornerShape(8.dp))
                                            .clearAndSetSemantics { contentDescription = "$label${day.date} ${holiday?.name.orEmpty()} $marker" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("${day.date.dayOfMonth}$marker", fontSize = 15.sp,
                                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                day.isToday -> colors.accent
                                                day.inCurrentMonth -> colors.body
                                                else -> colors.muted
                                            })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (monthly && offset != 0) {
                BarAction("回到今天") { offset = 0 }
            }
            SectionLabel("今天 · $today · 北京时间")
            CalendarExtras(year, holidays) { holidays = it }
        }
    }
}

@Composable
private fun CalendarExtras(year: Int, holidays: List<HolidayDay>, loaded: (List<HolidayDay>) -> Unit) {
    val context = LocalContext.current
    val feeds = remember(context) { calendarFeeds(context) }
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf<WeatherCity?>(null) }
    var weather by remember { mutableStateOf<Weather?>(null) }
    var loadingWeather by remember { mutableStateOf(false) }
    var loadingYear by remember { mutableStateOf<Int?>(null) }
    var failedWeather by remember { mutableStateOf(false) }
    var failedYear by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(feeds) {
        city = try {
            withContext(Dispatchers.IO) { feeds.city() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            WeatherCity.ZHENGZHOU
        }
    }
    GroupCard {
        ListRow("天气 · Open-Meteo", "仅在点击查询时发送城市中心坐标。不申请定位，记住上次查询的城市。")
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            WeatherCity.entries.forEach { option ->
                BarAction(if (city == option) "✓ ${option.label}" else option.label, !loadingWeather && city != null) {
                    if (city != option) {
                        city = option
                        weather = null
                        failedWeather = false
                    }
                }
            }
        }
        weather?.let { result ->
            ListRow("${city?.label} · ${result.text} ${result.currentTemp}", "最低 ${result.low} · 最高 ${result.high}")
        }
        if (failedWeather) ListRow("天气查询失败", "请稍后重试。已有结果为上次查询值。")
        Box(Modifier.padding(12.dp)) {
            PrimaryButton(if (loadingWeather) "查询中…" else "联网查询天气", !loadingWeather && city != null) {
                loadingWeather = true
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) { feeds.weather(city) }
                        failedWeather = result == null
                        if (result != null) weather = result
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failedWeather = true
                    } finally {
                        loadingWeather = false
                    }
                }
            }
        }
    }
    SectionLabel("节假日与调休 · Timor")
    GroupCard {
        ListRow("仅供参考，不调整课表", "查询仅发送年份。休为放假，班为补班；未标注不代表正常上课。以学校通知为准。")
        if (failedYear == year) ListRow("未获取到 $year 年有效数据", "请稍后重试，保留上次查询结果。")
        if (holidays.firstOrNull()?.date?.year == year) {
            ListRow("已标注 $year 年节假日", holidays.joinToString("\n") {
                "${it.date} · ${it.name} · ${if (it.isOff) "休" else "班"}"
            })
        }
        Box(Modifier.padding(12.dp)) {
            PrimaryButton(if (loadingYear == null) "联网查询 $year 年节假日" else "查询中…", loadingYear == null) {
                loadingYear = year
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) { feeds.holidays(year) }
                        failedYear = if (result == null) year else null
                        if (result != null) loaded(result)
                    } finally {
                        loadingYear = null
                    }
                }
            }
        }
    }
}

@Composable
fun FocusScreen(client: LightZClient, back: () -> Unit) {
    val service = client.focus
    val scope = rememberCoroutineScope()
    var timer by remember(service) { mutableStateOf<TimerSnapshot?>(null) }
    var busy by remember(service) { mutableStateOf(false) }
    var failed by remember(service) { mutableStateOf(false) }
    var now by remember(service) { mutableLongStateOf(System.currentTimeMillis()) }
    var tag by rememberSaveable { mutableStateOf("学习") }
    val colors = LightZTheme.colors

    fun update(operation: suspend () -> TimerSnapshot) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                timer = operation()
                now = System.currentTimeMillis()
                failed = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(service) { update { service.snapshot() } }
    LaunchedEffect(service, timer, failed) {
        while (!failed) {
            val current = timer ?: break
            now = System.currentTimeMillis()
            if (PomodoroClock.isFinished(current, now)) {
                update { service.finish(completed = true).first }
                break
            }
            delay(if (current.idle || current.paused) 30_000L else 1_000L)
        }
    }

    Column(Modifier.fillMaxSize()) {
        LightZTopBar("专注计时", start = { BarAction("返回", onClick = back) })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
            GroupCard {
                val current = timer
                when {
                    failed -> ListRow("无法更新计时", "点按重新读取本机记录") { update { service.snapshot() } }
                    current == null -> ListRow("正在读取计时…")
                    else -> Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val nextBreak = current.idle && current.phase.isBreak
                        val title = when {
                            nextBreak -> "专注已结束 · 建议${current.phase.label}"
                            current.paused -> "${current.phase.label}已暂停"
                            current.tagName.isNotBlank() -> "${current.phase.label} · ${current.tagName}"
                            else -> current.phase.label
                        }
                        Text(title, color = colors.title, fontWeight = FontWeight.Bold)
                        if (!nextBreak) {
                            Text(PomodoroClock.format(PomodoroClock.remainingSeconds(current, now)),
                                Modifier.padding(vertical = 12.dp), color = colors.body, fontSize = 38.sp,
                                fontWeight = FontWeight.Bold)
                        }
                        if (current.idle && !nextBreak) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                listOf("学习", "阅读", "其他").forEach { choice ->
                                    BarAction(if (choice == tag) "✓ $choice" else choice) { tag = choice }
                                }
                            }
                        }
                        when {
                            nextBreak -> {
                                PrimaryButton("开始${current.phase.label}", !busy) { update { service.startBreak() } }
                                BarAction("继续专注", !busy) { update { service.start(tagName = tag) } }
                            }
                            current.idle -> PrimaryButton("开始专注", !busy) { update { service.start(tagName = tag) } }
                            else -> {
                                PrimaryButton(if (current.paused) "继续" else "暂停", !busy) {
                                    update { if (current.paused) service.resume() else service.pause() }
                                }
                                BarAction("提前结束", !busy) { update { service.finish(completed = false).first } }
                            }
                        }
                    }
                }
            }
            FocusStatistics(client, now)
        }
    }
}

@Composable
private fun FocusStatistics(client: LightZClient, now: Long) {
    val records by remember(client) { client.focus.records() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val offset = 480
    val day = FocusStats.dayKey(now, offset)
    val summary = remember(records, day) { FocusStats.summarize(records, now, offset) }
    val totals = remember(records) { FocusStats.secondsByDay(records, offset) }
    val streak = remember(totals, day) { FocusHeatmap.streak(totals, day) }
    val colors = LightZTheme.colors
    SectionLabel("专注统计 · 每日 ${FocusStats.DAY_START_HOUR} 点起算")
    GroupCard {
        if (records.isEmpty()) {
            ListRow("还没有专注记录", "结束一次专注后，这里将显示时长与完成次数。")
        } else {
            listOf("今天" to summary.today, "本周" to summary.week, "本月" to summary.month,
                "今年" to summary.year, "累计" to summary.allTime).forEach { (period, value) ->
                ListRow("$period · ${FocusStats.humanDuration(value.seconds)}", "完成 ${value.sessions} 次")
            }
        }
    }
    if (records.isEmpty()) return
    SectionLabel("最近 12 周 · 已连续专注 $streak 天")
    GroupCard {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            remember(day) { FocusHeatmap.build(day, 12) }.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.days.forEach { date ->
                        val seconds = totals[date] ?: 0
                        val intensity = FocusHeatmap.intensity(FocusStats.heatTier(seconds))
                        Box(Modifier.size(12.dp)
                            .background(if (date == null) Color.Transparent else lerp(colors.line, colors.accent, intensity), RoundedCornerShape(3.dp))
                            .clearAndSetSemantics {
                                if (date != null) contentDescription = "$date ${FocusStats.humanDuration(seconds)}"
                            })
                    }
                }
            }
        }
        summary.perTag.forEach { item -> ListRow(item.tagName, FocusStats.humanDuration(item.totals.seconds)) }
    }
}
