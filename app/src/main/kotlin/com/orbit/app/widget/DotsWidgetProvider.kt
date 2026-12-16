package com.orbit.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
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
        scheduleNextRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_DOTS) {
            notifyAllWidgets(context)
            scheduleNextRefresh(context)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            prefs.remove("period_$id")
        }
        prefs.apply()
        val manager = AppWidgetManager.getInstance(context)
        val remaining = manager.getAppWidgetIds(ComponentName(context, DotsWidgetProvider::class.java))
        if (remaining.isEmpty()) {
            cancelRefresh(context)
        }
    }

    companion object {
        private const val PREFS_NAME = "orbit_dots_widget"
        const val ACTION_REFRESH_DOTS = "com.orbit.app.widget.ACTION_REFRESH_DOTS"
        private const val REFRESH_INTERVAL_MS = 15 * 60 * 1000L

        private fun refreshPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, DotsWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_DOTS
            }
            return PendingIntent.getBroadcast(
                context,
                12099,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scheduleNextRefresh(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            am.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + REFRESH_INTERVAL_MS,
                refreshPendingIntent(context)
            )
        }

        private fun cancelRefresh(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            am.cancel(refreshPendingIntent(context))
        }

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
            val margin = 42f
            val gridSize = size - (margin * 2f)
            val cell = gridSize / cols.toFloat()
            val radius = cell * 0.25f

            for (idx in 0 until 100) {
                val row = idx / cols
                val col = idx % cols
                val cx = margin + (col + 0.5f) * cell
                val cy = margin + (row + 0.5f) * cell
                canvas.drawCircle(cx, cy, radius, if (idx < filledCount) filledPaint else emptyPaint)
            }

            // Draw dot-matrix percentage right above the last dot (column 9, row 0)
            val lastDotRightX = margin + (9 + 0.5f) * cell + radius - 2f
            val firstRowTopY = margin + 0.5f * cell - radius
            drawDotMatrixPercent(
                canvas = canvas,
                percent = filledCount,
                rightX = lastDotRightX,
                bottomY = (firstRowTopY - 8f).coerceAtLeast(28f),
                paint = filledPaint
            )
            return bmp
        }

        private fun drawDotMatrixPercent(
            canvas: Canvas,
            percent: Int,
            rightX: Float,
            bottomY: Float,
            paint: Paint
        ) {
            val text = "${percent.coerceIn(0, 100)}%"
            val glyphs = mapOf(
                '0' to listOf("111", "101", "101", "101", "111"),
                '1' to listOf("010", "110", "010", "010", "111"),
                '2' to listOf("111", "001", "111", "100", "111"),
                '3' to listOf("111", "001", "111", "001", "111"),
                '4' to listOf("101", "101", "111", "001", "001"),
                '5' to listOf("111", "100", "111", "001", "111"),
                '6' to listOf("111", "100", "111", "101", "111"),
                '7' to listOf("111", "001", "001", "010", "010"),
                '8' to listOf("111", "101", "111", "101", "111"),
                '9' to listOf("111", "101", "111", "001", "111"),
                '%' to listOf("101", "001", "010", "100", "101")
            )
            val colsPerChar = 3
            val rows = 5
            val charGapCols = 1
            val step = 5.4f
            val dotRadius = 2.0f
            val totalCols = text.length * colsPerChar + (text.length - 1) * charGapCols
            val totalWidth = totalCols * step
            val totalHeight = rows * step
            val startX = rightX - totalWidth
            val startY = (bottomY - totalHeight).coerceAtLeast(2f)

            var colOffset = 0
            text.forEach { ch ->
                val pattern = glyphs[ch] ?: glyphs['0']!!
                for (r in 0 until rows) {
                    val rowStr = pattern[r]
                    for (c in 0 until colsPerChar) {
                        if (rowStr[c] == '1') {
                            val cx = startX + (colOffset + c + 0.5f) * step
                            val cy = startY + (r + 0.5f) * step
                            canvas.drawCircle(cx, cy, dotRadius, paint)
                        }
                    }
                }
                colOffset += colsPerChar + charGapCols
            }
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

            val calendarIntent = Intent.makeMainSelectorActivity(
                Intent.ACTION_MAIN,
                Intent.CATEGORY_APP_CALENDAR
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val calendarPending = PendingIntent.getActivity(
                context,
                appWidgetId + 12000,
                calendarIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_dots_root, calendarPending)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
