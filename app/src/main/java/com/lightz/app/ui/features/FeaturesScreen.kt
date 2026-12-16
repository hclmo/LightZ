package com.lightz.app.ui.features

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.LightZTopBar
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.SectionLabel

const val WebVpnGuideUrl = "https://ic.zzuli.edu.cn/2022/0104/c14804a335191/page.htm"

@Composable
fun FeaturesScreen(
    onOpenStudy: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenWidgetPreview: () -> Unit,
    onOpenCard: () -> Unit,
    onOpenEnergy: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        LightZTopBar(title = "功能")
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 22.dp),
        ) {
            SectionLabel("学习")
            GroupCard {
                row("成绩", "按学期读取教务成绩") { onOpenStudy("成绩") }
                divider()
                row("考试", "当前学期考试时间与地点") { onOpenStudy("考试") }
                divider()
                row("学籍", "读取本人在读信息，敏感字段默认遮蔽") { onOpenStudy("学籍") }
                divider()
                row("空教室", "读取教学楼空闲教室表") { onOpenStudy("空教室") }
            }
            SectionLabel("工具")
            GroupCard {
                row("日历与天气", "三周 · 月历 · 节假日与天气") { onOpenCalendar() }
                divider()
                row("专注计时", "番茄钟、暂停恢复与统计") { onOpenFocus() }
                divider()
                row("外观设置", "深浅色、课程块、背景与桌面组件隐私") { onOpenAppearance() }
                divider()
                row("桌面组件预览", "下一节 · 今日课程 · 今明课表") { onOpenWidgetPreview() }
            }
            SectionLabel("生活")
            GroupCard {
                row("校园卡", "只读余额与收支统计，不提供支付") { onOpenCard() }
                divider()
                row("电费", "照明/空调分表读数与每日用量统计") { onOpenEnergy() }
            }
            SectionLabel("出行与帮助")
            GroupCard {
                row("WebVPN 使用说明", "外部链接 · 学校信息中心说明") { onOpenGuide() }
            }
        }
    }
}

@Composable
private fun row(title: String, subtitle: String, onClick: () -> Unit) {
    ListRow(title = title, subtitle = subtitle, onClick = onClick)
}

@Composable
private fun divider() {
    com.lightz.app.ui.theme.LineDivider()
}
