package com.orbit.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.view.View
import android.widget.RemoteViews
import com.orbit.app.R
import java.io.File

class ImageWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            runCatching { imageFileFor(context, appWidgetId).delete() }
        }
    }

    companion object {
        fun imageFileFor(context: Context, appWidgetId: Int): File {
            return File(context.filesDir, "orbit_widget_image_$appWidgetId.png")
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_image)
            val file = imageFileFor(context, appWidgetId)
            val bitmap = if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            } else {
                null
            }

            if (bitmap != null) {
                views.setImageViewBitmap(R.id.widget_image_preview, bitmap)
                views.setViewVisibility(R.id.widget_image_preview, View.VISIBLE)
                views.setViewVisibility(R.id.widget_image_plus, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_image_preview, View.GONE)
                views.setViewVisibility(R.id.widget_image_plus, View.VISIBLE)
            }

            val pickIntent = Intent(context, ImageWidgetPickerActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pickPending = PendingIntent.getActivity(
                context,
                appWidgetId + 5000,
                pickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_image_root, pickPending)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
