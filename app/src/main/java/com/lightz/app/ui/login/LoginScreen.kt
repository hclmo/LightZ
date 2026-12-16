package com.lightz.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppUiState
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.ChoiceStrip
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SmartisanTextField
import com.lightz.core.access.AccessMode
import com.lightz.core.access.AccessPolicy

/**
 * 原生登录/Cookie 会话入口。
 * 学号密码交给 SDK 统一认证接口，不保存密码；成功后只在本机加密保存会话 Cookie。
 */
@Composable
fun LoginScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onNativeLogin: (String, String, AccessMode) -> Unit,
    onOpenOfficial: (AccessMode) -> Unit,
) {
    var account by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val modes = listOf(AccessMode.DIRECT, AccessMode.WEBVPN, AccessMode.AUTO)
    var modeIndex by rememberSaveable { mutableIntStateOf(if (state.mode == AccessMode.DIRECT) 0 else if (state.mode == AccessMode.WEBVPN) 1 else 2) }
    val mode = modes[modeIndex]

    Column(Modifier.fillMaxSize().background(LightZTheme.colors.page)) {
        LightZTopBar(
            title = "连接教务",
            start = { BarAction("返回", onClick = onBack) },
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 24.dp),
        ) {
            SectionLabel("访问入口")
            GroupCard {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    ChoiceStrip(
                        options = listOf("校内直连", "校外 WebVPN", "自动选择"),
                        selectedIndex = modeIndex,
                        onSelect = { modeIndex = it },
                    )
                    Text(
                        when (mode) {
                            AccessMode.DIRECT -> "仅限已接入校园网时使用；不靠 Wi-Fi 名称或定位判断。"
                            AccessMode.WEBVPN -> "校外请走学校 WebVPN；证书由学校官方页面校验。"
                            AccessMode.AUTO -> "网络不确定时默认走 WebVPN；进入后可在「我的」手动切换。"
                        },
                        modifier = Modifier.padding(start = 2.dp, top = 2.dp, bottom = 4.dp),
                        color = LightZTheme.colors.muted,
                        fontSize = 13.sp,
                    )
                }
            }

            SectionLabel("学号密码登录")
            GroupCard {
                Column(Modifier.padding(14.dp)) {
                    SmartisanTextField(
                        label = "学号",
                        value = account,
                        onValueChange = { account = it.trim() },
                        placeholder = "请输入学号",
                        keyboardType = KeyboardType.Number,
                        enabled = !state.syncing,
                    )
                    Spacer(Modifier.height(12.dp))
                    SmartisanTextField(
                        label = "密码",
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "请输入统一身份认证密码",
                        password = true,
                        enabled = !state.syncing,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "密码只用于向学校统一认证发起登录，不写入本机。登录成功后仅加密保存会话 Cookie。",
                        color = LightZTheme.colors.muted,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = if (state.syncing) (state.syncMessage.ifBlank { "正在登录…" }) else "登录",
                        enabled = !state.syncing && mode != AccessMode.WEBVPN && account.isNotBlank() && password.isNotBlank(),
                        onClick = { onNativeLogin(account, password, mode) },
                    )
                }
            }
            state.error?.let { error ->
                ListRow("登录失败", error)
            }
            if (mode == AccessMode.WEBVPN || state.needsReconnect) {
                ListRow("校外 WebVPN 说明", "WebVPN 的统一认证需在学校官方页面完成；原生学号密码登录仅用于校内直连。官方页面登录后本机会话自动复用并同步。")
            }

            SectionLabel("学校官方页面登录")
            GroupCard {
                ListRow(
                    title = "打开学校官方页面",
                    subtitle = "应用内打开 WebVPN / 教务官方登录页，登录后自动保存会话",
                    onClick = { onOpenOfficial(mode) },
                )
            }
            if (state.syncMessage.isNotBlank() && state.syncing) {
                ListRow("当前进度", state.syncMessage)
            }
        }
    }
}
