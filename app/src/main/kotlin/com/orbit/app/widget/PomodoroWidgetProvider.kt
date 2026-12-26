package com.orbit.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import com.orbit.app.R
import com.orbit.app.core.model.ActivityEventSink
import com.orbit.app.core.model.ActivityId
import com.orbit.app.core.model.ActivityPriority
import com.orbit.app.core.model.ActivitySource
import com.orbit.app.core.model.ClockActivityPayload
import com.orbit.app.core.model.LiveActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PomodoroWidgetEntryPoint {
    fun activitySink(): ActivityEventSink
}

class PomodoroWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE -> {
                toggleTimer(context)
                notifyAllWidgets(context)
            }
            ACTION_RESET -> {
                resetOrSwitchPhase(context)
                notifyAllWidgets(context)
            }
            ACTION_MINUTE_TICK -> {
                handleMinuteTick(context)
                notifyAllWidgets(context)
            }
            ACTION_PHASE_COMPLETE -> {
                advanceToNextPhase(context)
                notifyAllWidgets(context)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "orbit_pomodoro_widget"
        private const val KEY_IS_BREAK = "is_break"
        private const val KEY_RUNNING = "running"
        private const val KEY_REMAINING_MS = "remaining_ms"
        private const val KEY_END_ELAPSED = "end_elapsed"
        private const val KEY_ROTATION_STEP = "rotation_step"

        private const val FOCUS_MS = 25 * 60 * 1000L
        private const val BREAK_MS = 5 * 60 * 1000L
        private const val MINUTE_MS = 60 * 1000L

        private const val COLOR_FOCUS_RED = 0xFFFF453A.toInt()
        private const val COLOR_BREAK_GREEN = 0xFF2EE59D.toInt()

        private val POMODORO_ACTIVITY_ID = ActivityId("pomodoro:timer")

        const val ACTION_TOGGLE = "com.orbit.app.widget.POMODORO_TOGGLE"
        const val ACTION_RESET = "com.orbit.app.widget.POMODORO_RESET"
        const val ACTION_MINUTE_TICK = "com.orbit.app.widget.POMODORO_MINUTE_TICK"
        const val ACTION_PHASE_COMPLETE = "com.orbit.app.widget.POMODORO_PHASE_COMPLETE"

        private fun prefs(context: Context) =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        private fun toggleTimer(context: Context) {
            val p = prefs(context)
            val isBreak = p.getBoolean(KEY_IS_BREAK, false)
            val running = p.getBoolean(KEY_RUNNING, false)
            val now = SystemClock.elapsedRealtime()
            if (running) {
                val endElapsed = p.getLong(KEY_END_ELAPSED, now)
                val remaining = (endElapsed - now).coerceAtLeast(1000L)
                p.edit()
                    .putBoolean(KEY_RUNNING, false)
                    .putLong(KEY_REMAINING_MS, remaining)
                    .apply()
                cancelAlarms(context)
                syncOrbitalPath(context, isBreak = isBreak, running = false, endElapsed = now + remaining)
            } else {
                val defaultMs = if (isBreak) BREAK_MS else FOCUS_MS
                val remaining = p.getLong(KEY_REMAINING_MS, defaultMs).coerceAtLeast(1000L)
                val endElapsed = now + remaining
                p.edit()
                    .putBoolean(KEY_RUNNING, true)
                    .putLong(KEY_END_ELAPSED, endElapsed)
                    .putLong(KEY_REMAINING_MS, remaining)
                    .apply()
                schedulePhaseAlarm(context, endElapsed)
                scheduleNextMinuteAlarm(context, now, endElapsed)
                syncOrbitalPath(context, isBreak = isBreak, running = true, endElapsed = endElapsed)
            }
        }

        private fun resetOrSwitchPhase(context: Context) {
            val p = prefs(context)
            val isBreak = p.getBoolean(KEY_IS_BREAK, false)
            val running = p.getBoolean(KEY_RUNNING, false)
            val fullMs = if (isBreak) BREAK_MS else FOCUS_MS
            val remaining = p.getLong(KEY_REMAINING_MS, fullMs)
            cancelAlarms(context)

            val nextIsBreak = if (!running && remaining == fullMs) !isBreak else isBreak
            val nextMs = if (nextIsBreak) BREAK_MS else FOCUS_MS
            p.edit()
                .putBoolean(KEY_IS_BREAK, nextIsBreak)
                .putBoolean(KEY_RUNNING, false)
                .putLong(KEY_REMAINING_MS, nextMs)
                .putInt(KEY_ROTATION_STEP, 0)
                .apply()
            dismissOrbitalPath(context)
        }

        private fun handleMinuteTick(context: Context) {
            val p = prefs(context)
            if (!p.getBoolean(KEY_RUNNING, false)) return
            val now = SystemClock.elapsedRealtime()
            val endElapsed = p.getLong(KEY_END_ELAPSED, now)
            if (endElapsed <= now) {
                advanceToNextPhase(context)
                return
            }
            val nextStep = p.getInt(KEY_ROTATION_STEP, 0) + 1
            p.edit().putInt(KEY_ROTATION_STEP, nextStep).apply()
            scheduleNextMinuteAlarm(context, now, endElapsed)
        }

        private fun advanceToNextPhase(context: Context) {
            val p = prefs(context)
            val nextIsBreak = !p.getBoolean(KEY_IS_BREAK, false)
            val nextMs = if (nextIsBreak) BREAK_MS else FOCUS_MS
            val now = SystemClock.elapsedRealtime()
            val endElapsed = now + nextMs
            p.edit()
                .putBoolean(KEY_IS_BREAK, nextIsBreak)
                .putBoolean(KEY_RUNNING, true)
                .putLong(KEY_REMAINING_MS, nextMs)
                .putLong(KEY_END_ELAPSED, endElapsed)
                .putInt(KEY_ROTATION_STEP, 0)
                .apply()
            schedulePhaseAlarm(context, endElapsed)
            scheduleNextMinuteAlarm(context, now, endElapsed)
            syncOrbitalPath(context, isBreak = nextIsBreak, running = true, endElapsed = endElapsed)
        }

        private fun syncOrbitalPath(
            context: Context,
            isBreak: Boolean,
            running: Boolean,
            endElapsed: Long
        ) {
            runCatching {
                val ep = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    PomodoroWidgetEntryPoint::class.java
                )
                val label = if (isBreak) "Break" else "Focus"
                val activity = LiveActivity(
                    id = POMODORO_ACTIVITY_ID,
                    source = ActivitySource.TIMER,
                    priority = ActivityPriority.HIGH,
                    title = label,
                    clock = ClockActivityPayload(
                        label = label,
                        baseElapsedRealtimeMs = endElapsed,
                        isCountDown = true,
                        isPaused = !running,
                        packageName = context.packageName
                    ),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                CoroutineScope(Dispatchers.Default).launch {
                    ep.activitySink().upsertActivity(activity)
                }
            }
        }

        private fun dismissOrbitalPath(context: Context) {
            runCatching {
                val ep = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    PomodoroWidgetEntryPoint::class.java
                )
                CoroutineScope(Dispatchers.Default).launch {
                    ep.activitySink().removeActivity(POMODORO_ACTIVITY_ID)
                }
            }
        }

        private fun phaseAlarmPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, PomodoroWidgetProvider::class.java).apply {
                action = ACTION_PHASE_COMPLETE
            }
            return PendingIntent.getBroadcast(
                context,
                7701,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun minuteAlarmPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, PomodoroWidgetProvider::class.java).apply {
                action = ACTION_MINUTE_TICK
            }
            return PendingIntent.getBroadcast(
                context,
                7704,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun schedulePhaseAlarm(context: Context, triggerElapsed: Long) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            am.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerElapsed,
                phaseAlarmPendingIntent(context)
            )
        }

        private fun scheduleNextMinuteAlarm(context: Context, now: Long, endElapsed: Long) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            val nextTick = now + MINUTE_MS
            if (nextTick < endElapsed - 1500L) {
                am.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    nextTick,
                    minuteAlarmPendingIntent(context)
                )
            }
        }

        private fun cancelAlarms(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            am.cancel(phaseAlarmPendingIntent(context))
            am.cancel(minuteAlarmPendingIntent(context))
        }

        fun notifyAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PomodoroWidgetProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val p = prefs(context)
            val isBreak = p.getBoolean(KEY_IS_BREAK, false)
            var running = p.getBoolean(KEY_RUNNING, false)
            val defaultMs = if (isBreak) BREAK_MS else FOCUS_MS
            val now = SystemClock.elapsedRealtime()
            val remaining = p.getLong(KEY_REMAINING_MS, defaultMs)
            val endElapsed = p.getLong(KEY_END_ELAPSED, now + remaining)
            val rotationStep = p.getInt(KEY_ROTATION_STEP, 0)

            if (running && endElapsed <= now) {
                running = false
                p.edit().putBoolean(KEY_RUNNING, false).apply()
            }

            val views = RemoteViews(context.packageName, R.layout.widget_pomodoro)
            views.setImageViewResource(
                R.id.pomodoro_phase_icon,
                if (isBreak) R.drawable.ic_widget_break_coffee else R.drawable.ic_widget_focus_cap
            )
            views.setFloat(R.id.pomodoro_hourglass, "setRotation", (rotationStep % 2) * 180f)

            if (running) {
                views.setViewVisibility(R.id.pomodoro_chronometer, View.VISIBLE)
                views.setViewVisibility(R.id.pomodoro_static_time, View.GONE)
                views.setChronometerCountDown(R.id.pomodoro_chronometer, true)
                views.setChronometer(R.id.pomodoro_chronometer, endElapsed, "%s", true)
                views.setImageViewResource(R.id.pomodoro_toggle_btn, R.drawable.ic_widget_pause)
            } else {
                val totalSec = ((remaining + 999L) / 1000L).coerceAtLeast(0L)
                val mins = totalSec / 60L
                val secs = totalSec % 60L
                val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)
                views.setViewVisibility(R.id.pomodoro_chronometer, View.GONE)
                views.setViewVisibility(R.id.pomodoro_static_time, View.VISIBLE)
                views.setTextViewText(R.id.pomodoro_static_time, formatted)
                views.setImageViewResource(R.id.pomodoro_toggle_btn, R.drawable.ic_widget_play)
            }

            val toggleIntent = Intent(context, PomodoroWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            views.setOnClickPendingIntent(
                R.id.pomodoro_toggle_btn,
                PendingIntent.getBroadcast(
                    context,
                    7702,
                    toggleIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            val resetIntent = Intent(context, PomodoroWidgetProvider::class.java).apply {
                action = ACTION_RESET
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            views.setOnClickPendingIntent(
                R.id.pomodoro_reset_btn,
                PendingIntent.getBroadcast(
                    context,
                    7703,
                    resetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            val clockIntent = Intent(AlarmClock.ACTION_SHOW_TIMERS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            views.setOnClickPendingIntent(
                R.id.widget_pomodoro_root,
                PendingIntent.getActivity(
                    context,
                    7705 + appWidgetId,
                    clockIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
