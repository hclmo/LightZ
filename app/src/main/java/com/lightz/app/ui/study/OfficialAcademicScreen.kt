package com.lightz.app.ui.study

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.core.access.AccessRoute
import com.lightz.core.access.WebVpnFlow
import com.lightz.core.access.officialAcademicPage
import com.lightz.core.access.OfficialAcademicPage
import com.lightz.core.android.web.WebSession
import com.lightz.core.storage.AuthenticatedPage

/**
 * 应用内官方教务页面：只允许访问学校统一认证与服务域名，不注入脚本。
 * 用户完成官方登录并进入教务学生页后，把当前已登录的 WebView 会话交给宿主同步。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficialAcademicScreen(
    route: AccessRoute,
    status: String,
    onReady: (AuthenticatedPage, String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val official = remember(route) { route.officialAcademicPage() }
    val session = remember(route) { WebSession(context.applicationContext) }
    var blocked by remember(route) { mutableStateOf(false) }
    var lastReportedUrl by remember(route) { mutableStateOf("") }
    var lastAutoNavUrl by remember(route) { mutableStateOf("") }
    var notice by remember(route) { mutableStateOf("") }
    val ready by rememberUpdatedState(onReady)

    Column(Modifier.fillMaxSize()) {
        LightZTopBar(
            title = if (route == AccessRoute.WEBVPN) "校方 WebVPN" else "校方教务",
            start = { BarAction("关闭", onClick = onClose) },
        )
        if (status.isNotBlank()) {
            ListRow("连接状态", status)
        }
        if (blocked) {
            NoticeCard("已阻止离开当前官方入口，只允许访问学校认证与教务页面。")
        }
        if (notice.isNotBlank()) {
            ListRow("提示", notice)
        }
        AndroidView(
            modifier = Modifier.weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.setSupportMultipleWindows(false)
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                            session.detach()
                            if (!Uri.parse(url).isAllowed(official)) {
                                view.stopLoading()
                                blocked = true
                            }
                        }

                        override fun onPageFinished(view: WebView, url: String) {
                            blocked = false
                            val uri = Uri.parse(url)
                            if (!uri.isAllowed(official)) return
                            CookieManager.getInstance().flush()
                            val prefix = official.academicPrefix(uri.host, uri.encodedPath.orEmpty())
                            if (prefix != null) {
                                session.attach(view, prefix)
                                if (url != lastReportedUrl) {
                                    lastReportedUrl = url
                                    ready(session, url)
                                }
                                return
                            }
                            if (uri.host == official.serviceHost && !uri.encodedPath.orEmpty().contains("login", ignoreCase = true) &&
                                url != lastAutoNavUrl) {
                                lastAutoNavUrl = url
                                autoEnterAcademic(view, official) {
                                    notice = "已登录官方页面，但未自动找到教务入口；请手动点击页面里的「教务系统」。"
                                }
                            }
                        }

                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            val allowed = request.url.isAllowed(official)
                            if (!allowed) blocked = true
                            return !allowed
                        }
                    }
                    loadUrl(official.entry)
                }
            },
            onRelease = { view ->
                session.detach()
                view.stopLoading()
                view.destroy()
            },
        )
    }
}

private fun Uri.isAllowed(page: OfficialAcademicPage): Boolean =
    scheme == "https" && userInfo == null && (port == -1 || port == 443) && host in page.allowedHosts
