package com.lightz.app.platform

import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lightz.app.ui.theme.clearWallpaper
import com.lightz.app.widget.ScheduleWidgets
import com.lightz.core.access.AccessMode
import com.lightz.core.access.AccessPolicy
import com.lightz.core.access.AccessRoute
import com.lightz.core.access.NetworkAuthenticatedPage
import com.lightz.core.access.WebVpnBridge
import com.lightz.core.access.WebVpnState
import com.lightz.core.android.LightZFactory
import com.lightz.core.android.net.OkHttpNetworkClient
import com.lightz.core.android.net.calendarFeeds
import com.lightz.core.android.storage.DataStoreKeyValueStore
import com.lightz.core.overview.CalendarFeeds
import com.lightz.core.preferences.Appearance
import com.lightz.core.preferences.UiPrefs
import com.lightz.core.qingguo.QingguoAuthExpired
import com.lightz.core.qingguo.QingguoPageTimetableSource
import com.lightz.core.qingguo.QingguoProtocolError
import com.lightz.core.qingguo.QingguoSession
import com.lightz.core.qingguo.QingguoTerm
import com.lightz.core.reports.AcademicReports
import com.lightz.core.schedule.Course
import com.lightz.core.schedule.Period
import com.lightz.core.schedule.Semester
import com.lightz.core.school.SchoolProfile
import com.lightz.core.schedule.Session
import com.lightz.core.service.DaySnapshot
import com.lightz.core.service.LightZClient
import com.lightz.core.service.TimetableSource
import com.lightz.core.service.daySnapshot
import com.lightz.core.storage.AuthenticatedPage
import com.lightz.core.sync.CoreError
import com.lightz.core.sync.SyncError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private class ActiveTimetableSource : TimetableSource {
    @Volatile
    var delegate: TimetableSource? = null
    override val sourceKey: String = QingguoSession.SOURCE
    override suspend fun fetchSemesters(): List<Semester> =
        delegate?.fetchSemesters() ?: throw CoreError.ReLoginRequired("请先连接教务")
    override suspend fun fetchTimetable(semesterId: Int): Pair<List<Session>, List<Period>> =
        delegate?.fetchTimetable(semesterId) ?: throw CoreError.ReLoginRequired("请先连接教务")
}

private data class LocalData(
    val day: DaySnapshot,
    val terms: List<Semester>,
    val periods: List<Period>,
    val week: Int,
    val sessions: List<Session>,
    val courses: List<Course>,
    val plans: List<com.lightz.core.plans.Plan>,
    val prefs: UiPrefs,
    val mode: AccessMode,
)

/**
 * App 只做状态适配：登录、会话复用、向 LightZ-core 提交刷新与清理请求，
 * 所有教学周、课程、冲突和统计由 SDK 计算。
 */
class AppGraph(private val app: Application) : AndroidViewModel(app) {
    private val network = OkHttpNetworkClient()
    private val preferences = DataStoreKeyValueStore(app)
    private val vault = SessionVault(app)
    private val appearance = Appearance(preferences)
    private val activeSource = ActiveTimetableSource()

    val calendar: CalendarFeeds = calendarFeeds(app)

    private var client: LightZClient = newClient()
    private var activePage: AuthenticatedPage? = null
    private var activeRoute: AccessRoute = AccessRoute.CAMPUS
    private var activeCookie: String = ""
    private var casCookie: String = ""
    private var installedMode: AccessMode? = null
    private val syncMutex = Mutex()

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    val sdk: LightZClient get() = client

    private fun newClient(): LightZClient = LightZFactory.persistent(
        app,
        timetableSource = activeSource,
        network = network,
        includePlans = true,
    )

    init {
        viewModelScope.launch { bootstrap() }
    }

