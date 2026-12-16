package com.lightz.app.ui.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.AppUiState
import com.lightz.app.platform.AuthKind
import com.lightz.app.platform.formatSyncTime
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.ChoiceStrip
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.core.access.AccessMode
import com.lightz.core.access.AccessPolicy
import kotlinx.coroutines.launch

@Composable
fun MeScreen(
    state: AppUiState,
    graph: AppGraph,
    onBack: (() -> Unit)? = null,
    onConnect: () -> Unit,
    onOpenOfficial: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenLicense: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val modes = listOf(AccessMode.AUTO, AccessMode.DIRECT, AccessMode.WEBVPN)
    val accountsImpl = graph.sdk

    Column(modifier.fillMaxSize()) {
        if (onBack != null) {
            LightZTopBar(title = "我的", start = { BarAction("返回", onClick = onBack) })
        } else {
            LightZTopBar(title = "我的")
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 24.dp),
        ) {
            SectionLabel("连接状态")
            GroupCard {
                ListRow(
                    title = if (state.loggedIn) "已连接教务" else "尚未连接教务",
                    subtitle = when {
                        state.loggedIn && state.account.isNotBlank() -> "本机账号 ${maskAccount(state.account)} · ${if (state.authKind == AuthKind.PAGE) "官方页面会话" else "原生会话"}"
                        else -> "连接后由 Core 从云端拉取课表并缓存"
                    },
                )
                com.lightz.app.ui.theme.LineDivider()
                ListRow("当前访问入口", AccessPolicy.resolveMode(state.mode))
                com.lightz.app.ui.theme.LineDivider()
                ListRow("最近同步", formatSyncTime(state.day?.fetchedAt ?: state.lastSyncAt))
                if (state.syncMessage.isNotBlank()) {
                    com.lightz.app.ui.theme.LineDivider()
                    ListRow("同步状态", state.syncMessage)
                }
                if (state.needsReconnect) {
                    com.lightz.app.ui.theme.LineDivider()
                    ListRow("授权状态", "登录会话已失效，请重新连接")
                }
            }
            state.error?.let { NoticeCard(it) }
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!state.loggedIn) {
                    PrimaryButton("连接教务", enabled = !state.syncing, onClick = onConnect)
                } else {
                    PrimaryButton(
                        text = if (state.syncing) (state.syncMessage.ifBlank { "同步中…" }) else "立即同步云端课表",
                        enabled = !state.syncing,
                        onClick = { graph.refresh() },
                    )
                    if (state.needsReconnect) {
                        ListRow("重新连接教务", "会话失效后需要再次登录或进入官方页面", onClick = onConnect)
                    }
                }
            }

            SectionLabel("访问入口")
            GroupCard {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    ChoiceStrip(
                        options = listOf("自动选择", "校园网直连", "校外 WebVPN"),
                        selectedIndex = modes.indexOf(state.mode).let { if (it < 0) 0 else it },
                        onSelect = { graph.setAccessMode(modes[it]) },
                    )
                    Text(
                        when (state.mode) {
                            AccessMode.AUTO -> "网络不确定时默认走 WebVPN。切换后可按需重新连接教务。"
                            AccessMode.DIRECT -> "只在确认已接入校园网时使用；不靠 Wi-Fi 名称或定位判断。"
                            AccessMode.WEBVPN -> "校外必须经学校官方 WebVPN；登录凭证由本机加密保存。"
                        },
                        modifier = Modifier.padding(start = 2.dp, top = 4.dp, bottom = 6.dp),
                        color = LightZTheme.colors.muted,
                        fontSize = 13.sp,
                    )
                }
            }

            SectionLabel("缓存与隐私")
            GroupCard {
                ListRow(
                    title = "外观与课表设置",
                    subtitle = "深浅色、周末显示、课程块与背景",
                    onClick = onOpenAppearance,
                )
                com.lightz.app.ui.theme.LineDivider()
                ListRow(
                    title = "清除课表缓存",
                    subtitle = "移除本机教务课表与同步标记，保留自定义日程与学期",
                    onClick = { confirmClear = true },
                )
                com.lightz.app.ui.theme.LineDivider()
                ListRow(
                    title = "退出本机账号",
                    subtitle = "清理本机会话、课表、日程、专注、校园卡与电费记录，不等于学校全站登出",
                    onClick = { confirmSignOut = true },
                )
            }
            if (confirmClear) {
                NoticeCard("确认清除本机教务课表缓存？自定义日程会保留。")
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BarAction("确认清除", onClick = {
                        confirmClear = false
                        graph.clearAcademicCache()
                    })
                    BarAction("取消", onClick = { confirmClear = false })
                }
            }
            if (confirmSignOut) {
                NoticeCard("确认退出本机账号？本机会话 Cookie 与全部个人数据会被清除，学校全站登录状态不受影响。")
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BarAction("确认退出", onClick = {
                        confirmSignOut = false
                        graph.signOut()
                    })
                    BarAction("取消", onClick = { confirmSignOut = false })
                }
            }

            SectionLabel("关于与致谢")
            GroupCard {
                ListRow("郑在轻工 · LightZ", "非官方校园助手 · 0.1.0 开发版")
                com.lightz.app.ui.theme.LineDivider()
                ListRow("绝不收集学校密码", "密码只用于向学校官方统一认证发起登录，不写入本机；会话 Cookie 加密保存在本机。")
                com.lightz.app.ui.theme.LineDivider()
                ListRow("ZZULIpocket", "全量业务迁移基线 · MIT 许可")
                com.lightz.app.ui.theme.LineDivider()
                ListRow("zzuli-caslogin-sdk", "统一身份认证与单点登录参考")
                com.lightz.app.ui.theme.LineDivider()
                ListRow("zzuli-grade-monitor", "校外 WebVPN 与成绩提醒场景参考")
                com.lightz.app.ui.theme.LineDivider()
                ListRow("Smartisan UI Skill", "界面风格参考 · 设计师 Paix Chan · CC BY 4.0", onClick = onOpenLicense)
                com.lightz.app.ui.theme.LineDivider()
                ListRow("开源许可", "查看第三方许可说明", onClick = onOpenLicense)
            }
        }
    }
}

private fun maskAccount(account: String): String =
    if (account.length <= 4) account else account.take(2) + "****" + account.takeLast(2)
