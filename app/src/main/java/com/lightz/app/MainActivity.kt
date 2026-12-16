package com.lightz.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.ShellState
import com.lightz.app.ui.features.FeaturesScreen
import com.lightz.app.ui.me.MeScreen
import com.lightz.app.ui.schedule.ScheduleScreen
import com.lightz.app.ui.schedule.ScheduleUiState
import com.lightz.app.ui.theme.BottomBar
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.today.TodayScreen
import com.lightz.app.ui.today.TodayStatus
import com.lightz.app.ui.today.TodayUiState
import com.lightz.core.access.AccessMode

class MainActivity : ComponentActivity() {
    private val graph = AppGraph()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val shell by graph.state.collectAsStateWithLifecycle()
            LightZTheme {
                LightZShell(
                    shell = shell,
                    onSelect = graph::selectTab,
                    onConnect = { openOfficial(graph.connectUrl()) },
                    onRefresh = graph::refreshFromCache,
                    onPrevWeek = { graph.shiftWeek(-1) },
                    onNextWeek = { graph.shiftWeek(1) },
                    onOpenOfficial = { url, _ -> openOfficial(url) },
                    onSelectCampus = {
                        graph.selectCampus()
                        openOfficial(AppGraph.officialEntry(AccessMode.DIRECT))
                    },
                    onSelectWebVpn = {
                        graph.selectWebVpn()
                        openOfficial(AppGraph.officialEntry(AccessMode.WEBVPN))
                    },
                    onReconnect = { openOfficial(graph.connectUrl()) },
                    onClearCache = graph::clearAcademicCache,
                    onSignOut = graph::signOutLocal,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 浏览器返回不代表登录成功，这里不改连接状态。
    }

    private fun openOfficial(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "没有可打开官方页面的浏览器", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun LightZShell(
    shell: ShellState,
    onSelect: (Int) -> Unit,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onOpenOfficial: (String, Boolean) -> Unit,
    onSelectCampus: () -> Unit,
    onSelectWebVpn: () -> Unit,
    onReconnect: () -> Unit,
    onClearCache: () -> Unit,
    onSignOut: () -> Unit,
) {
    Scaffold(
        containerColor = LightZTheme.colors.page,
        bottomBar = { BottomBar(selected = shell.tab, onSelect = onSelect) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (shell.tab) {
                0 -> TodayScreen(
                    state = shell.toToday(),
                    onConnect = onConnect,
                    onRefresh = onRefresh,
                    onCourse = {},
                )
                1 -> ScheduleScreen(
                    state = ScheduleUiState(weekLabel = shell.weekLabel, courses = emptyList()),
                    onPreviousWeek = onPrevWeek,
                    onNextWeek = onNextWeek,
                    onEmptyCell = { _, _ -> },
                    onCourse = {},
                )
                2 -> FeaturesScreen(onOpenOfficial = onOpenOfficial)
                else -> MeScreen(
                    routeLabel = shell.routeLabel,
                    lastSyncText = shell.syncText,
                    onSelectCampus = onSelectCampus,
                    onSelectWebVpn = onSelectWebVpn,
                    onReconnect = onReconnect,
                    onClearCache = onClearCache,
                    onSignOut = onSignOut,
                )
            }
        }
    }
}

private fun ShellState.toToday(): TodayUiState = TodayUiState(
    weekLabel = weekLabel,
    dateLabel = dateLabel.ifBlank { "今天" },
    status = when {
        syncFailed -> TodayStatus.Failed
        hasCache -> TodayStatus.HasCourses
        else -> TodayStatus.NoCache
    },
    syncText = syncText,
    failureText = if (syncFailed) syncText else null,
)
