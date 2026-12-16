package com.lightz.app.platform

import com.lightz.core.schedule.Period
import com.lightz.core.schedule.Session
import com.lightz.core.widgets.WidgetSchedule
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private val Shanghai = TimeZone.of("Asia/Shanghai")

fun formatSyncTime(ms: Long?): String {
    if (ms == null || ms <= 0L) return "尚未同步"
    val t = Instant.fromEpochMilliseconds(ms).toLocalDateTime(Shanghai)
    return "${t.monthNumber} 月 ${t.dayOfMonth} 日 ${two(t.hour)}:${two(t.minute)}"
}

fun formatClock(ms: Long): String {
    val t = Instant.fromEpochMilliseconds(ms).toLocalDateTime(Shanghai)
    return "${two(t.hour)}:${two(t.minute)}"
}

private fun two(value: Int): String = value.toString().padStart(2, '0')

fun sessionRange(session: Session, periods: List<Period>): String {
    val start = session.startTime?.takeIf { it.isNotBlank() }
        ?: periods.firstOrNull { it.indexNo == session.startUnit }?.startText
    val end = session.endTime?.takeIf { it.isNotBlank() }
        ?: periods.firstOrNull { it.indexNo == session.endUnit }?.endText
    return if (start != null && end != null) "$start–$end" else "第${session.startUnit}–${session.endUnit}节"
}

fun sessionTimeLabel(session: Session, periods: List<Period>): String {
    val start = session.startTime?.takeIf { it.isNotBlank() }
        ?: periods.firstOrNull { it.indexNo == session.startUnit }?.startText
    val end = session.endTime?.takeIf { it.isNotBlank() }
        ?: periods.firstOrNull { it.indexNo == session.endUnit }?.endText
    return when {
        start != null && end != null -> "$start–$end"
        else -> "第${session.startUnit}–${session.endUnit}节 时间待定"
    }
}

fun dayPartLabel(session: Session, periods: List<Period>): String {
    val part = periods.firstOrNull { it.indexNo == session.startUnit }?.dayPart
    return when (part) {
        "MORNING" -> "上午"
        "AFTERNOON" -> "下午"
        "EVENING" -> "晚上"
        else -> "其他"
    }
}

fun sessionWeekdayLabel(weekday: Int): String = WidgetSchedule.weekdayName(weekday)

fun sessionWeekdayName(weekday: Int): String = WidgetSchedule.weekdayName(weekday)

fun roomOrPending(session: Session): String =
    session.roomText?.takeIf { it.isNotBlank() } ?: session.campusText?.takeIf { it.isNotBlank() } ?: "地点待定"

fun teacherOrPending(session: Session): String =
    session.teacherName?.takeIf { it.isNotBlank() } ?: "教师待定"