    private suspend fun bootstrap() {
        val prefs = withContext(Dispatchers.IO) {
            runCatching { client.loadAccessMode() }
            runCatching { appearance.load() }.getOrDefault(UiPrefs())
        }
        val mode = client.accessMode()
        val saved = runCatching { vault.load() }.getOrNull()
        _state.update { it.copy(mode = mode, prefs = prefs) }
        if (saved != null) {
            when (saved.kind) {
                AuthKind.NATIVE -> {
                    casCookie = saved.cookie
                    installedMode = null
                    _state.update {
                        it.copy(
                            loggedIn = true,
                            account = saved.account,
                            authKind = AuthKind.NATIVE,
                            mode = mode,
                            syncMessage = "正在恢复教务会话…",
                        )
                    }
                    reloadLocalLocked()
                    syncMutex.withLock {
                        _state.update { it.copy(syncing = true) }
                        try {
                            ensureNativeRoute(saved.account, saved.cookie)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            _state.update {
                                it.copy(
                                    syncing = false,
                                    needsReconnect = true,
                                    syncMessage = friendlyError(error, login = true),
                                    error = friendlyError(error, login = true),
                                )
                            }
                            reloadLocalLocked()
                            return@withLock
                        }
                        doSyncLocked()
                    }
                }
                AuthKind.PAGE -> {
                    activeRoute = saved.route
                    _state.update {
                        it.copy(
                            loggedIn = true,
                            account = saved.account,
                            authKind = AuthKind.PAGE,
                            mode = mode,
                            syncing = true,
                            syncMessage = "正在恢复教务会话…",
                            pageSyncUrl = saved.pageUrl,
                            pageSyncRoute = saved.route,
                            pageSyncNonce = it.pageSyncNonce + 1,
                        )
                    }
                    reloadLocalLocked()
                }
            }
        } else {
            reloadLocalLocked()
        }
    }

    // ---------- 登录与会话 ----------

