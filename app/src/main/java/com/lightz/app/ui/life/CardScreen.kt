package com.lightz.app.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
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
import com.lightz.core.card.CardReport
import com.lightz.core.card.CardStats
import com.lightz.core.card.CardSummary
import com.lightz.core.card.CardTotals
import com.lightz.core.card.CardTransaction
import com.lightz.core.card.MerchantTotal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 校园卡只读统计、区间报表、本地筛选与本机手动记账；不提供支付、不经手资金。 */
@Composable
fun CardScreen(graph: AppGraph, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var balance by remember { mutableStateOf<Double?>(null) }
    var summary by remember { mutableStateOf<CardSummary?>(null) }
    var report by remember { mutableStateOf<CardReport?>(null) }
    var rangeDays by rememberSaveable { mutableIntStateOf(30) }
    var keyword by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var merchant by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var income by rememberSaveable { mutableIntStateOf(0) }
    var balanceText by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true
        try {
            val now = System.currentTimeMillis()
            val from = now - rangeDays * 86_400_000L
            val result = withContext(Dispatchers.IO) {
                val repo = graph.sdk.card
                Loaded(repo.balance(), repo.summary(now), repo.report(from, now + 1L))
            }
            balance = result.balance
            summary = result.summary
            report = result.report
            error = null
        } catch (e: Exception) {
            error = graph.friendlyError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(rangeDays) { load() }

    val filtered = remember(report, keyword, typeFilter) {
        report?.transactions.orEmpty().filter { item ->
            val textMatch = keyword.isBlank() ||
                item.merchantName.contains(keyword, ignoreCase = true) ||
                item.summary.contains(keyword, ignoreCase = true)
            val typeMatch = when (typeFilter) {
                1 -> item.isSpend
                2 -> item.isIncome
                3 -> item.isRefund
                else -> true
            }
            textMatch && typeMatch
        }
    }
    val filteredTotals = remember(filtered) { CardStats.totals(filtered) }

    SubPage(
        title = "校园卡",
        onBack = onBack,
        actions = { BarAction(if (loading) "读取中" else "刷新", enabled = !loading) { scope.launch { load() } } },
    ) {
        error?.let { NoticeCard(it) }
        NoticeCard("只读统计，不提供支付。当前没有接入经核实的轻大校园卡在线数据源；接入后由 Core 分页拉取余额与流水，并在这里做区间统计、商户与充值来源分析；未接入时仍可手动记录本机流水用于统计。")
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
                CardTotalsRow("本年", s.year)
                com.lightz.app.ui.theme.LineDivider()
                CardTotalsRow("累计", s.allTime)
            }
        }

        SectionLabel("区间统计")
        GroupCard {
            Column(Modifier.padding(12.dp)) {
                ChoiceStrip(
                    options = listOf("近 7 天", "近 30 天", "近 90 天"),
                    selectedIndex = when (rangeDays) { 7 -> 0; 90 -> 2; else -> 1 },
                    onSelect = { rangeDays = listOf(7, 30, 90)[it] },
                )
                val current = report
                if (current == null) {
                    Text("当前区间暂无流水。", color = LightZTheme.colors.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                } else {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        StatCell("支出", "¥ %.2f".format(current.totals.spend), Modifier.weight(1f))
                        StatCell("收入", "¥ %.2f".format(current.totals.income), Modifier.weight(1f))
                        StatCell("净额", "¥ %.2f".format(current.totals.net), Modifier.weight(1f))
                        StatCell("笔数", current.totals.count.toString(), Modifier.weight(1f))
                    }
                }
            }
        }

        report?.let { current ->
            if (current.merchants.isNotEmpty()) {
                SectionLabel("钱花在哪了")
                GroupCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        val maxSpend = current.merchants.maxOfOrNull { it.totals.spend }?.coerceAtLeast(0.01) ?: 0.01
                        current.merchants.forEach { item -> MerchantBar(item, maxSpend, spend = true) }
                    }
                }
            }
            if (current.incomeSources.isNotEmpty()) {
                SectionLabel("充值/收入来源")
                GroupCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        val maxIncome = current.incomeSources.maxOfOrNull { it.totals.income }?.coerceAtLeast(0.01) ?: 0.01
                        current.incomeSources.forEach { item -> MerchantBar(item, maxIncome, spend = false) }
                    }
                }
            }
        }

        SectionLabel("流水筛选")
        GroupCard {
            Column(Modifier.padding(12.dp)) {
                SmartisanTextField(
                    label = "关键词",
                    value = keyword,
                    onValueChange = { keyword = it.take(20) },
                    placeholder = "商户或摘要",
                )
                Spacer(Modifier.height(8.dp))
                ChoiceStrip(listOf("全部", "支出", "收入", "退款"), typeFilter, { typeFilter = it })
                Text(
                    "当前条件：${filtered.size} 笔 · 支出 ¥ %.2f · 收入 ¥ %.2f".format(filteredTotals.spend, filteredTotals.income),
                    color = LightZTheme.colors.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                )
            }
        }
        GroupCard {
            val rangeTransactions = report?.transactions.orEmpty()
            if (rangeTransactions.isEmpty()) {
                ListRow("所选区间暂无流水", "接入数据源或手动记录后会显示在这里")
            } else if (filtered.isEmpty()) {
                ListRow("当前筛选下没有记录", "共 ${rangeTransactions.size} 笔在当前区间")
            } else {
                filtered.forEachIndexed { index, item ->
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

        SectionLabel("手动记录（本机）")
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
                ChoiceStrip(listOf("支出", "收入"), income, { income = it })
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
                            load()
                        } catch (e: Exception) {
                            error = graph.friendlyError(e)
                        }
                    }
                }
            }
        }
    }
}

private data class Loaded(
    val balance: Double?,
    val summary: CardSummary?,
    val report: CardReport?,
)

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
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = LightZTheme.colors.muted, fontSize = 12.sp)
        Text(value, color = LightZTheme.colors.body, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MerchantBar(item: MerchantTotal, maxValue: Double, spend: Boolean) {
    val amount = if (spend) item.totals.spend else item.totals.income
    val fraction = (amount / maxValue).toFloat().coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.name.ifBlank { "未知" }, color = LightZTheme.colors.body, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(
                (if (spend) "¥ %.2f · %d 笔" else "+¥ %.2f · %d 笔").format(amount, item.totals.count),
                color = LightZTheme.colors.muted,
                fontSize = 12.sp,
            )
        }
        Box(
            Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(LightZTheme.colors.line),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(LightZTheme.colors.accent),
            )
        }
    }
}
