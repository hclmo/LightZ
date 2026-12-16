package com.lightz.app.platform

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.lightz.core.access.AccessRoute

enum class AuthKind { NATIVE, PAGE }

data class SavedSession(
    val account: String,
    val cookie: String,
    val route: AccessRoute,
    val kind: AuthKind,
    val pageUrl: String? = null,
)

/**
 * 本机会话凭证保管处：只保存Cookie、入口和最近一次教务页面地址，不保存密码。
 * 使用 Android Keystore -backed 的 EncryptedSharedPreferences 加密。
 */
class SessionVault(context: Context) {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context.applicationContext,
        "lightz_session",
        MasterKey.Builder(context.applicationContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun load(): SavedSession? {
        val account = prefs.getString("account", null) ?: return null
        val route = prefs.getString("route", null)?.let { runCatching { AccessRoute.valueOf(it) }.getOrNull() }
            ?: return null
        val kind = prefs.getString("kind", null)?.let { runCatching { AuthKind.valueOf(it) }.getOrNull() }
            ?: return null
        val cookie = prefs.getString("cookie", "").orEmpty()
        if (kind == AuthKind.NATIVE && cookie.isBlank()) return null
        return SavedSession(
            account = account,
            cookie = cookie,
            route = route,
            kind = kind,
            pageUrl = prefs.getString("pageUrl", null),
        )
    }

    fun save(session: SavedSession) {
        prefs.edit()
            .putString("account", session.account)
            .putString("cookie", session.cookie)
            .putString("route", session.route.name)
            .putString("kind", session.kind.name)
            .putString("pageUrl", session.pageUrl)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
