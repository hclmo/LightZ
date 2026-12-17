package com.lightz.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.AppUiState
import com.lightz.app.ui.features.FeaturesScreen
import com.lightz.app.ui.features.WebVpnGuideUrl
import com.lightz.app.ui.life.CardScreen
import com.lightz.app.ui.life.EnergyScreen
import com.lightz.app.ui.login.LoginScreen
import com.lightz.app.ui.me.LicenseScreen
import com.lightz.app.ui.me.MeScreen
import com.lightz.app.ui.schedule.CourseDetailScreen
import com.lightz.app.ui.schedule.PlanEditorScreen
import com.lightz.app.ui.schedule.ScheduleScreen
import com.lightz.app.ui.study.AcademicDataScreen
import com.lightz.app.ui.study.HiddenSyncHost
import com.lightz.app.ui.study.OfficialAcademicScreen
import com.lightz.app.ui.theme.AppearanceScreen
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.BottomBar
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SubPage
import com.lightz.app.ui.today.TodayScreen
import com.lightz.app.ui.tools.CalendarScreen
import com.lightz.app.ui.tools.FocusScreen
import com.lightz.app.ui.tools.WidgetPreviewScreen
import com.lightz.core.access.AccessMode
import com.lightz.core.access.AccessPolicy
import com.lightz.core.access.AccessRoute
import com.lightz.core.plans.Plan
import com.lightz.core.preferences.DarkMode
import com.lightz.core.schedule.ScheduleText
import com.lightz.core.schedule.Session
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val graph by viewModels<AppGraph>()
    private var requestedTab by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedTab = routeTab(intent)
        setContent { LightZApp(graph, requestedTab) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab = routeTab(intent)
    }

    private fun routeTab(intent: Intent?): Int = when (intent?.action) {
        com.lightz.app.widget.ScheduleWidgets.ACTION_SCHEDULE -> 1
        else -> 0
    }
}

private fun routeFor(mode: AccessMode): AccessRoute = when (mode) {
    AccessMode.DIRECT -> AccessRoute.CAMPUS
    AccessMode.WEBVPN, AccessMode.AUTO -> AccessRoute.WEBVPN
}

