package com.orbit.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.orbit.app.R

object StackWidgetHelper {

    fun notifyDataChanged(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, StackWidgetProvider::class.java))
        for (id in ids) {
            updateAppWidget(context, manager, id)
        }
    }

    fun updateAppWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_stack)
        views.setInt(
            R.id.widget_stack_icon,
            "setColorFilter",
            OrbitAppWidgetHost.getStackColor(context, appWidgetId)
        )
        val hostedIds = OrbitAppWidgetHost.getHostedWidgetIds(context, appWidgetId)

        val clickIntent = if (hostedIds.isEmpty()) {
            Intent(context, StackConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        } else {
            Intent(context, StackViewerActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            appWidgetId + 8000,
            clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_stack_root, pendingIntent)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}
