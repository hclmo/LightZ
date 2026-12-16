package com.lightz.app.ui.life

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.formatSyncTime
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.ChoiceStrip
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SmartisanTextField
import com.lightz.app.ui.theme.SubPage
import com.lightz.core.card.CardSummary
import com.lightz.core.card.CardTotals
import com.lightz.core.card.CardTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 校园卡只读统计与本机手动记账；不提供支付、不经手资金。 */
@Composable
fun CardScreen(graph: AppGraph, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var balance by remember { mutableStateOf<Double?>(null) }
    var summary by remember { mutableStateOf<CardSummary?>(null) }
    var transactions by remember { mutableStateOf<List<CardTransaction>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var merchant by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var income by remember { mutableIntStateOf(0) }
    var balanceText by remember { mutableStateOf("") }

    suspend fun load() {
        try {
            val result = withContext(Dispatchers.IO) {
                val repo = graph.sdk.card
                Triple(repo.balance(), repo.summary(System.currentTimeMillis()), repo.transactions())
            }
            balance = result.first
            summary = result.second
            transactions = result.third
            error = null
        } catch (e: Exception) {
            error = graph.friendlyError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    SubPage(
        title = "校园卡",
        onBack = onBack,
        actions = { BarAction("刷新", enabled = !loading) { scope.launch { loading = true; load() } } },
    ) {
        error?.let { NoticeCard(it) }
        NoticeCard("只读统计，不提供支付。当前没有接入经核实的轻大校园卡数据源，因此默认没有云端余额与流水；可手动记录本机支出用于统计。")
        SectionLabel("余额与收支")
        GroupCard {
            ListRow("余额", balance?.let { "¥ %.2f".format(it) } ?: "尚未记录")
            summary?.let { s ->
                com.lightz.app.ui.theme.LineDivider()
                CardTotalsRow("今天", s.today)
                com.lightz.app.ui.theme.LineDivider()
                CardTotalsRow("本周", s.week)
                com.lightz.app.ui.theme.LineDivider()
                CardTotalsRow("本月", s.month)
                com.lightz.app.ui.theme.LineDivider()
                CardTotalsRow("累计", s.allTime)
                if (s.byMerchant.isNotEmpty()) {
                    com.lightz.app.ui.theme.LineDivider()
                    s.byMerchant.take(5).forEach { item ->
                        ListRow(item.name, "支出 ¥ %.2f · %d 笔".format(item.totals.spend, item.totals.count))
                    }
                }
            }
        }
        SectionLabel("手动记录")
        GroupCard {
            Column(Modifier.padding(14.dp)) {
                SmartisanTextField("余额（元）", balanceText, { balanceText = it }, keyboardType = KeyboardType.Decimal, placeholder = "例如 58.50")
                Spacer(Modifier.height(8.dp))
                PrimaryButton("保存余额", enabled = balanceText.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true) {
                    val value = balanceText.toDoubleOrNull() ?: return@PrimaryButton
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { graph.sdk.card.recordBalance(value) }
                            balanceText = ""
                            loading = true
                            load()
                        } catch (e: Exception) {
                            error = graph.friendlyError(e)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SmartisanTextField("商户/摘要", merchant, { merchant = it }, placeholder = "例如：食堂 / 超市")
                Spacer(Modifier.height(8.dp))
                SmartisanTextField("金额（元）", amountText, { amountText = it }, keyboardType = KeyboardType.Decimal, placeholder = "例如 12.50")
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    BoxWrap { ChoiceStrip(listOf("支出", "收入"), income, { income = it }) }
                }
                Spacer(Modifier.height(6.dp))
                val amount = amountText.toDoubleOrNull()
                PrimaryButton(
                    "记录一笔",
                    enabled = merchant.isNotBlank() && amount != null && amount.isFinite() && amount > 0,
                ) {
                    val value = amount ?: return@PrimaryButton
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                graph.sdk.card.recordTransaction(merchant.trim(), value, System.currentTimeMillis(), income == 1)
                            }
                            merchant = ""
                            amountText = ""
                            loading = true
                            load()
                        } catch (e: Exception) {
                            error = graph.friendlyError(e)
                        }
                    }
                }
            }
        }
        SectionLabel("流水分页统计")
        GroupCard {
            if (transactions.isEmpty()) {
                ListRow("暂无流水记录", "已接入数据源或手动记录后会显示在这里")
            } else {
                transactions.forEachIndexed { index, item ->
                    if (index > 0) com.lightz.app.ui.theme.LineDivider()
                    ListRow(
                        title = item.merchantName.ifBlank { item.summary.ifBlank { item.tradeType } },
                        subtitle = "${item.dateText} · ${if (item.isIncome) "收入" else "支出"}${if (item.isRefund) " · 退款" else ""}",
                    )
                    Text(
                        (if (item.amount >= 0) "+" else "") + "¥ %.2f".format(item.amount),
                        modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
                        color = if (item.amount >= 0) LightZTheme.colors.accent else LightZTheme.colors.body,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (transactions.isNotEmpty()) {
            Text(
                "最近展示 ${transactions.size} 条本机记录；更早区间统计可在刷新后查看。",
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                color = LightZTheme.colors.muted,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun CardTotalsRow(label: String, totals: CardTotals) {
    ListRow(
        title = label,
        subtitle = "支出 ¥ %.2f · 收入 ¥ %.2f · 净额 ¥ %.2f · ${totals.count} 笔".format(
            totals.spend, totals.income, totals.net, totals.count,
        ),
    )
}

@Composable
private fun BoxWrap(content: @Composable () -> Unit) {
    content()
}
