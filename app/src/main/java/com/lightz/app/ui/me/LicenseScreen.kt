package com.lightz.app.ui.me

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SubPage

@Composable
fun LicenseScreen(onBack: () -> Unit) {
    val uri = LocalUriHandler.current

    SubPage("开源许可与致谢", onBack) {
        NoticeCard("郑在轻工（LightZ）是非官方校园助手，与郑州轻工业大学官方无关。界面风格改编自 Smartisan OS UI Kit（CC BY 4.0），业务迁移基线来自 ZZULIpocket（MIT）。")
        SectionLabel("参考与致谢")
        GroupCard {
            ListRow("ZZULIpocket · 泥轻助手", "全量业务迁移基线 · MIT 许可") {
                runCatching { uri.openUri("https://github.com/kelejichiya/ZZULIpocket") }
            }
            com.lightz.app.ui.theme.LineDivider()
            ListRow("zzuli-caslogin-sdk", "统一身份认证与 Kotlin API 参考") {
                runCatching { uri.openUri("https://github.com/ShiYioo/zzuli-caslogin-sdk") }
            }
            com.lightz.app.ui.theme.LineDivider()
            ListRow("zzuli-grade-monitor", "校外 WebVPN 与成绩提醒场景参考") {
                runCatching { uri.openUri("https://github.com/zeife4/zzuli-grade-monitor") }
            }
            com.lightz.app.ui.theme.LineDivider()
            ListRow("smartisan-ui-skill", "Smartisan 风格组件与交互规范 · lemonteaau") {
                runCatching { uri.openUri("https://github.com/lemonteaau/smartisan-ui-skill") }
            }
            com.lightz.app.ui.theme.LineDivider()
            ListRow("Smartisan OS UI Kit (Unofficial)", "原始设计由 Paix Chan 制作 · CC BY 4.0") {
                runCatching { uri.openUri("https://creativecommons.org/licenses/by/4.0/") }
            }
        }
        SectionLabel("许可文本")
        GroupCard {
            Text(
                "ZZULIpocket 采用 MIT 许可，允许使用、复制、修改与分发，保留版权与许可声明。\n" +
                    "Smartisan UI Skill 界面规范采用 CC BY 4.0，改编时保留署名与许可说明。\n" +
                    "本应用不包含或分发任何学校账号密码、个人课表或非公开响应数据；所有示例与测试均使用合成数据。",
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                color = LightZTheme.colors.body,
                fontSize = 13.sp,
            )
        }
        SectionLabel("数据来源与隐私")
        GroupCard {
            Column(Modifier.padding(16.dp)) {
                Text("本机保存", color = LightZTheme.colors.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("会话 Cookie 与账号仅加密保存在本机；不保存密码；清除课表或退出本机账号会清除对应数据。", color = LightZTheme.colors.muted, fontSize = 13.sp)
            }
        }
    }
}
