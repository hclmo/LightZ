package com.lightz.app.ui.me

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel

/**
 * 本机连接与隐私设置。退出只清理这台设备上的本机账号，不会登出学校全站。
 * 页面不采集学校密码。
 */
@Composable
fun MeScreen(
    routeLabel: String,
    lastSyncText: String,
    onSelectCampus: () -> Unit,
    onSelectWebVpn: () -> Unit,
    onReconnect: () -> Unit,
    onClearCache: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        LightZTopBar(title = "我的")
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 18.dp),
        ) {
            SectionLabel("连接状态")
            GroupCard {
                ListRow(title = "当前入口", subtitle = routeLabel)
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(title = "最近同步", subtitle = lastSyncText)
            }
            Column(Modifier.padding(top = 12.dp)) {
                PrimaryButton(text = "重新连接", onClick = onReconnect)
            }

            SectionLabel("访问入口")
            GroupCard {
                ListRow(
                    title = "校内直连",
                    subtitle = "已在校园网时使用，不凭 Wi-Fi 名称判断",
                    onClick = onSelectCampus,
                )
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(
                    title = "校外 WebVPN",
                    subtitle = "不确定网络时建议选择，打开官方 WebVPN",
                    onClick = onSelectWebVpn,
                )
            }

            SectionLabel("缓存与隐私")
            GroupCard {
                ListRow(
                    title = "清除课表",
                    subtitle = "清除本机教务缓存，保留自定义日程",
                    onClick = onClearCache,
                )
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(
                    title = "退出本机账号",
                    subtitle = "只清理这台设备，不等于学校全站登出",
                    onClick = onSignOut,
                )
            }

            SectionLabel("关于与致谢")
            GroupCard {
                ListRow(title = "郑在轻工", subtitle = "本机查看课表，不收集学校密码")
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(title = "ZZULIpocket", subtitle = "完整功能迁移基线")
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(title = "zzuli-caslogin-sdk", subtitle = "统一身份认证参考")
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(title = "zzuli-grade-monitor", subtitle = "校外 WebVPN 与成绩提醒场景")
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(title = "smartisan-ui-skill", subtitle = "界面风格参考")
            }
        }
    }
}
