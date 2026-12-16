package com.lightz.app.platform

import com.lightz.core.access.AccessMode
import com.lightz.core.access.AccessRoute
import com.lightz.core.qingguo.FreeRoomTable
import com.lightz.core.plans.Plan
import com.lightz.core.preferences.UiPrefs
import com.lightz.core.profile.StudentProfile
import com.lightz.core.reports.ExamItem
import com.lightz.core.reports.GradeTerm
import com.lightz.core.schedule.Course
import com.lightz.core.schedule.Period
import com.lightz.core.schedule.Semester
import com.lightz.core.schedule.Session
import com.lightz.core.service.DaySnapshot

data class AppUiState(
    val loggedIn: Boolean = false,
    val account: String = "",
    val authKind: AuthKind? = null,
    val mode: AccessMode = AccessMode.AUTO,
    val syncing: Boolean = false,
    val syncMessage: String = "",
    val lastSyncAt: Long? = null,
    val day: DaySnapshot? = null,
    val todaySessions: List<Session> = emptyList(),
    val week: Int = 1,
    val terms: List<Semester> = emptyList(),
    val currentTerm: Semester? = null,
    val periods: List<Period> = emptyList(),
    val weekSessions: List<Session> = emptyList(),
    val courses: List<Course> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val prefs: UiPrefs = UiPrefs(),
    val error: String? = null,
    val needsReconnect: Boolean = false,
    val grades: List<GradeTerm>? = null,
    val exams: List<ExamItem>? = null,
    val profile: StudentProfile? = null,
    val rooms: List<FreeRoomTable.RoomItem>? = null,
    val reportLoading: String? = null,
    val reportError: String? = null,
    val pageSyncUrl: String? = null,
    val pageSyncRoute: AccessRoute? = null,
    val pageSyncNonce: Int = 0,
)
