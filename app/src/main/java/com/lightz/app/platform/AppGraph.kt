package com.lightz.app.platform

import com.lightz.core.access.AccessMode
import com.lightz.core.access.AccessPolicy
import com.lightz.core.android.LightZFactory
import com.lightz.core.service.LightZClient
import com.lightz.core.widgets.WidgetSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * 应用只组装 SDK 与展示状态。课表、教学周和下一次上课都由 LightZ-core 计算。
 * 内存客户端不持久化；关闭浏览器不写入登录成功。
 */
class AppGraph(
    val client: LightZClient = LightZFactory.inMemory(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _state = MutableStateFlow(ShellState())
    val state: StateFlow<ShellState> = _state.asStateFlow()

    init {
        scope.launch {
            client.loadAccessMode()
            publishAccess()
            refreshToday()
        }
    }

    fun selectTab(index: Int) {
        _state.update { it.copy(tab = index.coerceIn(0, 3)) }
    }

    fun shiftWeek(delta: Int) {
        _state.update { current ->
            val next = (current.weekIndex + delta).coerceAtLeast(1)
            current.copy(weekIndex = next, weekLabel = WidgetSchedule.weekLabel(next))
        }
    }

    fun selectCampus() = selectMode(AccessMode.DIRECT)

    fun selectWebVpn() = selectMode(AccessMode.WEBVPN)

    /**
     * 尚未有受支持的授权回传。刷新只重读本机快照，不把页面关闭当成登录成功。
     */
    fun refreshFromCache() {
        scope.launch { refreshToday() }
    }

    fun clearAcademicCache() {
        _state.update {
            it.copy(
                hasCache = false,
                syncFailed = false,
                syncText = "已清除本机教务缓存",
                headline = null,
                timeText = null,
                roomText = null,
                rest = emptyList(),
            )
        }
    }

    fun signOutLocal() {
        client.close()
        _state.update {
            ShellState(
                tab = it.tab,
                routeLabel = AccessPolicy.resolveMode(AccessMode.AUTO),
                syncText = "已退出本机账号，不等于学校全站登出",
            )
        }
    }

    fun connectUrl(): String = officialEntry(_state.value.mode)

    private fun selectMode(mode: AccessMode) {
        scope.launch {
            client.setAccessMode(mode)
            publishAccess()
        }
    }

    private fun publishAccess() {
        val mode = client.accessMode()
        _state.update { it.copy(mode = mode, routeLabel = AccessPolicy.resolveMode(mode)) }
    }

    private suspend fun refreshToday() {
        val now = Clock.System.now().toLocalDateTime(TimeZone.of("Asia/Shanghai"))
        val week = client.agenda.weekOf(now.date)
        val plan = client.agenda.nextClassPlan(now.date, now.hour * 60 + now.minute)
        val failed = plan.statusTitle.isNotBlank() && !plan.isVacation && !plan.hasCourse
        _state.update { current ->
            current.copy(
                weekIndex = week ?: current.weekIndex,
                weekLabel = WidgetSchedule.weekLabel(week).ifBlank { "教学周待定" },
                dateLabel = WidgetSchedule.dateHeader("", now.date).trim(),
                headline = plan.name.ifBlank { plan.statusTitle }.ifBlank { null },
                timeText = plan.timeRange.ifBlank { null },
                roomText = plan.place.ifBlank { null },
                rest = plan.preview
                    .split("   ")
                    .map { it.removePrefix("→ ").trim() }
                    .filter { it.isNotBlank() }
                    .map { line ->
                        val parts = line.split(" ", limit = 2)
                        parts.getOrElse(1) { line } to parts.first()
                    },
                hasCache = plan.hasCourse,
                syncFailed = failed && !plan.hasCourse,
                syncText = when {
                    plan.hasCourse -> "已读取本机快照"
                    failed -> plan.statusMessage.ifBlank { "同步未成功，不能据此判断今天没课" }
                    else -> "还没有课表缓存"
                },
            )
        }
    }

    fun accessLabel(): String = AccessPolicy.resolveMode(client.accessMode())

    companion object {
        const val CAMPUS_LOGIN =
            "https://kys.zzuli.edu.cn/cas/login?service=https%3A%2F%2Fjwgl.zzuli.edu.cn%2Fcaslogin"
        const val WEBVPN_LOGIN = "https://webvpn.zzuli.edu.cn/login?cas_login=true"

        fun officialEntry(mode: AccessMode): String = when (mode) {
            AccessMode.DIRECT -> CAMPUS_LOGIN
            AccessMode.WEBVPN, AccessMode.AUTO -> WEBVPN_LOGIN
        }
    }
}

data class ShellState(
    val tab: Int = 0,
    val mode: AccessMode = AccessMode.AUTO,
    val routeLabel: String = AccessPolicy.resolveMode(AccessMode.AUTO),
    val weekIndex: Int = 1,
    val weekLabel: String = "教学周待定",
    val dateLabel: String = "",
    val headline: String? = null,
    val timeText: String? = null,
    val roomText: String? = null,
    val rest: List<Pair<String, String>> = emptyList(),
    val hasCache: Boolean = false,
    val syncFailed: Boolean = false,
    val syncText: String = "还没有课表缓存",
)