@Composable
private fun LightZApp(graph: AppGraph, requestedTab: Int) {
    val state by graph.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(requestedTab) }
    var page by rememberSaveable { mutableStateOf("") }
    var officialRoute by remember { mutableStateOf<AccessRoute?>(null) }
    var officialOpenedAt by remember { mutableStateOf(0L) }
    var selectedSessions by remember { mutableStateOf<List<Session>>(emptyList()) }
    var editingPlan by remember { mutableStateOf<Plan?>(null) }
    var initialWeekday by remember { mutableStateOf<Int?>(null) }
    var initialUnit by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(requestedTab) { tab = requestedTab }

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.onFailure {
            Toast.makeText(context, "没有可打开链接的浏览器", Toast.LENGTH_SHORT).show()
        }
    }

    val dark = when (state.prefs.darkMode) {
        DarkMode.SYSTEM -> isSystemInDarkTheme()
        DarkMode.LIGHT -> false
        DarkMode.DARK -> true
    }

    LaunchedEffect(state.loggedIn, state.syncing, state.lastSyncAt, page) {
        if (page == "登录" && state.loggedIn && !state.syncing && state.lastSyncAt != null) {
            page = ""
        }
    }
    LaunchedEffect(state.syncing, state.lastSyncAt, officialRoute) {
        val route = officialRoute ?: return@LaunchedEffect
        if (!state.syncing && state.lastSyncAt != null && state.lastSyncAt!! >= officialOpenedAt && state.authKind == null) return@LaunchedEffect
        if (!state.syncing && state.lastSyncAt != null && state.lastSyncAt!! >= officialOpenedAt) {
            officialRoute = null
        }
    }

    LightZTheme(dark = dark) {
        Box(Modifier.fillMaxSize().background(LightZTheme.colors.page).windowInsetsPadding(WindowInsets.safeDrawing)) {
            HiddenSyncHost(graph = graph, state = state)
            BackHandler(enabled = officialRoute != null || page.isNotEmpty() || tab != 0) {
                when {
                    officialRoute != null -> officialRoute = null
                    page == "日程编辑" -> page = if (selectedSessions.isNotEmpty()) "课程详情" else ""
                    page.isNotEmpty() -> page = ""
                    tab != 0 -> tab = 0
                }
            }
            val activeRoute = officialRoute
            if (activeRoute != null) {
                OfficialAcademicScreen(
                    route = activeRoute,
                    status = state.syncMessage,
                    onReady = { session, url -> graph.onPageReady(activeRoute, session, url) },
                    onClose = { officialRoute = null },
                )
            } else {
                Scaffold(
            containerColor = LightZTheme.colors.page,
            bottomBar = {
                if (page.isEmpty()) BottomBar(selected = tab) { tab = it }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when {
                    page == "登录" -> LoginScreen(
                        state = state,
                        onBack = { page = "" },
                        onNativeLogin = { account, password -> graph.loginNative(account, password) },
                        onOpenOfficial = {
                            officialOpenedAt = System.currentTimeMillis()
                            officialRoute = routeFor(state.mode)
                        },
                    )
                    page.isNotEmpty() -> AppPage(
                        page = page,
                        state = state,
                        graph = graph,
                        selectedSessions = selectedSessions,
                        editingPlan = editingPlan,
                        initialWeekday = initialWeekday,
                        initialUnit = initialUnit,
                        onBack = {
                            page = when (page) {
                                "日程编辑" -> if (selectedSessions.isNotEmpty()) "课程详情" else ""
                                else -> ""
                            }
                        },
                        onNavigate = { page = it },
                        onConnect = { page = "登录" },
                        onSelectCourse = { sessions ->
                            selectedSessions = sessions
                            page = "课程详情"
                        },
                        onEditPlan = { plan, weekday, unit ->
                            editingPlan = plan
                            initialWeekday = weekday
                            initialUnit = unit
                            page = "日程编辑"
                        },
                        onSaved = { page = "" },
                    )
                    else -> when (tab) {
                        0 -> TodayScreen(
                            state = state,
                            onConnect = { page = "登录" },
                            onRefresh = { graph.refresh() },
                            onCourse = { sessions ->
                                selectedSessions = sessions
                                page = "课程详情"
                            },
                        )
                        1 -> ScheduleScreen(
                            state = state,
                            onConnect = { page = "登录" },
                            onRefresh = { graph.refresh() },
                            onPrevWeek = { graph.selectWeek(state.week - 1) },
                            onNextWeek = { graph.selectWeek(state.week + 1) },
                            onSemester = { page = "选学期" },
                            onOverview = { page = "课程总览" },
                            onOpenSlot = { sessions ->
                                selectedSessions = sessions
                                page = "课程详情"
                            },
                            onAddPlan = { weekday, unit ->
                                editingPlan = null
                                initialWeekday = weekday
                                initialUnit = unit
                                selectedSessions = emptyList()
                                page = "日程编辑"
                            },
                        )
                        2 -> FeaturesScreen(
                            onOpenStudy = { page = it },
                            onOpenCalendar = { page = "日历" },
                            onOpenFocus = { page = "专注" },
                            onOpenAppearance = { page = "外观" },
                            onOpenWidgetPreview = { page = "桌面组件" },
                            onOpenCard = { page = "校园卡" },
                            onOpenEnergy = { page = "电费" },
                            onOpenGuide = { openUrl(WebVpnGuideUrl) },
                        )
                        else -> MeScreen(
                            state = state,
                            graph = graph,
                            onConnect = { page = "登录" },
                            onOpenOfficial = {
                                officialOpenedAt = System.currentTimeMillis()
                                officialRoute = routeFor(state.mode)
                            },
                            onOpenAppearance = { page = "外观" },
                            onOpenLicense = { page = "许可" },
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
private fun AppPage(
    page: String,
    state: AppUiState,
    graph: AppGraph,
    selectedSessions: List<Session>,
    editingPlan: Plan?,
    initialWeekday: Int?,
    initialUnit: Int?,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onConnect: () -> Unit,
    onSelectCourse: (List<Session>) -> Unit,
    onEditPlan: (Plan?, Int?, Int?) -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    when (page) {
        "课程详情" -> CourseDetailScreen(
            state = state,
            sessions = selectedSessions,
            onBack = onBack,
            onEditPlan = { plan -> onEditPlan(plan, null, null) },
            onDeletePlan = { plan ->
                scope.launch {
                    runCatching {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            graph.sdk.schedule.deletePlan(plan.code, plan.semesterId)
                        }
                        graph.reload()
                    }
                    onBack()
                }
            },
        )
        "日程编辑" -> PlanEditorScreen(
            graph = graph,
            state = state,
            existing = editingPlan,
            initialWeekday = initialWeekday,
            initialUnit = initialUnit,
            onBack = onBack,
            onSaved = onSaved,
        )
        "成绩", "考试", "学籍", "空教室" -> AcademicDataScreen(
            kind = page,
            state = state,
            graph = graph,
            onBack = onBack,
            onConnect = onConnect,
        )
        "日历" -> CalendarScreen(onBack)
        "专注" -> FocusScreen(graph.sdk, onBack)
        "外观" -> AppearanceScreen(state.prefs, { graph.savePrefs(it) }, onBack)
        "桌面组件" -> WidgetPreviewScreen(graph, state, onBack)
        "校园卡" -> CardScreen(graph, onBack)
        "电费" -> EnergyScreen(graph, onBack)
        "许可" -> LicenseScreen(onBack)
        "选学期" -> SemesterPage(state, graph, onBack)
        "课程总览" -> CourseOverviewPage(state, onSelectCourse, onBack)
        else -> NoticeCard("页面不存在", Modifier.padding(12.dp))
    }
}

@Composable
private fun SemesterPage(state: AppUiState, graph: AppGraph, onBack: () -> Unit) {
    SubPage("选择学期", onBack) {
        if (state.terms.isEmpty()) {
            NoticeCard("暂无已同步学期。连接教务同步后会列出学校学期。")
            return@SubPage
        }
        SectionLabel("已同步学期")
        GroupCard {
            state.terms.forEachIndexed { index, semester ->
                if (index > 0) com.lightz.app.ui.theme.LineDivider()
                val current = state.currentTerm?.id == semester.id
                ListRow(
                    title = semester.displayName,
                    subtitle = buildString {
                        append("共 ${semester.weekCount} 周")
                        if (semester.startDate != null) append(" · 首周 ${semester.startDate}")
                        if (current) append(" · 当前选择")
                    },
                    onClick = {
                        graph.selectSemester(semester)
                        graph.reload()
                        onBack()
                    },
                )
            }
        }
        NoticeCard("切换学期只显示该学期的本地缓存；需要更新时请到课表页刷新云端数据。")
    }
}

@Composable
private fun CourseOverviewPage(
    state: AppUiState,
    onSelectCourse: (List<Session>) -> Unit,
    onBack: () -> Unit,
) {
    SubPage("课程总览", onBack) {
        val courses = state.courses
        if (courses.isEmpty()) {
            NoticeCard("暂无已同步课程。连接教务并同步后显示本学期全部课程。")
            return@SubPage
        }
        SectionLabel("本学期共 ${courses.size} 门课程")
        GroupCard {
            courses.forEachIndexed { index, course ->
                if (index > 0) com.lightz.app.ui.theme.LineDivider()
                val teachers = course.teachers.joinToString("、").ifBlank { "教师待定" }
                ListRow(
                    title = course.nameZh,
                    subtitle = "${ScheduleText.compressWeeks(course.weeks)} · ${course.sessions.size} 个时段 · $teachers",
                    onClick = { onSelectCourse(course.sessions) },
                )
            }
        }
    }
}
