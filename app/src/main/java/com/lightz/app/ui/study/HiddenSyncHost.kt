package com.lightz.app.ui.study

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.AppUiState
import com.lightz.app.platform.AuthKind
import com.lightz.core.access.AccessRoute
import com.lightz.core.access.officialAcademicPage
import com.lightz.core.android.web.WebSession
import com.lightz.core.school.SchoolProfile

/**
 * 常驻的隐藏 WebView：App 启动或页面会话刷新时自动重新加载上次的教务页面地址，
 * 让 WebView CookieManager 中保存的 WebVPN/CAS 会话被复用。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HiddenSyncHost(graph: AppGraph, state: AppUiState) {
    if (!state.loggedIn || state.authKind != AuthKind.PAGE) return
    val route = state.pageSyncRoute ?: AccessRoute.WEBVPN
    val url = state.pageSyncUrl
    val nonce = state.pageSyncNonce
    val context = LocalContext.current
    val official = remember(route) { route.officialAcademicPage() }
    val session = remember(route) { WebSession(context.applicationContext) }
    var webView by remember(route) { mutableStateOf<WebView?>(null) }
    var lastAutoNav by remember(route) { mutableStateOf("") }
    val latestGraph by rememberUpdatedState(graph)
    AndroidView(
        modifier = Modifier.size(1.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(1, 1)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, finishedUrl: String) {
                        CookieManager.getInstance().flush()
                        val uri = Uri.parse(finishedUrl)
                        val host = uri.host.orEmpty()
                        val prefix = official.academicPrefix(host, uri.encodedPath.orEmpty())
                        if (prefix != null) {
                            session.attach(view, prefix)
                            latestGraph.onHiddenPageReady(route, session, finishedUrl)
                        } else if (host == SchoolProfile.SSO_BASE.removePrefix("https://") ||
                            uri.encodedPath.orEmpty().contains("login", ignoreCase = true)
                        ) {
                            session.detach()
                            latestGraph.onHiddenPageExpired()
                        } else if (host == official.serviceHost && finishedUrl != lastAutoNav) {
                            lastAutoNav = finishedUrl
                            autoEnterAcademic(view, official) { latestGraph.onHiddenPageExpired() }
                        }
                    }
                }
                webView = this
            }
        },
        onRelease = { view ->
            session.detach()
            view.stopLoading()
            view.destroy()
            if (webView === view) webView = null
        },
    )
    LaunchedEffect(url, nonce) {
        val view = webView ?: return@LaunchedEffect
        val target = url ?: return@LaunchedEffect
        val uri = Uri.parse(target)
        if (uri.scheme == "https" && uri.host in official.allowedHosts) {
            view.loadUrl(target)
        } else {
            latestGraph.onHiddenPageExpired()
        }
    }
}
