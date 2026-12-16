package com.lightz.app.ui.features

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
import com.lightz.app.ui.theme.SectionLabel

const val OfficialAcademicUrl = "https://jwgl.zzuli.edu.cn"
const val OfficialWebVpnUrl = "https://webvpn.zzuli.edu.cn/"
const val WebVpnGuideUrl = "https://ic.zzuli.edu.cn/2022/0104/c14804a335191/page.htm"

/**
 * 功能页只展示已有官方入口的组。校历、专注计时、生活、出行和支付没有可用数据源或实现时不占位。
 */
@Composable
fun FeaturesScreen(
    onOpenOfficial: (url: String, external: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        LightZTopBar(title = "功能")
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 18.dp),
        ) {
            SectionLabel("学习")
            GroupCard {
                ListRow(
                    title = "打开教务官网",
                    subtitle = "外部链接 · 在官方页面查看课表",
                    onClick = { onOpenOfficial(OfficialAcademicUrl, true) },
                )
                HorizontalDivider(thickness = 0.8.dp, color = LightZTheme.colors.line)
                ListRow(
                    title = "WebVPN 使用说明",
                    subtitle = "外部链接 · 学校信息中心说明",
                    onClick = { onOpenOfficial(WebVpnGuideUrl, true) },
                )
            }
        }
    }
}