    fun loginNative(account: String, password: String) {
        if (_state.value.syncing) return
        val user = account.trim()
        if (user.isEmpty() || password.isEmpty()) {
            _state.update { it.copy(error = "请输入学号和密码") }
            return
        }
        viewModelScope.launch {
            syncMutex.lock()
            try {
                _state.update {
                    it.copy(syncing = true, syncMessage = "正在登录统一认证…", error = null, needsReconnect = false)
                }
                val result = withContext(Dispatchers.IO) {
                    val session = QingguoSession(network)
                    session.login(user, password)
                    val cookie = session.cookieHeader()
                    if (cookie.isBlank()) throw CoreError.ReLoginRequired("登录未返回有效会话")
                    val logged = session.account?.takeIf { it.isNotBlank() } ?: user
                    val previous = _state.value.account
                    if (previous.isNotBlank() && previous != logged) {
                        runCatching { client.schedule.clearAcademicCache() }
                    }
                    logged to cookie
                }
                val (logged, cookie) = result
                casCookie = cookie
                activeCookie = cookie
                installedMode = null
                vault.save(SavedSession(logged, cookie, AccessRoute.CAMPUS, AuthKind.NATIVE, null))
                _state.update {
                    it.copy(
                        loggedIn = true,
                        account = logged,
                        authKind = AuthKind.NATIVE,
                        error = null,
                        needsReconnect = false,
                        syncing = true,
                        syncMessage = "正在准备同步…",
                    )
                }
                try {
                    ensureNativeRoute(logged, cookie)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    installedMode = null
                    activePage = null
                    activeSource.delegate = null
                    _state.update {
                        it.copy(
                            syncing = false,
                            needsReconnect = true,
                            syncMessage = friendlyError(error, login = true),
                            error = friendlyError(error, login = true),
                        )
                    }
                    reloadLocalLocked()
                    return@launch
                }
                _state.update { it.copy(syncMessage = "正在同步课表…") }
                doSyncLocked()
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(syncing = false, syncMessage = "") }
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        syncing = false,
                        syncMessage = "",
                        error = friendlyError(error, login = true),
                        loggedIn = it.loggedIn && activePage != null,
                    )
                }
            } finally {
                syncMutex.unlock()
            }
        }
    }

    /**
     * 原生登录只产出一次 CAS 会话凭证；入口选择在「我的」里单独决定。
     * 直连时凭证直接请求 jwgl；WebVPN 时先用同一凭证打开门户并解析教务前缀，
     * 若门户仍停在登录页（票据不足以复用或结构变化），绝不假装成功，交给调用方提示官方页面。
     */
    private suspend fun ensureNativeRoute(account: String, cookie: String) {
        val mode = client.accessMode()
        if (activePage != null && installedMode == mode) return
        installNativeRoute(account, cookie)
        installedMode = mode
    }

    private suspend fun installNativeRoute(account: String, cookie: String): AccessRoute {
        val mode = client.accessMode()
        fun installCampus() {
            activeCookie = cookie
            activeRoute = AccessRoute.CAMPUS
            val page = NetworkAuthenticatedPage(network, activeRoute, cookieHeader = { activeCookie })
            activePage = page
            activeSource.delegate = QingguoPageTimetableSource(
                page,
                activeRoute,
                expectedAccount = account.takeIf { it.isNotBlank() },
            )
        }
        if (mode == AccessMode.DIRECT) {
            installCampus()
            return activeRoute
        }
        val bridge = WebVpnBridge(network)
        val result = runCatching { withContext(Dispatchers.IO) { bridge.openWithCas(cookie) } }.getOrNull()
        if (result?.state == WebVpnState.AUTHENTICATED) {
            val prefix = bridge.academicPrefix()
            if (prefix != null) {
                val webCookie = bridge.cookieHeader()
                activeRoute = AccessRoute.WEBVPN
                activeCookie = webCookie
                val page = NetworkAuthenticatedPage(
                    network,
                    activeRoute,
                    cookieHeader = { webCookie },
                    baseUrl = SchoolProfile.WEBVPN_BASE + prefix,
                )
                activePage = page
                activeSource.delegate = QingguoPageTimetableSource(
                    page,
                    activeRoute,
                    expectedAccount = account.takeIf { it.isNotBlank() },
                )
                return activeRoute
            }
            if (mode == AccessMode.WEBVPN) {
                throw CoreError.ReLoginRequired("已登录 CAS 但未找到 WebVPN 教务入口，请用官方页面登录")
            }
        } else if (mode == AccessMode.WEBVPN) {
            throw CoreError.ReLoginRequired(
                if (result?.needsUser == true) "此 CAS 凭证不能直接打开 WebVPN，请用官方页面完成统一认证"
                else "WebVPN 暂不可达，请检查网络或使用官方页面登录",
            )
        }
        installCampus()
        return activeRoute
    }

    /** 官方页面（WebView）进入教务学生页后调用；页面会话和 Cookie 由宿主保管。 */
    fun onPageReady(route: AccessRoute, page: AuthenticatedPage, url: String) {
        viewModelScope.launch {
            syncMutex.withLock {
                _state.update {
                    it.copy(
                        syncing = true,
                        syncMessage = "正在校验教务会话…",
                        error = null,
                        needsReconnect = false,
                        lastSyncAt = null,
                    )
                }
                val expected = _state.value.account.takeIf { it.isNotBlank() && _state.value.loggedIn }
                val source = QingguoPageTimetableSource(page, route, expectedAccount = expected)
                val account = try {
                    withContext(Dispatchers.IO) { source.verifyAccount() }
                } catch (cancelled: CancellationException) {
                    _state.update { it.copy(syncing = false, syncMessage = "") }
                    throw cancelled
                } catch (error: Exception) {
                    fail(error, login = true)
                    return@withLock
                }
                if (_state.value.account.isNotBlank() && _state.value.account != account) {
                    withContext(Dispatchers.IO) { runCatching { client.schedule.clearAcademicCache() } }
                }
                activeRoute = route
                activePage = page
                activeSource.delegate = source
                vault.save(SavedSession(account, "", route, AuthKind.PAGE, url))
                _state.update {
                    it.copy(
                        loggedIn = true,
                        account = account,
                        authKind = AuthKind.PAGE,
                        pageSyncUrl = url,
                        pageSyncRoute = route,
                        pageSyncNonce = it.pageSyncNonce + 1,
                        syncing = true,
                        syncMessage = "正在同步课表…",
                    )
                }
                doSyncLocked()
            }
        }
    }

    /** 常驻隐藏 WebView 恢复已保存页面会话后调用；仅在需要恢复时触发同步，不重复抢占已工作的页面会话。 */
    fun onHiddenPageReady(route: AccessRoute, page: AuthenticatedPage, url: String) {
        val current = _state.value
        val expected = current.account.takeIf { it.isNotBlank() && current.authKind == AuthKind.PAGE }
        val source = QingguoPageTimetableSource(page, route, expectedAccount = expected)
        activeRoute = route
        activePage = page
        activeSource.delegate = source
        if (current.syncing && current.syncMessage == "正在恢复教务会话…") {
            viewModelScope.launch {
                syncMutex.withLock {
                    _state.update { it.copy(syncMessage = "正在同步课表…") }
                    doSyncLocked()
                }
            }
        } else if (current.lastSyncAt == null && !current.syncing && current.needsReconnect) {
            viewModelScope.launch {
                syncMutex.withLock {
                    _state.update { it.copy(syncing = true, syncMessage = "正在同步课表…", needsReconnect = false) }
                    doSyncLocked()
                }
            }
        }
    }

    fun onHiddenPageExpired() {
        val current = _state.value
        if (current.syncing && current.syncMessage == "正在恢复教务会话…") {
            _state.update {
                it.copy(
                    syncing = false,
                    needsReconnect = true,
                    syncMessage = "登录会话已失效，显示本地缓存",
                    error = null,
                )
            }
        }
    }

    private suspend fun doSyncLocked() {
        _state.update { it.copy(syncing = true, error = null) }
        val now = System.currentTimeMillis()
        val result = withContext(Dispatchers.IO) {
            runCatching { client.schedule.syncAfterAuthorization(now) }
        }
        result.fold(
            onSuccess = { snapshot ->
                val syncError = snapshot.lastError
                if (syncError != null) {
                    val authExpired = syncError == SyncError.AuthorizationRequired
                    val message = if (authExpired) "登录会话已失效，显示本地缓存" else syncError.message
                    _state.update {
                        it.copy(
                            syncing = false,
                            syncMessage = message,
                            needsReconnect = authExpired,
                            error = if (it.loggedIn) null else message,
                        )
                    }
                    reloadLocalLocked()
                } else {
                    _state.update {
                        it.copy(
                            loggedIn = true,
                            syncing = false,
                            syncMessage = "已同步教务数据",
                            needsReconnect = false,
                            error = null,
                            lastSyncAt = snapshot.lastFetchedAt ?: now,
                        )
                    }
                    reloadLocalLocked()
                }
            },
            onFailure = { error ->
                val message = friendlyError(error)
                _state.update {
                    it.copy(
                        syncing = false,
                        syncMessage = message,
                        needsReconnect = error is CoreError.ReLoginRequired,
                        error = if (it.loggedIn) null else message,
                    )
                }
                reloadLocalLocked()
            },
        )
    }

    private suspend fun fail(error: Throwable, login: Boolean = false) {
        val message = friendlyError(error, login)
        _state.update {
            it.copy(
                syncing = false,
                syncMessage = message,
                needsReconnect = true,
                error = message,
            )
        }
        reloadLocalLocked()
    }

    fun refresh() {
        if (_state.value.syncing) return
        val current = _state.value
        if (current.authKind == null) {
            _state.update { it.copy(error = "请先连接教务") }
            return
        }
        if (current.authKind == AuthKind.PAGE && (activePage == null || current.needsReconnect)) {
            requestPageSync()
            return
        }
        viewModelScope.launch {
            syncMutex.withLock {
                if (_state.value.syncing) return@withLock
                _state.update { it.copy(syncing = true, syncMessage = "正在同步课表…") }
                val current = _state.value
                if (current.authKind == AuthKind.NATIVE && current.account.isNotBlank() && casCookie.isNotBlank()) {
                    try {
                        ensureNativeRoute(current.account, casCookie)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        installedMode = null
                        activePage = null
                        activeSource.delegate = null
                        _state.update {
                            it.copy(
                                syncing = false,
                                needsReconnect = true,
                                syncMessage = friendlyError(error, login = true),
                                error = friendlyError(error, login = true),
                            )
                        }
                        reloadLocalLocked()
                        return@withLock
                    }
                }
                doSyncLocked()
            }
        }
    }

    private fun requestPageSync() {
        val url = _state.value.pageSyncUrl ?: vault.load()?.pageUrl
        if (url.isNullOrBlank()) {
            _state.update { it.copy(error = "请重新连接教务，或使用学校官方页面登录") }
            return
        }
        _state.update {
            it.copy(
                syncing = true,
                syncMessage = "正在恢复教务会话…",
                error = null,
                pageSyncUrl = url,
                pageSyncNonce = it.pageSyncNonce + 1,
            )
        }
    }

    // ---------- 本地数据与设置 ----------

    private suspend fun reloadLocalLocked() {
        val data = withContext(Dispatchers.IO) {
            val day = client.daySnapshot()
            val terms = client.schedule.semesters()
            val periods = client.schedule.periods()
            val prefs = appearance.load()
            val mode = client.accessMode()
            val current = _state.value
            val term = day.semester
            val chosenWeek = term?.let { t ->
                when {
                    current.currentTerm?.id == t.id && current.week in t.weekIndices -> current.week
                    day.week != null && day.week in t.weekIndices -> day.week
                    else -> t.weekIndices.firstOrNull() ?: 1
                }
            } ?: current.week
            val sessions = term?.let { client.schedule.sessionsOfWeek(it.id, chosenWeek) }.orEmpty()
            val courses = term?.let { client.schedule.courses(it.id) }.orEmpty()
            val plans = term?.let { client.schedule.plans(it.id) }.orEmpty()
            LocalData(day, terms, periods, chosenWeek, sessions, courses, plans, prefs, mode)
        }
        _state.update {
            it.copy(
                day = data.day,
                todaySessions = data.day.remaining,
                week = data.week,
                terms = data.terms,
                currentTerm = data.day.semester,
                periods = data.periods,
                weekSessions = data.sessions,
                courses = data.courses,
                plans = data.plans,
                prefs = data.prefs,
                mode = data.mode,
            )
        }
        withContext(Dispatchers.Main) { ScheduleWidgets.refresh(app) }
    }

    fun reload() {
        viewModelScope.launch { reloadLocalLocked() }
    }

    fun selectWeek(week: Int) {
        viewModelScope.launch {
            val term = _state.value.currentTerm ?: return@launch
            if (week !in term.weekIndices) return@launch
            val data = withContext(Dispatchers.IO) {
                val sessions = client.schedule.sessionsOfWeek(term.id, week)
                week to sessions
            }
            _state.update { it.copy(week = data.first, weekSessions = data.second) }
        }
    }

    fun selectSemester(semester: Semester) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { client.schedule.setSemester(semester) } }
            reloadLocalLocked()
            _state.update { it.copy(syncMessage = "已切换学期：${semester.displayName}") }
        }
    }

    fun savePrefs(prefs: UiPrefs) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { appearance.save(prefs) }
            _state.update { it.copy(prefs = prefs.normalized()) }
            withContext(Dispatchers.Main) { ScheduleWidgets.refresh(app) }
        }
    }

    fun setAccessMode(mode: AccessMode) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { client.setAccessMode(mode) }
            installedMode = null
            if (_state.value.authKind == AuthKind.NATIVE && _state.value.loggedIn) {
                _state.update { it.copy(mode = mode, syncMessage = "访问入口已切换为「${AccessPolicy.resolveMode(mode)}」，正在复用 CAS 凭证同步") }
                refresh()
            } else {
                _state.update {
                    it.copy(
                        mode = mode,
                        syncMessage = "访问入口已切换为「${AccessPolicy.resolveMode(mode)}」" +
                            if (it.loggedIn) "，刷新或重新连接后生效" else "",
                    )
                }
            }
        }
    }

    fun clearAcademicCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { client.schedule.clearAcademicCache() } }
            reloadLocalLocked()
            _state.update { it.copy(syncMessage = "已清除本机课表缓存", error = null) }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            syncMutex.withLock {
                withContext(Dispatchers.IO) { runCatching { client.signOut() } }
                runCatching { clearWallpaper(app) }
                runCatching { vault.clear() }
                activePage = null
                activeCookie = ""
                casCookie = ""
                installedMode = null
                activeSource.delegate = null
                runCatching {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    WebStorage.getInstance().deleteAllData()
                }
                client = newClient()
                withContext(Dispatchers.IO) { runCatching { client.loadAccessMode() } }
                _state.value = AppUiState()
                reloadLocalLocked()
                _state.update { it.copy(syncMessage = "已退出本机账号，不等于学校全站登出") }
                withContext(Dispatchers.Main) { ScheduleWidgets.refresh(app) }
            }
        }
    }

    // ---------- 教务只读数据 ----------

    fun loadReport(kind: String, form: Map<String, String> = emptyMap()) {
        val page = activePage
        if (page == null) {
            _state.update { it.copy(reportError = "请先连接教务") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(reportLoading = kind, reportError = null) }
            try {
                val reports = AcademicReports(page)
                when (kind) {
                    "成绩" -> {
                        val grades = withContext(Dispatchers.IO) { reports.grades() }
                        _state.update { it.copy(grades = grades, reportLoading = null) }
                    }
                    "考试" -> {
                        val term = _state.value.currentTerm
                        val qingguoTerm = term?.let { runCatching { QingguoTerm.fromId(it.id) }.getOrNull() }
                        if (qingguoTerm == null || qingguoTerm.term !in 1..2) {
                            _state.update { it.copy(reportLoading = null, reportError = "当前学期无法查询考试") }
                        } else {
                            val exams = withContext(Dispatchers.IO) { reports.exams(qingguoTerm) }
                            _state.update { it.copy(exams = exams, reportLoading = null) }
                        }
                    }
                    "学籍" -> {
                        val profile = withContext(Dispatchers.IO) { reports.profile() }
                        _state.update { it.copy(profile = profile, reportLoading = null) }
                    }
                    "空教室" -> {
                        val rooms = withContext(Dispatchers.IO) { reports.freeRooms(form) }
                        _state.update { it.copy(rooms = rooms, reportLoading = null) }
                    }
                }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(reportLoading = null) }
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(reportLoading = null, reportError = friendlyError(error)) }
            }
        }
    }

    fun friendlyError(error: Throwable?, login: Boolean = false): String = when (error) {
        is CoreError.ReLoginRequired -> "登录已失效，请重新连接教务"
        is CoreError.Parse -> error.message ?: "教务返回数据格式变化，已保留旧缓存"
        is CoreError.Network -> error.message ?: "网络不可用，已保留旧缓存"
        is CoreError.BadCredentials -> error.message ?: "学号或密码错误"
        is CoreError.Server -> error.message ?: "服务返回错误"
        is CoreError.MfaRequired -> "需要完成短信验证，请使用官方页面登录"
        is QingguoAuthExpired -> "教务会话已失效，请重新连接"
        is QingguoProtocolError -> error.message ?: "登录未成功，请检查学号密码"
        is UnknownHostException -> "无法连接网络，请检查网络或切换访问入口"
        is SocketTimeoutException -> "连接超时，请稍后重试"
        is SSLException -> "安全连接失败，请检查网络或系统时间"
        else -> if (login) "登录未成功，请检查学号密码，或改用学校官方页面登录" else "操作未完成，请稍后重试"
    }
}
