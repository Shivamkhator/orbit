package com.orbit.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.core.data.OverlayPreferencesRepository
import com.orbit.app.core.model.TodoItem
import com.orbit.app.core.overlay.IslandFeedbackEvent
import com.orbit.app.core.overlay.IslandFeedbackManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TodoWidgetEntryPoint {
    fun preferencesRepository(): OverlayPreferencesRepository
}

class TodoWidgetProvider : AppWidgetProvider() {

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
            ACTION_TOGGLE_TODO -> {
                val todoId = intent.getStringExtra(EXTRA_TODO_ID) ?: return
                val op = intent.getStringExtra(EXTRA_ITEM_OP) ?: OP_TOGGLE
                val pendingResult = goAsync()
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    TodoWidgetEntryPoint::class.java
                )
                val repo = entryPoint.preferencesRepository()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val gestures = repo.gestureConfig.first()
                        if (op == OP_DELETE) {
                            val target = repo.getTodoItemsSnapshot().firstOrNull { it.id == todoId }
                            if (target != null) {
                                saveUndoItem(context.applicationContext, target)
                                scheduleExpiry(context.applicationContext, UNDO_TIMEOUT_MS)
                            }
                            repo.deleteTodoItem(todoId)
                            IslandFeedbackManager.trigger(
                                context = context.applicationContext,
                                event = IslandFeedbackEvent.EVENT_SWITCH,
                                hapticEnabled = gestures.hapticFeedbackEnabled,
                                soundEnabled = gestures.soundFeedbackEnabled
                            )
                        } else {
                            val before = repo.getTodoItemsSnapshot().firstOrNull { it.id == todoId }
                            repo.toggleTodoItem(todoId)
                            val becameDone = before?.isDone == false
                            IslandFeedbackManager.trigger(
                                context = context.applicationContext,
                                event = if (becameDone) IslandFeedbackEvent.TODO_COMPLETE else IslandFeedbackEvent.EVENT_SWITCH,
                                hapticEnabled = gestures.hapticFeedbackEnabled,
                                soundEnabled = gestures.soundFeedbackEnabled
                            )
                        }
                        notifyDataChanged(context.applicationContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_UNDO_DELETE -> {
                val pendingResult = goAsync()
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    TodoWidgetEntryPoint::class.java
                )
                val repo = entryPoint.preferencesRepository()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val item = popUndoItem(context.applicationContext)
                        if (item != null) {
                            val gestures = repo.gestureConfig.first()
                            repo.restoreTodoItem(item)
                            saveRedoItem(context.applicationContext, item)
                            scheduleExpiry(context.applicationContext, REDO_TIMEOUT_MS)
                            IslandFeedbackManager.trigger(
                                context = context.applicationContext,
                                event = IslandFeedbackEvent.EVENT_SWITCH,
                                hapticEnabled = gestures.hapticFeedbackEnabled,
                                soundEnabled = gestures.soundFeedbackEnabled
                            )
                            notifyDataChanged(context.applicationContext)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_REDO_DELETE -> {
                val pendingResult = goAsync()
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    TodoWidgetEntryPoint::class.java
                )
                val repo = entryPoint.preferencesRepository()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val item = popRedoItem(context.applicationContext)
                        if (item != null) {
                            val gestures = repo.gestureConfig.first()
                            repo.deleteTodoItem(item.id)
                            IslandFeedbackManager.trigger(
                                context = context.applicationContext,
                                event = IslandFeedbackEvent.EVENT_SWITCH,
                                hapticEnabled = gestures.hapticFeedbackEnabled,
                                soundEnabled = gestures.soundFeedbackEnabled
                            )
                            notifyDataChanged(context.applicationContext)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_EXPIRE_UNDO_REDO -> {
                clearExpiredState(context.applicationContext)
                notifyDataChanged(context.applicationContext)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TODO = "com.orbit.app.widget.ACTION_TOGGLE_TODO"
        const val ACTION_UNDO_DELETE = "com.orbit.app.widget.ACTION_UNDO_DELETE"
        const val ACTION_REDO_DELETE = "com.orbit.app.widget.ACTION_REDO_DELETE"
        const val ACTION_EXPIRE_UNDO_REDO = "com.orbit.app.widget.ACTION_EXPIRE_UNDO_REDO"
        const val EXTRA_TODO_ID = "extra_todo_id"
        const val EXTRA_ITEM_OP = "extra_item_op"
        const val OP_TOGGLE = "toggle"
        const val OP_DELETE = "delete"
        private const val UNDO_PREFS = "orbit_widget_undo"
        private const val UNDO_TIMEOUT_MS = 7_000L
        private const val REDO_TIMEOUT_MS = 5_000L
        private val mainHandler = Handler(Looper.getMainLooper())
        private var pendingExpireRunnable: Runnable? = null

        private fun scheduleExpiry(context: Context, delayMs: Long) {
            pendingExpireRunnable?.let { mainHandler.removeCallbacks(it) }
            val appCtx = context.applicationContext
            val runnable = Runnable {
                clearExpiredState(appCtx)
                notifyDataChanged(appCtx)
            }
            pendingExpireRunnable = runnable
            mainHandler.postDelayed(runnable, delayMs + 50L)

            val alarmManager = appCtx.getSystemService(AlarmManager::class.java) ?: return
            val expireIntent = Intent(appCtx, TodoWidgetProvider::class.java).apply {
                action = ACTION_EXPIRE_UNDO_REDO
            }
            val pi = PendingIntent.getBroadcast(
                appCtx,
                9901,
                expireIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                alarmManager.set(AlarmManager.RTC, System.currentTimeMillis() + delayMs, pi)
            }
        }

        private fun clearExpiredState(context: Context) {
            val prefs = context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val editor = prefs.edit()
            var changed = false
            val undoExp = prefs.getLong("undo_expires_at", 0L)
            if (undoExp in 1..now) {
                editor.remove("id").remove("title").remove("done").remove("created").remove("undo_expires_at")
                changed = true
            }
            val redoExp = prefs.getLong("redo_expires_at", 0L)
            if (redoExp in 1..now) {
                editor.remove("redo_id").remove("redo_title").remove("redo_done").remove("redo_created").remove("redo_expires_at")
                changed = true
            }
            if (changed) editor.apply()
        }

        private fun saveUndoItem(context: Context, item: TodoItem) {
            context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("id", item.id)
                .putString("title", item.title)
                .putBoolean("done", item.isDone)
                .putLong("created", item.createdAtEpochMs)
                .putLong("undo_expires_at", System.currentTimeMillis() + UNDO_TIMEOUT_MS)
                .remove("redo_id")
                .remove("redo_title")
                .remove("redo_done")
                .remove("redo_created")
                .remove("redo_expires_at")
                .apply()
        }

        private fun saveRedoItem(context: Context, item: TodoItem) {
            context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("redo_id", item.id)
                .putString("redo_title", item.title)
                .putBoolean("redo_done", item.isDone)
                .putLong("redo_created", item.createdAtEpochMs)
                .putLong("redo_expires_at", System.currentTimeMillis() + REDO_TIMEOUT_MS)
                .apply()
        }

        private fun hasUndoItem(context: Context): Boolean {
            val prefs = context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
            val id = prefs.getString("id", null)
            val expiresAt = prefs.getLong("undo_expires_at", 0L)
            if (id.isNullOrBlank() || System.currentTimeMillis() >= expiresAt) {
                if (!id.isNullOrBlank()) {
                    prefs.edit().remove("id").remove("title").remove("done").remove("created").remove("undo_expires_at").apply()
                }
                return false
            }
            return true
        }

        private fun hasRedoItem(context: Context): Boolean {
            val prefs = context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
            val id = prefs.getString("redo_id", null)
            val expiresAt = prefs.getLong("redo_expires_at", 0L)
            if (id.isNullOrBlank() || System.currentTimeMillis() >= expiresAt) {
                if (!id.isNullOrBlank()) {
                    prefs.edit().remove("redo_id").remove("redo_title").remove("redo_done").remove("redo_created").remove("redo_expires_at").apply()
                }
                return false
            }
            return true
        }

        private fun popUndoItem(context: Context): TodoItem? {
            val prefs = context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
            val expiresAt = prefs.getLong("undo_expires_at", 0L)
            val id = prefs.getString("id", null)?.takeIf { it.isNotBlank() }
            val title = prefs.getString("title", null)?.takeIf { it.isNotBlank() }
            val done = prefs.getBoolean("done", false)
            val created = prefs.getLong("created", 0L)
            prefs.edit().remove("id").remove("title").remove("done").remove("created").remove("undo_expires_at").apply()
            if (id == null || title == null || System.currentTimeMillis() >= expiresAt) return null
            return TodoItem(id = id, title = title, isDone = done, createdAtEpochMs = created)
        }

        private fun popRedoItem(context: Context): TodoItem? {
            val prefs = context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
            val expiresAt = prefs.getLong("redo_expires_at", 0L)
            val id = prefs.getString("redo_id", null)?.takeIf { it.isNotBlank() }
            val title = prefs.getString("redo_title", null)?.takeIf { it.isNotBlank() }
            val done = prefs.getBoolean("redo_done", false)
            val created = prefs.getLong("redo_created", 0L)
            prefs.edit().remove("redo_id").remove("redo_title").remove("redo_done").remove("redo_created").remove("redo_expires_at").apply()
            if (id == null || title == null || System.currentTimeMillis() >= expiresAt) return null
            return TodoItem(id = id, title = title, isDone = done, createdAtEpochMs = created)
        }

        fun notifyDataChanged(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, TodoWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.todo_list_view)
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                TodoWidgetEntryPoint::class.java
            )
            val items = runCatching {
                runBlocking { entryPoint.preferencesRepository().getTodoItemsSnapshot() }
            }.getOrDefault(emptyList())
            val pendingCount = items.count { !it.isDone }

            val views = RemoteViews(context.packageName, R.layout.widget_todo)
            views.setTextViewText(
                R.id.widget_subtitle,
                if (items.isEmpty()) "No task yet" else "$pendingCount of ${items.size} pending"
            )

            val serviceIntent = Intent(context, TodoWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.todo_list_view, serviceIntent)
            views.setEmptyView(R.id.todo_list_view, R.id.todo_empty_view)

            val addIntent = Intent(context, TodoQuickAddActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val addPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 1,
                addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_button, addPendingIntent)

            val hasUndo = hasUndoItem(context)
            val hasRedo = !hasUndo && hasRedoItem(context)
            views.setViewVisibility(R.id.widget_undo_button, if (hasUndo || hasRedo) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_undo_button, if (hasRedo) "Redo" else "Undo")
            views.setTextColor(R.id.widget_undo_button, if (hasRedo) 0xFFFFB020.toInt() else 0xFF2EE59D.toInt())
            val undoRedoIntent = Intent(context, TodoWidgetProvider::class.java).apply {
                action = if (hasRedo) ACTION_REDO_DELETE else ACTION_UNDO_DELETE
            }
            val undoPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 4,
                undoRedoIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_undo_button, undoPendingIntent)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 2,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_subtitle, openAppPendingIntent)

            val toggleTemplateIntent = Intent(context, TodoWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_TODO
            }
            val toggleTemplatePendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 3,
                toggleTemplateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.todo_list_view, toggleTemplatePendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

class TodoWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TodoRemoteViewsFactory(applicationContext)
    }
}

