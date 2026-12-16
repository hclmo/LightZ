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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppUiState
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SmartisanTextField

/**
 * 原生登录：登录只是统一认证，不在登录流程里选择线路。
 * 学号密码交给 SDK 统一认证接口，不保存密码；成功后只在本机加密保存 CAS 会话凭证。
 * 访问入口在「我的」中单独切换；WebVPN 需要额外网页验证或 CAS 票据不足时再进入官方页面。
 */
@Composable
fun LoginScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onNativeLogin: (String, String) -> Unit,
    onOpenOfficial: () -> Unit,
) {
    var account by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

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
            SectionLabel("统一身份认证")
            GroupCard {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "一次登录即可。CAS 会话凭证只在本机加密保存，直连与 WebVPN 同步都会复用它。",
                        color = LightZTheme.colors.muted,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(10.dp))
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
                        "密码只用于向学校统一认证发起登录，不写入本机。登录后保存的是会话凭证，不保存密码。",
                        color = LightZTheme.colors.muted,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = if (state.syncing) (state.syncMessage.ifBlank { "请稍候…" }) else "登录",
                        enabled = !state.syncing && account.isNotBlank() && password.isNotBlank(),
                        onClick = { onNativeLogin(account, password) },
                    )
                }
            }
            state.error?.let { error ->
                ListRow("登录提示", error)
            }
            if (state.syncing && state.syncMessage.isNotBlank()) {
                ListRow("当前进度", state.syncMessage)
            }

            SectionLabel("官方页面")
            GroupCard {
                ListRow(
                    title = "打开学校官方页面",
                    subtitle = "需要短信/扫码二次验证，或 WebVPN 门户要求网页确认时使用；登录后同样保存会话并自动同步",
                    onClick = onOpenOfficial,
                )
            }
        }
    }
}
