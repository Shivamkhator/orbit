package com.orbit.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.RemoteViews
import com.orbit.app.R
import java.util.Calendar
import kotlin.math.roundToInt

enum class DotsPeriod(val id: String, val label: String) {
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly"),
    MONTHLY("monthly", "Monthly"),
    YEARLY("yearly", "Yearly");

    companion object {
        fun fromId(id: String?): DotsPeriod = entries.firstOrNull { it.id == id } ?: DAILY
    }
}

class DotsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            prefs.remove("period_$id")
        }
        prefs.apply()
    }

    companion object {
        private const val PREFS_NAME = "orbit_dots_widget"

        fun getPeriod(context: Context, appWidgetId: Int): DotsPeriod {
            val id = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("period_$appWidgetId", DotsPeriod.DAILY.id)
            return DotsPeriod.fromId(id)
        }

        fun setPeriod(context: Context, appWidgetId: Int, period: DotsPeriod) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("period_$appWidgetId", period.id)
                .apply()
        }

        fun notifyAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DotsWidgetProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
        }

        fun computeFilledDots(period: DotsPeriod, nowMillis: Long = System.currentTimeMillis()): Int {
            val start = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val end = Calendar.getInstance().apply { timeInMillis = nowMillis }
            when (period) {
                DotsPeriod.DAILY -> {
                    start.set(Calendar.HOUR_OF_DAY, 0)
                    start.set(Calendar.MINUTE, 0)
                    start.set(Calendar.SECOND, 0)
                    start.set(Calendar.MILLISECOND, 0)
                    end.timeInMillis = start.timeInMillis
                    end.add(Calendar.DAY_OF_YEAR, 1)
                }
                DotsPeriod.WEEKLY -> {
                    start.set(Calendar.HOUR_OF_DAY, 0)
                    start.set(Calendar.MINUTE, 0)
                    start.set(Calendar.SECOND, 0)
                    start.set(Calendar.MILLISECOND, 0)
                    start.set(Calendar.DAY_OF_WEEK, start.firstDayOfWeek)
                    if (start.timeInMillis > nowMillis) {
                        start.add(Calendar.WEEK_OF_YEAR, -1)
                    }
                    end.timeInMillis = start.timeInMillis
                    end.add(Calendar.WEEK_OF_YEAR, 1)
                }
                DotsPeriod.MONTHLY -> {
                    start.set(Calendar.DAY_OF_MONTH, 1)
                    start.set(Calendar.HOUR_OF_DAY, 0)
                    start.set(Calendar.MINUTE, 0)
                    start.set(Calendar.SECOND, 0)
                    start.set(Calendar.MILLISECOND, 0)
                    end.timeInMillis = start.timeInMillis
                    end.add(Calendar.MONTH, 1)
                }
                DotsPeriod.YEARLY -> {
                    start.set(Calendar.DAY_OF_YEAR, 1)
                    start.set(Calendar.HOUR_OF_DAY, 0)
                    start.set(Calendar.MINUTE, 0)
                    start.set(Calendar.SECOND, 0)
                    start.set(Calendar.MILLISECOND, 0)
                    end.timeInMillis = start.timeInMillis
                    end.add(Calendar.YEAR, 1)
                }
            }
            val total = (end.timeInMillis - start.timeInMillis).coerceAtLeast(1L)
            val elapsed = (nowMillis - start.timeInMillis).coerceIn(0L, total)
            return ((elapsed.toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        }

        private fun renderDotsBitmap(filledCount: Int): Bitmap {
            val size = 360
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                style = Paint.Style.FILL
            }
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF262A34.toInt()
                style = Paint.Style.FILL
            }

            val cols = 10
            val margin = 10f
            val gridSize = size - (margin * 2f)
            val cell = gridSize / cols.toFloat()
            val radius = cell * 0.265f

            for (idx in 0 until 100) {
                val row = idx / cols
                val col = idx % cols
                val cx = margin + (col + 0.5f) * cell
                val cy = margin + (row + 0.5f) * cell
                canvas.drawCircle(cx, cy, radius, if (idx < filledCount) filledPaint else emptyPaint)
            }
            return bmp
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val period = getPeriod(context, appWidgetId)
            val filled = computeFilledDots(period)
            val views = RemoteViews(context.packageName, R.layout.widget_dots)
            views.setImageViewBitmap(R.id.dots_grid_image, renderDotsBitmap(filled))

            val configIntent = Intent(context, DotsConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val configPending = PendingIntent.getActivity(
                context,
                appWidgetId + 12000,
                configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_dots_root, configPending)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
