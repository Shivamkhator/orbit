package com.orbit.app.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.core.content.edit

/**
 * Shared AppWidgetHost and persistence for Orbit's 1x1 Stack widget.
 * Allows users to bind up to 5 third-party phone widgets (WhatsApp, Gmail, etc.),
 * choose 2x2 or 4x4 popup size, and swipe between them with auto-rotation
 * options: Off (0s), 1 minute (60s), or 1 hour (3600s).
 */
object OrbitAppWidgetHost {
    private const val HOST_ID = 0x4F524254
    private const val PREFS_NAME = "orbit_stack_host_prefs"
    const val MAX_STACK_WIDGETS = 4

    val STACK_COLOR_OPTIONS = listOf(
        0xFFFFFFFF.toInt(), // White (default)
        0xFF2EE59D.toInt(), // Mint
        0xFF38BDF8.toInt(), // Sky
        0xFFFBBF24.toInt(), // Amber
        0xFFF87171.toInt(), // Coral
        0xFFC084FC.toInt(), // Lavender
        0xFFF472B6.toInt()  // Rose
    )

    @Volatile
    private var hostInstance: AppWidgetHost? = null

    fun host(context: Context): AppWidgetHost {
        return hostInstance ?: synchronized(this) {
            hostInstance ?: AppWidgetHost(context.applicationContext, HOST_ID).also {
                hostInstance = it
            }
        }
    }

    fun getHostedWidgetIds(context: Context, stackWidgetId: Int): List<Int> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("hosted_ids_$stackWidgetId", "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        val manager = AppWidgetManager.getInstance(context)
        return raw.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { id -> manager.getAppWidgetInfo(id) != null }
            .distinct()
            .take(MAX_STACK_WIDGETS)
    }

    fun setHostedWidgetIds(context: Context, stackWidgetId: Int, ids: List<Int>) {
        val clean = ids.distinct().take(MAX_STACK_WIDGETS)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString("hosted_ids_$stackWidgetId", clean.joinToString(","))
        }
    }

    fun addHostedWidgetId(context: Context, stackWidgetId: Int, hostedId: Int) {
        val current = getHostedWidgetIds(context, stackWidgetId).toMutableList()
        if (!current.contains(hostedId) && current.size < MAX_STACK_WIDGETS) {
            current.add(hostedId)
            setHostedWidgetIds(context, stackWidgetId, current)
        }
    }

    fun removeHostedWidgetId(context: Context, stackWidgetId: Int, hostedId: Int) {
        val current = getHostedWidgetIds(context, stackWidgetId).filterNot { it == hostedId }
        setHostedWidgetIds(context, stackWidgetId, current)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            remove("widget_size_$hostedId")
        }
        runCatching { host(context).deleteAppWidgetId(hostedId) }
    }

    fun getHostedWidgetSize(context: Context, hostedId: Int): Pair<Int, Int>? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("widget_size_$hostedId", null)
            ?.split(',')
        if (raw == null || raw.size != 2) return null
        val cols = raw[0].toIntOrNull()?.coerceIn(1, 5) ?: return null
        val rows = raw[1].toIntOrNull()?.coerceIn(1, 5) ?: return null
        return cols to rows
    }

    fun setHostedWidgetSize(context: Context, hostedId: Int, cols: Int, rows: Int) {
        val c = cols.coerceIn(1, 5)
        val r = rows.coerceIn(1, 5)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString("widget_size_$hostedId", "$c,$r")
        }
    }

    /**
     * Popup viewer size: false = 2x2, true = 4x4.
     */
    fun isLargeSize(context: Context, stackWidgetId: Int): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("large_size_$stackWidgetId", false)
    }

    fun setLargeSize(context: Context, stackWidgetId: Int, isLarge: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean("large_size_$stackWidgetId", isLarge)
        }
    }

    /**
     * Auto-rotator interval in seconds: 0 (Off), 60 (1 minute), or 3600 (1 hour).
     */
    fun getAutoRotateSeconds(context: Context, stackWidgetId: Int): Int {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt("rotate_sec_$stackWidgetId", 0)
        return when (saved) {
            60, 3600 -> saved
            else -> 0
        }
    }

    fun setAutoRotateSeconds(context: Context, stackWidgetId: Int, seconds: Int) {
        val normalized = when (seconds) {
            60, 3600 -> seconds
            else -> 0
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putInt("rotate_sec_$stackWidgetId", normalized)
        }
    }

    fun getStackColor(context: Context, stackWidgetId: Int): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt("stack_color_$stackWidgetId", STACK_COLOR_OPTIONS.first())
    }

    fun setStackColor(context: Context, stackWidgetId: Int, colorInt: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putInt("stack_color_$stackWidgetId", colorInt)
        }
    }

    fun clearStack(context: Context, stackWidgetId: Int) {
        val hosted = getHostedWidgetIds(context, stackWidgetId)
        val appWidgetHost = host(context)
        hosted.forEach { runCatching { appWidgetHost.deleteAppWidgetId(it) } }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            hosted.forEach { remove("widget_size_$it") }
            remove("hosted_ids_$stackWidgetId")
            remove("rotate_sec_$stackWidgetId")
            remove("large_size_$stackWidgetId")
            remove("stack_color_$stackWidgetId")
        }
    }
}
