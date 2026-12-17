package com.lightz.app.ui.study

import android.net.Uri
import android.webkit.WebView
import com.lightz.core.access.OfficialAcademicPage

/**
 * 官方登录成功后，如果落在 WebVPN 门户或教务首页，自动寻找「教务」链接进入学生页，
 * 这样不需要用户自己再点一次，会话凭证也能被自动捕获。找不到链接时调用 [onMissing]。
 * 同时扫描同源 iframe/frame，兼容门户把导航放在框架页里的情况。
 */
internal fun autoEnterAcademic(view: WebView, official: OfficialAcademicPage, onMissing: () -> Unit) {
    val js = """
        (() => {
          const seen = new Set();
          const docs = [];
          const visit = (doc) => {
            if (!doc || seen.has(doc)) return;
            seen.add(doc);
            docs.push(doc);
            try {
              for (const frame of Array.from(doc.querySelectorAll('iframe,frame'))) {
                visit(frame.contentDocument);
              }
            } catch (e) {}
          };
          visit(document);
          for (const doc of docs) {
            const links = Array.from(doc.querySelectorAll('a'));
            const hit = links.find(a => {
              const text = (a.textContent || '').replace(/\s+/g, '');
              const href = a.href || '';
              return /本科教务|教务系统|教务管理|教务/.test(text) || /\/student\//.test(href) || /jwgl/i.test(href);
            });
            if (hit && hit.href) return hit.href;
          }
          return '';
        })()
    """.trimIndent()
    view.evaluateJavascript(js) { raw ->
        val href = runCatching { org.json.JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
        val uri = runCatching { Uri.parse(href) }.getOrNull()
        if (href.isNotBlank() && uri != null && uri.scheme == "https" && uri.host in official.allowedHosts) {
            view.loadUrl(href)
        } else {
            onMissing()
        }
    }
}
