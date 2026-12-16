package com.lightz.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.lightz.app.MainActivity
import com.lightz.app.R
import com.lightz.core.android.LightZFactory
import com.lightz.core.android.storage.DataStoreKeyValueStore
import com.lightz.core.preferences.Appearance
import com.lightz.core.service.AgendaService
import com.lightz.core.widgets.WidgetDayPlan
import com.lightz.core.widgets.WidgetRefresh
import com.lightz.core.widgets.WidgetSchedule
import com.lightz.core.widgets.widgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NextClassWidget : ScheduleProvider()
class TodayWidget : ScheduleProvider()
class TwoDayWidget : ScheduleProvider()

abstract class ScheduleProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        ScheduleWidgets.enqueue(context) { result.finish() }
    }
}

/**
 * 三种桌面组件：内容全部来自 LightZ-core 的 AgendaService / WidgetSchedule。
 * 锁屏宿主与未开启「显示课程详情」时不下发课程名与地点；退出账号后本机缓存清空，组件随之显示未同步。
 */
object ScheduleWidgets {
    const val ACTION_TODAY = "com.lightz.app.widget.TODAY"
    const val ACTION_SCHEDULE = "com.lightz.app.widget.SCHEDULE"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val providers = listOf(NextClassWidget::class.java, TodayWidget::class.java, TwoDayWidget::class.java)

    fun refresh(context: Context) = enqueue(context) {}

    internal fun enqueue(context: Context, finish: () -> Unit) {
        val app = context.applicationContext
        scope.launch {
            try {
                mutex.withLock { update(app) }
            } catch (_: Exception) {
                // 组件更新失败不抛出到宿主；下次刷新或系统周期更新会重试。
            } finally {
                finish()
            }
        }
    }

    private suspend fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val widgets = providers.flatMap { provider ->
            manager.getAppWidgetIds(ComponentName(context, provider)).map { id -> id to provider }
        }
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val tick = PendingIntent.getBroadcast(
            context, 0, Intent(context, NextClassWidget::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        if (widgets.isEmpty()) {
            alarm.cancel(tick)
            return
        }
        val agenda = runCatching {
            LightZFactory.persistent(context.applicationContext, timetableSource = null).agenda
        }.getOrNull()
        val time = runCatching { agenda?.widgetRefresh(System.currentTimeMillis()) }.getOrNull()
        val detailsAllowed = runCatching {
            Appearance(DataStoreKeyValueStore(context.applicationContext)).load().showWidgetDetails
        }.getOrDefault(false)
        if (time != null) alarm.set(AlarmManager.RTC, time.nextMillis, tick)

        widgets.forEach { (id, provider) ->
            val options = manager.getAppWidgetOptions(id)
            val host = options.getInt(
                AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
            )
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            val scale = context.resources.configuration.fontScale.coerceAtLeast(1f)
            val twoDays = provider == TwoDayWidget::class.java
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            views.removeAllViews(R.id.widget_first)
            views.removeAllViews(R.id.widget_second)
            views.setViewVisibility(R.id.widget_second, View.GONE)
            if (host != AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) {
                views.addView(R.id.widget_first, context.column("郑在轻工", "请解锁后查看课表"))
            } else if (time == null || agenda == null) {
                views.addView(R.id.widget_first, context.column("郑在轻工", "点按打开应用查看课表"))
            } else {
                val columns = runCatching {
                    context.columns(
                        agenda,
                        time,
                        (height / scale).toInt(),
                        provider == NextClassWidget::class.java,
                        twoDays,
                        detailsAllowed,
                    )
                }.getOrElse { listOf(context.column("课表暂不可用", "点按打开应用查看")) }
                views.addView(R.id.widget_first, columns.first())
                columns.getOrNull(1)?.let { second ->
                    views.setViewVisibility(R.id.widget_second, View.VISIBLE)
                    views.addView(R.id.widget_second, second)
                }
            }
            val open = Intent(context, MainActivity::class.java).apply {
                action = if (twoDays) ACTION_SCHEDULE else ACTION_TODAY
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.widget_card,
                PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE),
            )
            manager.updateAppWidget(id, views)
        }
    }

    private suspend fun Context.columns(
        agenda: AgendaService,
        time: WidgetRefresh,
        height: Int,
        next: Boolean,
        twoDays: Boolean,
        showDetails: Boolean,
    ): List<RemoteViews> {
        if (next) {
            val plan = agenda.nextClassPlan(time.date, time.minute, WidgetSchedule.nextClassPreviews(height))
            if (plan.isStatus) return listOf(column(plan.statusTitle, plan.statusMessage))
            if (!showDetails) {
                return listOf(column("下一节课", "${plan.timeRange}\n课程详情已隐藏", plan.header))
            }
            val body = "${plan.name}\n${plan.timeRange}\n${plan.place.ifBlank { "地点待定" }}"
            return listOf(column(plan.header, body, plan.preview))
        }
        val plan = agenda.twoDayPlan(time.date, time.minute, WidgetSchedule.columnRows(height))
        if (plan.hasOverlay) return listOf(column(plan.overlayTitle, plan.overlayMessage))
        return buildList {
            add(dayColumn(plan.today, showDetails))
            if (twoDays) add(dayColumn(plan.tomorrow, showDetails))
        }
    }

    private fun Context.dayColumn(day: WidgetDayPlan, showDetails: Boolean): RemoteViews {
        val body = if (!showDetails) {
            if (day.rows.isEmpty()) day.emptyText.ifBlank { "没有余下课程" }
            else day.rows.joinToString("\n") { "课程详情已隐藏\n${it.timeRange}" }
        } else {
            day.rows.joinToString("\n") { row ->
                "${row.course.name} · ${row.place.ifBlank { "地点待定" }}\n${row.timeRange}"
            }.ifBlank { day.emptyText }
        }
        return column(day.header, body, day.footer)
    }

    private fun Context.column(heading: String, body: String, footer: String = "") =
        RemoteViews(packageName, R.layout.widget_column).apply {
            setTextViewText(R.id.widget_heading, heading)
            setTextViewText(R.id.widget_body, body)
            setTextViewText(R.id.widget_footer, footer)
            setViewVisibility(R.id.widget_footer, if (footer.isBlank()) View.GONE else View.VISIBLE)
        }
}
