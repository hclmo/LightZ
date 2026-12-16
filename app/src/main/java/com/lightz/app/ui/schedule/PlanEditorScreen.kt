package com.lightz.app.ui.schedule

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightz.app.platform.AppGraph
import com.lightz.app.platform.AppUiState
import com.lightz.app.ui.theme.BarAction
import com.lightz.app.ui.theme.ChoiceStrip
import com.lightz.app.ui.theme.GroupCard
import com.lightz.app.ui.theme.LightZTheme
import com.lightz.app.ui.theme.ListRow
import com.lightz.app.ui.theme.NoticeCard
import com.lightz.app.ui.theme.PrimaryButton
import com.lightz.app.ui.theme.SectionLabel
import com.lightz.app.ui.theme.SmartisanTextField
import com.lightz.app.ui.theme.StepperRow
import com.lightz.app.ui.theme.SubPage
import com.lightz.core.plans.Plan
import com.lightz.core.plans.PlanColor
import com.lightz.core.plans.PlanConflict
import com.lightz.core.plans.PlanSpec
import com.lightz.core.plans.WeekMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 自定义日程编辑：增改删都在核心层校验冲突，保存前显示与教务/其他日程的冲突周次。
 * 编辑已有日程时排除自身，不会与自身冲突。
 */