private class TodoRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TodoItem> = emptyList()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            TodoWidgetEntryPoint::class.java
        )
        items = runCatching {
            runBlocking { entryPoint.preferencesRepository().getTodoItemsSnapshot() }
        }.getOrDefault(emptyList())
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_todo_item)
        val rv = RemoteViews(context.packageName, R.layout.widget_todo_item)
        rv.setTextViewText(R.id.widget_todo_check, if (item.isDone) "✓" else "○")
        rv.setTextColor(R.id.widget_todo_check, if (item.isDone) 0xFF2EE59D.toInt() else 0xFF2EE59D.toInt())
        rv.setTextViewText(R.id.widget_todo_text, item.title)
        rv.setTextColor(R.id.widget_todo_text, if (item.isDone) 0xFF7D8599.toInt() else 0xFFFFFFFF.toInt())
        rv.setInt(
            R.id.widget_todo_text,
            "setPaintFlags",
            if (item.isDone) Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG else Paint.ANTI_ALIAS_FLAG
        )

        val toggleFillIn = Intent().apply {
            putExtra(TodoWidgetProvider.EXTRA_TODO_ID, item.id)
            putExtra(TodoWidgetProvider.EXTRA_ITEM_OP, TodoWidgetProvider.OP_TOGGLE)
        }
        rv.setOnClickFillInIntent(R.id.widget_todo_item_root, toggleFillIn)

        val deleteFillIn = Intent().apply {
            putExtra(TodoWidgetProvider.EXTRA_TODO_ID, item.id)
            putExtra(TodoWidgetProvider.EXTRA_ITEM_OP, TodoWidgetProvider.OP_DELETE)
        }
        rv.setOnClickFillInIntent(R.id.widget_todo_delete, deleteFillIn)
        return rv
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
