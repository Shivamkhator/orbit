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
import com.orbit.app.R
import com.orbit.app.core.activity.ActivityCoordinator
import com.orbit.app.core.data.OverlayPreferencesRepository
import com.orbit.app.core.model.IslandPresentationMode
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
interface GoalWidgetEntryPoint {
    fun preferencesRepository(): OverlayPreferencesRepository
    fun activityCoordinator(): ActivityCoordinator
}

class GoalWidgetProvider : AppWidgetProvider() {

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
            ACTION_TOGGLE_ITEM -> {
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID) ?: return
                val op = intent.getStringExtra(EXTRA_ITEM_OP) ?: OP_TOGGLE
                val pendingResult = goAsync()
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    GoalWidgetEntryPoint::class.java
                )
                val repo = entryPoint.preferencesRepository()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val gestures = repo.gestureConfig.first()
                        if (op == OP_DELETE) {
                            val target = repo.getTodoItemsSnapshot().firstOrNull { it.id == itemId }
                            if (target != null) {
                                saveUndoItem(context.applicationContext, target)
                                scheduleExpiry(context.applicationContext, UNDO_TIMEOUT_MS)
                            }
                            repo.deleteTodoItem(itemId)
                            IslandFeedbackManager.trigger(
                                context = context.applicationContext,
                                event = IslandFeedbackEvent.EVENT_SWITCH,
                                hapticEnabled = gestures.hapticFeedbackEnabled,
                                soundEnabled = gestures.soundFeedbackEnabled
                            )
                        } else {
                            val before = repo.getTodoItemsSnapshot().firstOrNull { it.id == itemId }
                            repo.toggleTodoItem(itemId)
                            val becameDone = before != null &&
                                !before.isDone &&
                                (before.completedCount + 1) >= before.targetCount.coerceAtLeast(1)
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
                    GoalWidgetEntryPoint::class.java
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
                    GoalWidgetEntryPoint::class.java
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
            ACTION_EXPAND_CURRENT_EVENT -> {
                val pendingResult = goAsync()
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    GoalWidgetEntryPoint::class.java
                )
                val coordinator = entryPoint.activityCoordinator()
                val repo = entryPoint.preferencesRepository()
                CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                    try {
                        val gestures = repo.gestureConfig.first()
                        val current = coordinator.uiState.value.presentationMode
                        val next = if (current == IslandPresentationMode.EXPANDED) {
                            IslandPresentationMode.COMPACT
                        } else {
                            IslandPresentationMode.EXPANDED
                        }
                        coordinator.setPresentationMode(next)
                        IslandFeedbackManager.trigger(
                            context = context.applicationContext,
                            event = IslandFeedbackEvent.EXPAND,
                            hapticEnabled = gestures.hapticFeedbackEnabled,
                            soundEnabled = gestures.soundFeedbackEnabled
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_ITEM = "com.orbit.app.widget.ACTION_TOGGLE_TODO"
        const val ACTION_UNDO_DELETE = "com.orbit.app.widget.ACTION_UNDO_DELETE"
        const val ACTION_REDO_DELETE = "com.orbit.app.widget.ACTION_REDO_DELETE"
        const val ACTION_EXPIRE_UNDO_REDO = "com.orbit.app.widget.ACTION_EXPIRE_UNDO_REDO"
        const val ACTION_EXPAND_CURRENT_EVENT = "com.orbit.app.widget.ACTION_EXPAND_CURRENT_EVENT"
        const val EXTRA_ITEM_ID = "extra_todo_id"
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
            val expireIntent = Intent(appCtx, GoalWidgetProvider::class.java).apply {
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
                editor.remove("id").remove("title").remove("done").remove("created")
                    .remove("target_count").remove("completed_count").remove("undo_expires_at")
                changed = true
            }
            val redoExp = prefs.getLong("redo_expires_at", 0L)
            if (redoExp in 1..now) {
                editor.remove("redo_id").remove("redo_title").remove("redo_done").remove("redo_created")
                    .remove("redo_target_count").remove("redo_completed_count").remove("redo_expires_at")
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
                .putInt("target_count", item.targetCount)
                .putInt("completed_count", item.completedCount)
                .putLong("undo_expires_at", System.currentTimeMillis() + UNDO_TIMEOUT_MS)
                .remove("redo_id")
                .remove("redo_title")
                .remove("redo_done")
                .remove("redo_created")
                .remove("redo_target_count")
                .remove("redo_completed_count")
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
                .putInt("redo_target_count", item.targetCount)
                .putInt("redo_completed_count", item.completedCount)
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
            val targetCount = prefs.getInt("target_count", 1).coerceAtLeast(1)
            val completedCount = prefs.getInt("completed_count", if (done) targetCount else 0)
            prefs.edit().remove("id").remove("title").remove("done").remove("created")
                .remove("target_count").remove("completed_count").remove("undo_expires_at").apply()
            if (id == null || title == null || System.currentTimeMillis() >= expiresAt) return null
            return TodoItem(
                id = id,
                title = title,
                isDone = done,
                createdAtEpochMs = created,
                targetCount = targetCount,
                completedCount = completedCount
            )
        }

        private fun popRedoItem(context: Context): TodoItem? {
            val prefs = context.getSharedPreferences(UNDO_PREFS, Context.MODE_PRIVATE)
            val expiresAt = prefs.getLong("redo_expires_at", 0L)
            val id = prefs.getString("redo_id", null)?.takeIf { it.isNotBlank() }
            val title = prefs.getString("redo_title", null)?.takeIf { it.isNotBlank() }
            val done = prefs.getBoolean("redo_done", false)
            val created = prefs.getLong("redo_created", 0L)
            val targetCount = prefs.getInt("redo_target_count", 1).coerceAtLeast(1)
            val completedCount = prefs.getInt("redo_completed_count", if (done) targetCount else 0)
            prefs.edit().remove("redo_id").remove("redo_title").remove("redo_done").remove("redo_created")
                .remove("redo_target_count").remove("redo_completed_count").remove("redo_expires_at").apply()
            if (id == null || title == null || System.currentTimeMillis() >= expiresAt) return null
            return TodoItem(
                id = id,
                title = title,
                isDone = done,
                createdAtEpochMs = created,
                targetCount = targetCount,
                completedCount = completedCount
            )
        }

        fun notifyDataChanged(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, GoalWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.goal_items_view)
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                GoalWidgetEntryPoint::class.java
            )
            val items = runCatching {
                runBlocking { entryPoint.preferencesRepository().getTodoItemsSnapshot() }
            }.getOrDefault(emptyList())
            val pendingCount = items.count { !it.isDone }

            val views = RemoteViews(context.packageName, R.layout.widget_goal)
            views.setTextViewText(
                R.id.widget_subtitle,
                when {
                    items.isEmpty() -> "No goal yet"
                    pendingCount == 0 -> "Well Done, Champ !!"
                    pendingCount == items.size -> "Let's Do It!"
                    else -> "$pendingCount of ${items.size} pending"
                }
            )

            val serviceIntent = Intent(context, GoalWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.goal_items_view, serviceIntent)
            views.setEmptyView(R.id.goal_items_view, R.id.goal_empty_view)

            val addIntent = Intent(context, GoalQuickAddActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val addPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 1,
                addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_button, addPendingIntent)

            val expandIntent = Intent(context, GoalWidgetProvider::class.java).apply {
                action = ACTION_EXPAND_CURRENT_EVENT
            }
            val expandPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 5,
                expandIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_expand_button, expandPendingIntent)

            val hasUndo = hasUndoItem(context)
            val hasRedo = !hasUndo && hasRedoItem(context)
            views.setViewVisibility(R.id.widget_undo_button, if (hasUndo || hasRedo) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_undo_button, if (hasRedo) "Redo" else "Undo")
            views.setTextColor(R.id.widget_undo_button, if (hasRedo) 0xFFFFB020.toInt() else 0xFF2EE59D.toInt())
            val undoRedoIntent = Intent(context, GoalWidgetProvider::class.java).apply {
                action = if (hasRedo) ACTION_REDO_DELETE else ACTION_UNDO_DELETE
            }
            val undoPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 4,
                undoRedoIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_undo_button, undoPendingIntent)

            val toggleTemplateIntent = Intent(context, GoalWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_ITEM
            }
            val toggleTemplatePendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 3,
                toggleTemplateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.goal_items_view, toggleTemplatePendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

class GoalWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return GoalRemoteViewsFactory(applicationContext)
    }
}

private class GoalRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TodoItem> = emptyList()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            GoalWidgetEntryPoint::class.java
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
        val item = items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_goal_item)
        val rv = RemoteViews(context.packageName, R.layout.widget_goal_item)
        rv.setTextViewText(R.id.widget_goal_check, if (item.isDone) "✓" else "○")
        rv.setTextColor(R.id.widget_goal_check, if (item.isDone) 0xFF2EE59D.toInt() else 0xFFA0A6B8.toInt())
        rv.setTextViewText(R.id.widget_goal_text, item.title)
        if (item.targetCount > 1) {
            rv.setViewVisibility(R.id.widget_goal_progress, View.VISIBLE)
            rv.setTextViewText(R.id.widget_goal_progress, "[${item.completedCount}/${item.targetCount}]")
            rv.setTextColor(R.id.widget_goal_progress, if (item.isDone) 0xFF2EE59D.toInt() else 0xFFA0A6B8.toInt())
        } else {
            rv.setViewVisibility(R.id.widget_goal_progress, View.GONE)
        }
        rv.setTextColor(R.id.widget_goal_text, if (item.isDone) 0xFF7D8599.toInt() else 0xFFFFFFFF.toInt())
        rv.setInt(
            R.id.widget_goal_text,
            "setPaintFlags",
            if (item.isDone) Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG else Paint.ANTI_ALIAS_FLAG
        )

        val toggleFillIn = Intent().apply {
            putExtra(GoalWidgetProvider.EXTRA_ITEM_ID, item.id)
            putExtra(GoalWidgetProvider.EXTRA_ITEM_OP, GoalWidgetProvider.OP_TOGGLE)
        }
        rv.setOnClickFillInIntent(R.id.widget_goal_item_root, toggleFillIn)

        val deleteFillIn = Intent().apply {
            putExtra(GoalWidgetProvider.EXTRA_ITEM_ID, item.id)
            putExtra(GoalWidgetProvider.EXTRA_ITEM_OP, GoalWidgetProvider.OP_DELETE)
        }
        rv.setOnClickFillInIntent(R.id.widget_goal_delete, deleteFillIn)
        return rv
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