@Composable
fun PlanEditorScreen(
    graph: AppGraph,
    state: AppUiState,
    existing: Plan?,
    initialWeekday: Int?,
    initialUnit: Int?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val term = state.currentTerm
    if (term == null) {
        NoticeCard("请先连接教务并同步学期信息。")
        return
    }
    val maxUnit = state.periods.maxOfOrNull { it.indexNo } ?: 10
    val lastWeek = term.lastWeek ?: 18
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var room by rememberSaveable { mutableStateOf(existing?.roomText.orEmpty()) }
    var weekday by rememberSaveable { mutableStateOf(existing?.weekday ?: initialWeekday ?: 1) }
    var startUnit by rememberSaveable { mutableStateOf(existing?.startUnit ?: initialUnit ?: 1) }
    var endUnit by rememberSaveable { mutableStateOf(existing?.endUnit ?: initialUnit ?: 2) }
    var startWeek by rememberSaveable { mutableStateOf(existing?.weeks?.minOrNull() ?: 1) }
    var endWeek by rememberSaveable { mutableStateOf(existing?.weeks?.maxOrNull() ?: lastWeek) }
    var modeIndex by rememberSaveable {
        mutableIntStateOf(
            when {
                existing == null -> 0
                existing.weeks.isNotEmpty() && existing.weeks.all { it % 2 == 1 } -> 1
                existing.weeks.isNotEmpty() && existing.weeks.all { it % 2 == 0 } -> 2
                else -> 0
            },
        )
    }
    val colorEntries = PlanColor.entries
    var colorIndex by rememberSaveable {
        mutableIntStateOf(colorEntries.indexOfFirst { it.name == existing?.colorKey }.let { if (it < 0) colorEntries.indexOf(PlanColor.DEFAULT) else it })
    }
    var conflicts by remember { mutableStateOf<List<PlanConflict>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val mode = WeekMode.entries[modeIndex]
    val weeks = remember(startWeek, endWeek, mode) {
        val range = if (startWeek <= endWeek) startWeek..endWeek else endWeek..startWeek
        mode.filter(range.toList())
    }
    val spec = PlanSpec(
        code = existing?.code,
        semesterId = term.id,
        name = name.trim(),
        weekday = weekday,
        startUnit = startUnit,
        endUnit = endUnit.coerceAtLeast(startUnit),
        weeks = weeks,
        roomText = room.trim().takeIf { it.isNotEmpty() },
        colorKey = colorEntries[colorIndex].name,
    )

    fun save(ignoreConflicts: Boolean) {
        if (saving) return
        if (spec.name.isBlank()) {
            message = "请填写日程名称"
            return
        }
        if (spec.weeks.isEmpty()) {
            message = "请至少选择一个上课周次"
            return
        }
        saving = true
        message = null
        scope.launch {
            try {
                if (!ignoreConflicts) {
                    val found = withContext(Dispatchers.IO) { graph.sdk.schedule.planConflicts(spec) }
                    if (found.isNotEmpty()) {
                        conflicts = found
                        saving = false
                        return@launch
                    }
                }
                withContext(Dispatchers.IO) { graph.sdk.schedule.savePlan(spec) }
                graph.reload()
                onSaved()
            } catch (error: Exception) {
                message = graph.friendlyError(error)
            } finally {
                saving = false
            }
        }
    }

    SubPage(
        title = if (existing == null) "新增日程" else "编辑日程",
        onBack = onBack,
        actions = { BarAction(if (saving) "保存中" else "保存", enabled = !saving) { save(false) } },
    ) {
        message?.let { NoticeCard(it) }
        SectionLabel("日程信息")
        GroupCard {
            Column(Modifier.padding(14.dp)) {
                SmartisanTextField("名称", name, { name = it }, placeholder = "例如：自习 / 社团例会", enabled = !saving)
                Spacer(Modifier.height(10.dp))
                SmartisanTextField("地点（可选）", room, { room = it }, placeholder = "例如：图书馆 3 楼", enabled = !saving)
            }
        }
        SectionLabel("星期与节次")
        GroupCard {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                ChoiceStrip(
                    options = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日"),
                    selectedIndex = weekday - 1,
                    onSelect = { weekday = it + 1 },
                )
                StepperRow("开始节次", "第 $startUnit 节", { if (startUnit > 1) { startUnit--; if (endUnit < startUnit) endUnit = startUnit } }, { if (startUnit < maxUnit) startUnit++ }, canMinus = startUnit > 1, canPlus = startUnit < maxUnit)
                StepperRow("结束节次", "第 $endUnit 节", { if (endUnit > startUnit) endUnit-- }, { if (endUnit < maxUnit) endUnit++ }, canMinus = endUnit > startUnit, canPlus = endUnit < maxUnit)
            }
        }
        SectionLabel("上课周次")
        GroupCard {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                ChoiceStrip(listOf("每周", "单周", "双周"), modeIndex, { modeIndex = it })
                StepperRow("起始周", "第 $startWeek 周", { if (startWeek > 1) startWeek-- }, { if (startWeek < lastWeek) startWeek++ }, canMinus = startWeek > 1, canPlus = startWeek < lastWeek)
                StepperRow("结束周", "第 $endWeek 周", { if (endWeek > 1) endWeek-- }, { if (endWeek < lastWeek) endWeek++ }, canMinus = endWeek > 1, canPlus = endWeek < lastWeek)
                Text(
                    "将安排在第 ${weeks.joinToString(",").ifBlank { "—" }} 周" + if (weeks.size > 8) "（共 ${weeks.size} 周）" else "",
                    modifier = Modifier.padding(start = 2.dp, top = 2.dp, bottom = 6.dp),
                    color = LightZTheme.colors.muted,
                    fontSize = 13.sp,
                )
            }
        }
        SectionLabel("颜色")
        GroupCard {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                ChoiceStrip(colorEntries.map { it.label }, colorIndex, { colorIndex = it })
            }
        }
        conflicts?.let { list ->
            if (list.isNotEmpty()) {
                SectionLabel("时间冲突")
                GroupCard {
                    list.forEachIndexed { index, conflict ->
                        if (index > 0) com.lightz.app.ui.theme.LineDivider()
                        ListRow(
                            title = conflict.courseName,
                            subtitle = "第 ${conflict.weeks.joinToString(",")} 周 · 周${"一二三四五六日"[conflict.weekday - 1]} 第 ${conflict.startUnit}–${conflict.endUnit} 节",
                        )
                    }
                }
                Column(Modifier.padding(top = 12.dp, bottom = 8.dp)) {
                    PrimaryButton("仍然保存（保留冲突）", enabled = !saving) { save(true) }
                }
            }
        }
    }
}
