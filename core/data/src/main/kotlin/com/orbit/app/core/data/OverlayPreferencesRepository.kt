package com.orbit.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.orbit.app.core.model.ActivitySource
import com.orbit.app.core.model.CameraCutoutConfig
import com.orbit.app.core.model.ChargingDisplayMode
import com.orbit.app.core.model.DEFAULT_ACTIVITY_PRIORITY_ORDER
import com.orbit.app.core.model.DualIslandSide
import com.orbit.app.core.model.EventTogglesConfig
import com.orbit.app.core.model.GestureConfig
import com.orbit.app.core.model.IslandAppearanceConfig
import com.orbit.app.core.model.IslandGestureAction
import com.orbit.app.core.model.IslandPositionOffset
import com.orbit.app.core.model.TodoItem
import com.orbit.app.core.model.normalizePriorityOrder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.OrbitDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "Orbit_preferences"
)

/**
 * Local-only DataStore repository for Orbit Live Activities state, offsets, camera zone,
 * gesture shortcuts, event toggles, and app shortcuts.
 */
@Singleton
class OverlayPreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private object Keys {
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OFFSET_X_DP = floatPreferencesKey("offset_x_dp")
        val OFFSET_Y_DP = floatPreferencesKey("offset_y_dp")
        val LANDSCAPE_OFFSET_X_DP = floatPreferencesKey("landscape_offset_x_dp")
        val LANDSCAPE_OFFSET_Y_DP = floatPreferencesKey("landscape_offset_y_dp")
        val EXPANDED_OFFSET_X_DP = floatPreferencesKey("expanded_offset_x_dp")
        val EXPANDED_OFFSET_Y_DP = floatPreferencesKey("expanded_offset_y_dp")
        val WIDTH_PERCENT = intPreferencesKey("width_percent")
        val COMPACT_HEIGHT_DP = intPreferencesKey("compact_height_dp")
        val EXPANDED_WIDTH_DP = intPreferencesKey("expanded_width_dp")
        val EXPANDED_HEIGHT_DP = intPreferencesKey("expanded_height_dp")
        val AUTO_COLLAPSE_SECONDS = intPreferencesKey("auto_collapse_seconds")
        val MEMORY_DURATION_SECONDS = intPreferencesKey("memory_duration_seconds")
        val LOCK_CAMERA_ORIENTATION = booleanPreferencesKey("lock_camera_orientation")
        val CHARGING_DISPLAY_MODE = stringPreferencesKey("charging_display_mode")
        val DUAL_SPLIT_ENABLED = booleanPreferencesKey("dual_split_enabled")
        val DUAL_ISLAND_SIDE = stringPreferencesKey("dual_island_side")
        val HIDE_IN_FULLSCREEN = booleanPreferencesKey("hide_in_fullscreen")
        val HIDE_ON_LOCK_SCREEN = booleanPreferencesKey("hide_on_lock_screen")
        val APPEARANCE_LOCKED = booleanPreferencesKey("appearance_locked")
        val DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
        val AUTO_HIDE_ON_LOW_BATTERY = booleanPreferencesKey("auto_hide_on_low_battery")
        val PRIORITY_ORDER = stringPreferencesKey("priority_order")
        val PET_SHORTCUT_PACKAGES = stringPreferencesKey("pet_shortcut_packages")
        val CAMERA_ENABLED = booleanPreferencesKey("camera_enabled")
        val CAMERA_DIAMETER_DP = intPreferencesKey("camera_diameter_dp")
        val CAMERA_OFFSET_X_DP = floatPreferencesKey("camera_offset_x_dp")
        val CAMERA_OFFSET_Y_DP = floatPreferencesKey("camera_offset_y_dp")

        val GESTURE_SINGLE = stringPreferencesKey("gesture_single")
        val GESTURE_SINGLE_APP = stringPreferencesKey("gesture_single_app")
        val GESTURE_DOUBLE = stringPreferencesKey("gesture_double")
        val GESTURE_DOUBLE_APP = stringPreferencesKey("gesture_double_app")
        val GESTURE_LONG = stringPreferencesKey("gesture_long")
        val GESTURE_LONG_APP = stringPreferencesKey("gesture_long_app")
        val GESTURE_HAPTIC = booleanPreferencesKey("gesture_haptic")
        val GESTURE_SOUND = booleanPreferencesKey("gesture_sound")

        val EVT_MEDIA = booleanPreferencesKey("evt_media")
        val EVT_CALLS = booleanPreferencesKey("evt_calls")
        val EVT_NOTIFICATIONS = booleanPreferencesKey("evt_notifications")
        val EVT_NAV = booleanPreferencesKey("evt_nav")
        val EVT_PROGRESS = booleanPreferencesKey("evt_progress")
        val EVT_TIMER = booleanPreferencesKey("evt_timer")
        val EVT_SCREEN_RECORD = booleanPreferencesKey("evt_screen_record")
        val EVT_VOICE_RECORD = booleanPreferencesKey("evt_voice_record")
        val EVT_CHARGING = booleanPreferencesKey("evt_charging")
        val EVT_LOW_BATTERY = booleanPreferencesKey("evt_low_battery")
        val EVT_FLASHLIGHT = booleanPreferencesKey("evt_flashlight")
        val EVT_WIFI = booleanPreferencesKey("evt_wifi")
        val EVT_MOBILE_DATA = booleanPreferencesKey("evt_mobile_data")
        val EVT_HEADPHONES = booleanPreferencesKey("evt_headphones")
        val EVT_RINGER = booleanPreferencesKey("evt_ringer")
        val EVT_BLUETOOTH = booleanPreferencesKey("evt_bluetooth")
        val EVT_AIRPLANE = booleanPreferencesKey("evt_airplane")
        val EVT_HOTSPOT = booleanPreferencesKey("evt_hotspot")
        val EVT_VPN = booleanPreferencesKey("evt_vpn")
        val EVT_DND = booleanPreferencesKey("evt_dnd")
        val EVT_BRIGHTNESS = booleanPreferencesKey("evt_brightness")
        val EVT_DARK_MODE = booleanPreferencesKey("evt_dark_mode")
        val EVT_AUTO_ROTATE = booleanPreferencesKey("evt_auto_rotate")
        val EVT_USB = booleanPreferencesKey("evt_usb")
        val EVT_AUTO_VIBRATE_ON_DND = booleanPreferencesKey("evt_auto_vibrate_on_dnd")
        val EVT_HIDE_ACTIVE_APP_ACTIVITY = booleanPreferencesKey("evt_hide_active_app_activity")
        val EVT_TODO = booleanPreferencesKey("evt_todo")
        val TODO_ITEMS_JSON = stringPreferencesKey("todo_items_json")
        val TODO_SHOW_IN_ISLAND = booleanPreferencesKey("todo_show_in_island")
        val NOTIF_ALLOWLIST_MODE = booleanPreferencesKey("notif_allowlist_mode")
        val FILTERED_NOTIF_PACKAGES = stringSetPreferencesKey("filtered_notif_packages")
        val HIDDEN_OVERLAY_PACKAGES = stringSetPreferencesKey("hidden_overlay_packages")
    }

    val isOverlayEnabled: Flow<Boolean> = context.OrbitDataStore.data.map { prefs ->
        prefs[Keys.OVERLAY_ENABLED] ?: false
    }

    val positionOffset: Flow<IslandPositionOffset> = context.OrbitDataStore.data.map { prefs ->
        IslandPositionOffset(
            xDp = prefs[Keys.OFFSET_X_DP] ?: 0f,
            yDp = prefs[Keys.OFFSET_Y_DP] ?: 4f
        )
    }

    val landscapeOffset: Flow<IslandPositionOffset> = context.OrbitDataStore.data.map { prefs ->
        IslandPositionOffset(
            xDp = prefs[Keys.LANDSCAPE_OFFSET_X_DP] ?: 0f,
            yDp = prefs[Keys.LANDSCAPE_OFFSET_Y_DP] ?: 4f
        )
    }

    val expandedOffset: Flow<IslandPositionOffset> = context.OrbitDataStore.data.map { prefs ->
        IslandPositionOffset(
            xDp = prefs[Keys.EXPANDED_OFFSET_X_DP] ?: 0f,
            yDp = prefs[Keys.EXPANDED_OFFSET_Y_DP] ?: 6f
        )
    }

    val appearanceConfig: Flow<IslandAppearanceConfig> = context.OrbitDataStore.data.map { prefs ->
        IslandAppearanceConfig(
            widthPercent = prefs[Keys.WIDTH_PERCENT]
                ?: IslandAppearanceConfig.DEFAULT_WIDTH_PERCENT,
            compactHeightDp = prefs[Keys.COMPACT_HEIGHT_DP]
                ?: IslandAppearanceConfig.DEFAULT_COMPACT_HEIGHT_DP,
            expandedWidthDp = prefs[Keys.EXPANDED_WIDTH_DP]
                ?: IslandAppearanceConfig.DEFAULT_EXPANDED_WIDTH_DP,
            expandedHeightDp = prefs[Keys.EXPANDED_HEIGHT_DP]
                ?: IslandAppearanceConfig.DEFAULT_EXPANDED_HEIGHT_DP,
            autoCollapseSeconds = prefs[Keys.AUTO_COLLAPSE_SECONDS]
                ?: IslandAppearanceConfig.DEFAULT_AUTO_COLLAPSE_SECONDS,
            memoryDurationSeconds = prefs[Keys.MEMORY_DURATION_SECONDS]
                ?: IslandAppearanceConfig.DEFAULT_MEMORY_DURATION_SECONDS,
            lockToCameraOrientation = prefs[Keys.LOCK_CAMERA_ORIENTATION] ?: true,
            chargingDisplayMode = parseEnum(
                prefs[Keys.CHARGING_DISPLAY_MODE],
                ChargingDisplayMode.ALWAYS_WHILE_CHARGING
            ),
            dualSplitEnabled = true,
            dualIslandSide = parseEnum(prefs[Keys.DUAL_ISLAND_SIDE], DualIslandSide.LEFT),
            hideInFullscreen = prefs[Keys.HIDE_IN_FULLSCREEN] ?: false,
            hideOnLockScreen = prefs[Keys.HIDE_ON_LOCK_SCREEN] ?: false,
            isAppearanceLocked = prefs[Keys.APPEARANCE_LOCKED] ?: false,
            darkThemeEnabled = prefs[Keys.DARK_THEME_ENABLED] ?: true,
            autoHideOnLowBattery = prefs[Keys.AUTO_HIDE_ON_LOW_BATTERY] ?: false
        ).clamped()
    }

    val cameraCutout: Flow<CameraCutoutConfig> = context.OrbitDataStore.data.map { prefs ->
        CameraCutoutConfig(
            enabled = prefs[Keys.CAMERA_ENABLED] ?: true,
            diameterDp = prefs[Keys.CAMERA_DIAMETER_DP] ?: CameraCutoutConfig.DEFAULT_DIAMETER_DP,
            offsetXDp = prefs[Keys.CAMERA_OFFSET_X_DP] ?: 0f,
            offsetYDp = prefs[Keys.CAMERA_OFFSET_Y_DP] ?: CameraCutoutConfig.DEFAULT_OFFSET_Y_DP
        ).clamped()
    }

    val gestureConfig: Flow<GestureConfig> = context.OrbitDataStore.data.map { prefs ->
        GestureConfig(
            singleTap = parseGestureAction(
                prefs[Keys.GESTURE_SINGLE],
                IslandGestureAction.EXPAND_OR_COLLAPSE
            ),
            singleTapAppPackage = prefs[Keys.GESTURE_SINGLE_APP]?.takeIf { it.isNotBlank() },
            doubleTap = parseGestureAction(
                prefs[Keys.GESTURE_DOUBLE],
                IslandGestureAction.MEDIA_PLAY_PAUSE
            ),
            doubleTapAppPackage = prefs[Keys.GESTURE_DOUBLE_APP]?.takeIf { it.isNotBlank() },
            longPress = parseGestureAction(
                prefs[Keys.GESTURE_LONG],
                IslandGestureAction.OPEN_ACTIVE_APP
            ),
            longPressAppPackage = prefs[Keys.GESTURE_LONG_APP]?.takeIf { it.isNotBlank() },
            hapticFeedbackEnabled = prefs[Keys.GESTURE_HAPTIC] ?: true,
            soundFeedbackEnabled = prefs[Keys.GESTURE_SOUND] ?: true
        )
    }

    val eventToggles: Flow<EventTogglesConfig> = context.OrbitDataStore.data.map { prefs ->
        EventTogglesConfig(
            mediaEnabled = prefs[Keys.EVT_MEDIA] ?: true,
            callsEnabled = prefs[Keys.EVT_CALLS] ?: true,
            notificationsEnabled = prefs[Keys.EVT_NOTIFICATIONS] ?: true,
            navigationEnabled = prefs[Keys.EVT_NAV] ?: true,
            progressEnabled = prefs[Keys.EVT_PROGRESS] ?: true,
            timerEnabled = prefs[Keys.EVT_TIMER] ?: true,
            screenRecordingEnabled = prefs[Keys.EVT_SCREEN_RECORD] ?: true,
            voiceRecordingEnabled = prefs[Keys.EVT_VOICE_RECORD] ?: true,
            chargingEnabled = prefs[Keys.EVT_CHARGING] ?: true,
            lowBatteryEnabled = prefs[Keys.EVT_LOW_BATTERY] ?: true,
            flashlightEnabled = prefs[Keys.EVT_FLASHLIGHT] ?: true,
            wifiAlertsEnabled = prefs[Keys.EVT_WIFI] ?: true,
            mobileDataAlertsEnabled = prefs[Keys.EVT_MOBILE_DATA] ?: true,
            headphoneAlertsEnabled = prefs[Keys.EVT_HEADPHONES] ?: true,
            ringerModeAlertsEnabled = prefs[Keys.EVT_RINGER] ?: true,
            bluetoothAlertsEnabled = prefs[Keys.EVT_BLUETOOTH] ?: true,
            airplaneAlertsEnabled = prefs[Keys.EVT_AIRPLANE] ?: true,
            hotspotAlertsEnabled = prefs[Keys.EVT_HOTSPOT] ?: true,
            vpnAlertsEnabled = prefs[Keys.EVT_VPN] ?: true,
            dndAlertsEnabled = prefs[Keys.EVT_DND] ?: true,
            adaptiveBrightnessAlertsEnabled = prefs[Keys.EVT_BRIGHTNESS] ?: true,
            darkModeAlertsEnabled = prefs[Keys.EVT_DARK_MODE] ?: true,
            autoRotateAlertsEnabled = prefs[Keys.EVT_AUTO_ROTATE] ?: true,
            usbAlertsEnabled = prefs[Keys.EVT_USB] ?: true,
            autoVibrateOnDnd = prefs[Keys.EVT_AUTO_VIBRATE_ON_DND] ?: false,
            hideActiveAppActivity = prefs[Keys.EVT_HIDE_ACTIVE_APP_ACTIVITY] ?: false,
            todoEnabled = prefs[Keys.EVT_TODO] ?: true,
            notificationAllowlistMode = prefs[Keys.NOTIF_ALLOWLIST_MODE] ?: false,
            filteredNotificationPackages = prefs[Keys.FILTERED_NOTIF_PACKAGES].orEmpty(),
            hiddenOverlayPackages = prefs[Keys.HIDDEN_OVERLAY_PACKAGES].orEmpty()
        )
    }

    val priorityOrder: Flow<List<ActivitySource>> = context.OrbitDataStore.data.map { prefs ->
        val raw = prefs[Keys.PRIORITY_ORDER].orEmpty()
        if (raw.isBlank()) {
            DEFAULT_ACTIVITY_PRIORITY_ORDER
        } else {
            val parsed = raw.split('|')
                .mapNotNull { token -> ActivitySource.entries.firstOrNull { it.name == token.trim() } }
            normalizePriorityOrder(parsed)
        }
    }

    val petShortcuts: Flow<List<String>> = context.OrbitDataStore.data.map { prefs ->
        val raw = prefs[Keys.PET_SHORTCUT_PACKAGES].orEmpty()
        if (raw.isBlank()) {
            emptyList()
        } else {
            raw.split('|')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(IslandAppearanceConfig.MAX_PET_SHORTCUTS)
        }
    }

    val showTodoInIsland: Flow<Boolean> = context.OrbitDataStore.data.map { prefs ->
        prefs[Keys.TODO_SHOW_IN_ISLAND] ?: true
    }

    val todoItems: Flow<List<TodoItem>> = context.OrbitDataStore.data.map { prefs ->
        decodeTodoItems(prefs[Keys.TODO_ITEMS_JSON].orEmpty())
    }

    suspend fun getTodoItemsSnapshot(): List<TodoItem> {
        return todoItems.first()
    }

    suspend fun setShowTodoInIsland(show: Boolean) {
        context.OrbitDataStore.edit { it[Keys.TODO_SHOW_IN_ISLAND] = show }
    }

    suspend fun addTodoItem(title: String, targetCount: Int = 1) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val clampedTarget = targetCount.coerceIn(1, 10)
        context.OrbitDataStore.edit { prefs ->
            val current = decodeTodoItems(prefs[Keys.TODO_ITEMS_JSON].orEmpty())
            val newItem = TodoItem(
                id = UUID.randomUUID().toString(),
                title = clean,
                isDone = false,
                createdAtEpochMs = System.currentTimeMillis(),
                targetCount = clampedTarget,
                completedCount = 0
            )
            prefs[Keys.TODO_ITEMS_JSON] = encodeTodoItems(listOf(newItem) + current)
        }
    }

    suspend fun toggleTodoItem(id: String) {
        context.OrbitDataStore.edit { prefs ->
            val updated = decodeTodoItems(prefs[Keys.TODO_ITEMS_JSON].orEmpty()).map { item ->
                if (item.id == id) {
                    val target = item.targetCount.coerceAtLeast(1)
                    if (item.isDone) {
                        item.copy(isDone = false, completedCount = 0)
                    } else {
                        val nextCompleted = (item.completedCount + 1).coerceAtMost(target)
                        item.copy(
                            completedCount = nextCompleted,
                            isDone = nextCompleted >= target
                        )
                    }
                } else {
                    item
                }
            }
            prefs[Keys.TODO_ITEMS_JSON] = encodeTodoItems(updated)
        }
    }

    suspend fun deleteTodoItem(id: String) {
        context.OrbitDataStore.edit { prefs ->
            val updated = decodeTodoItems(prefs[Keys.TODO_ITEMS_JSON].orEmpty()).filterNot { it.id == id }
            prefs[Keys.TODO_ITEMS_JSON] = encodeTodoItems(updated)
        }
    }

    suspend fun restoreTodoItem(item: TodoItem) {
        context.OrbitDataStore.edit { prefs ->
            val current = decodeTodoItems(prefs[Keys.TODO_ITEMS_JSON].orEmpty())
            if (current.none { it.id == item.id }) {
                prefs[Keys.TODO_ITEMS_JSON] = encodeTodoItems(listOf(item) + current)
            }
        }
    }

    suspend fun clearCompletedTodos() {
        context.OrbitDataStore.edit { prefs ->
            val updated = decodeTodoItems(prefs[Keys.TODO_ITEMS_JSON].orEmpty()).filterNot { it.isDone }
            prefs[Keys.TODO_ITEMS_JSON] = encodeTodoItems(updated)
        }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.OrbitDataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun setPositionOffset(offset: IslandPositionOffset) {
        context.OrbitDataStore.edit {
            it[Keys.OFFSET_X_DP] = offset.xDp
            it[Keys.OFFSET_Y_DP] = offset.yDp
        }
    }

    suspend fun setLandscapeOffset(offset: IslandPositionOffset) {
        context.OrbitDataStore.edit {
            it[Keys.LANDSCAPE_OFFSET_X_DP] = offset.xDp
            it[Keys.LANDSCAPE_OFFSET_Y_DP] = offset.yDp
        }
    }

    suspend fun setExpandedOffset(offset: IslandPositionOffset) {
        context.OrbitDataStore.edit {
            it[Keys.EXPANDED_OFFSET_X_DP] = offset.xDp
            it[Keys.EXPANDED_OFFSET_Y_DP] = offset.yDp
        }
    }

    suspend fun setAppearanceConfig(config: IslandAppearanceConfig) {
        val safe = config.clamped()
        context.OrbitDataStore.edit {
            it[Keys.WIDTH_PERCENT] = safe.widthPercent
            it[Keys.COMPACT_HEIGHT_DP] = safe.compactHeightDp
            it[Keys.EXPANDED_WIDTH_DP] = safe.expandedWidthDp
            it[Keys.EXPANDED_HEIGHT_DP] = safe.expandedHeightDp
            it[Keys.AUTO_COLLAPSE_SECONDS] = safe.autoCollapseSeconds
            it[Keys.MEMORY_DURATION_SECONDS] = safe.memoryDurationSeconds
            it[Keys.LOCK_CAMERA_ORIENTATION] = safe.lockToCameraOrientation
            it[Keys.CHARGING_DISPLAY_MODE] = safe.chargingDisplayMode.name
            it[Keys.DUAL_SPLIT_ENABLED] = true
            it[Keys.DUAL_ISLAND_SIDE] = safe.dualIslandSide.name
            it[Keys.HIDE_IN_FULLSCREEN] = safe.hideInFullscreen
            it[Keys.HIDE_ON_LOCK_SCREEN] = safe.hideOnLockScreen
            it[Keys.APPEARANCE_LOCKED] = safe.isAppearanceLocked
            it[Keys.DARK_THEME_ENABLED] = safe.darkThemeEnabled
            it[Keys.AUTO_HIDE_ON_LOW_BATTERY] = safe.autoHideOnLowBattery
        }
    }

    suspend fun setPriorityOrder(order: List<ActivitySource>) {
        val normalized = normalizePriorityOrder(order)
        context.OrbitDataStore.edit {
            it[Keys.PRIORITY_ORDER] = normalized.joinToString("|") { src -> src.name }
        }
    }

    suspend fun setCameraCutout(config: CameraCutoutConfig) {
        val safe = config.clamped()
        context.OrbitDataStore.edit {
            it[Keys.CAMERA_ENABLED] = safe.enabled
            it[Keys.CAMERA_DIAMETER_DP] = safe.diameterDp
            it[Keys.CAMERA_OFFSET_X_DP] = safe.offsetXDp
            it[Keys.CAMERA_OFFSET_Y_DP] = safe.offsetYDp
        }
    }

    suspend fun setGestureConfig(config: GestureConfig) {
        context.OrbitDataStore.edit {
            it[Keys.GESTURE_SINGLE] = config.singleTap.name
            it[Keys.GESTURE_SINGLE_APP] = config.singleTapAppPackage.orEmpty()
            it[Keys.GESTURE_DOUBLE] = config.doubleTap.name
            it[Keys.GESTURE_DOUBLE_APP] = config.doubleTapAppPackage.orEmpty()
            it[Keys.GESTURE_LONG] = config.longPress.name
            it[Keys.GESTURE_LONG_APP] = config.longPressAppPackage.orEmpty()
            it[Keys.GESTURE_HAPTIC] = config.hapticFeedbackEnabled
            it[Keys.GESTURE_SOUND] = config.soundFeedbackEnabled
        }
    }

    suspend fun setEventToggles(toggles: EventTogglesConfig) {
        context.OrbitDataStore.edit {
            it[Keys.EVT_MEDIA] = toggles.mediaEnabled
            it[Keys.EVT_CALLS] = toggles.callsEnabled
            it[Keys.EVT_NOTIFICATIONS] = toggles.notificationsEnabled
            it[Keys.EVT_NAV] = toggles.navigationEnabled
            it[Keys.EVT_PROGRESS] = toggles.progressEnabled
            it[Keys.EVT_TIMER] = toggles.timerEnabled
            it[Keys.EVT_SCREEN_RECORD] = toggles.screenRecordingEnabled
            it[Keys.EVT_VOICE_RECORD] = toggles.voiceRecordingEnabled
            it[Keys.EVT_CHARGING] = toggles.chargingEnabled
            it[Keys.EVT_LOW_BATTERY] = toggles.lowBatteryEnabled
            it[Keys.EVT_FLASHLIGHT] = toggles.flashlightEnabled
            it[Keys.EVT_WIFI] = toggles.wifiAlertsEnabled
            it[Keys.EVT_MOBILE_DATA] = toggles.mobileDataAlertsEnabled
            it[Keys.EVT_HEADPHONES] = toggles.headphoneAlertsEnabled
            it[Keys.EVT_RINGER] = toggles.ringerModeAlertsEnabled
            it[Keys.EVT_BLUETOOTH] = toggles.bluetoothAlertsEnabled
            it[Keys.EVT_AIRPLANE] = toggles.airplaneAlertsEnabled
            it[Keys.EVT_HOTSPOT] = toggles.hotspotAlertsEnabled
            it[Keys.EVT_VPN] = toggles.vpnAlertsEnabled
            it[Keys.EVT_DND] = toggles.dndAlertsEnabled
            it[Keys.EVT_BRIGHTNESS] = toggles.adaptiveBrightnessAlertsEnabled
            it[Keys.EVT_DARK_MODE] = toggles.darkModeAlertsEnabled
            it[Keys.EVT_AUTO_ROTATE] = toggles.autoRotateAlertsEnabled
            it[Keys.EVT_USB] = toggles.usbAlertsEnabled
            it[Keys.EVT_AUTO_VIBRATE_ON_DND] = toggles.autoVibrateOnDnd
            it[Keys.EVT_HIDE_ACTIVE_APP_ACTIVITY] = toggles.hideActiveAppActivity
            it[Keys.EVT_TODO] = toggles.todoEnabled
            it[Keys.NOTIF_ALLOWLIST_MODE] = toggles.notificationAllowlistMode
            it[Keys.FILTERED_NOTIF_PACKAGES] = toggles.filteredNotificationPackages
            it[Keys.HIDDEN_OVERLAY_PACKAGES] = toggles.hiddenOverlayPackages
        }
    }

    suspend fun setPetShortcuts(packages: List<String>) {
        val clean = packages
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(IslandAppearanceConfig.MAX_PET_SHORTCUTS)
        context.OrbitDataStore.edit {
            it[Keys.PET_SHORTCUT_PACKAGES] = clean.joinToString("|")
        }
    }

    suspend fun exportAllSettingsJson(): String {
        val pos = positionOffset.first()
        val land = landscapeOffset.first()
        val exp = expandedOffset.first()
        val cfg = appearanceConfig.first()
        val cam = cameraCutout.first()
        val gest = gestureConfig.first()
        val toggles = eventToggles.first()
        val prio = priorityOrder.first()
        val shortcuts = petShortcuts.first()
        val todos = todoItems.first()
        val showTodo = showTodoInIsland.first()
        val enabled = isOverlayEnabled.first()

        return JSONObject().apply {
            put("version", 1)
            put("overlayEnabled", enabled)
            put("showTodoInIsland", showTodo)
            put("positionOffset", JSONObject().put("xDp", pos.xDp.toDouble()).put("yDp", pos.yDp.toDouble()))
            put("landscapeOffset", JSONObject().put("xDp", land.xDp.toDouble()).put("yDp", land.yDp.toDouble()))
            put("expandedOffset", JSONObject().put("xDp", exp.xDp.toDouble()).put("yDp", exp.yDp.toDouble()))
            put("appearanceConfig", JSONObject().apply {
                put("widthPercent", cfg.widthPercent)
                put("compactHeightDp", cfg.compactHeightDp)
                put("expandedWidthDp", cfg.expandedWidthDp)
                put("expandedHeightDp", cfg.expandedHeightDp)
                put("autoCollapseSeconds", cfg.autoCollapseSeconds)
                put("memoryDurationSeconds", cfg.memoryDurationSeconds)
                put("lockToCameraOrientation", cfg.lockToCameraOrientation)
                put("chargingDisplayMode", cfg.chargingDisplayMode.name)
                put("dualSplitEnabled", cfg.dualSplitEnabled)
                put("dualIslandSide", cfg.dualIslandSide.name)
                put("hideInFullscreen", cfg.hideInFullscreen)
                put("hideOnLockScreen", cfg.hideOnLockScreen)
                put("isAppearanceLocked", cfg.isAppearanceLocked)
                put("darkThemeEnabled", cfg.darkThemeEnabled)
                put("autoHideOnLowBattery", cfg.autoHideOnLowBattery)
            })
            put("cameraCutout", JSONObject().apply {
                put("enabled", cam.enabled)
                put("diameterDp", cam.diameterDp)
                put("offsetXDp", cam.offsetXDp.toDouble())
                put("offsetYDp", cam.offsetYDp.toDouble())
            })
            put("gestureConfig", JSONObject().apply {
                put("singleTap", gest.singleTap.name)
                put("singleTapAppPackage", gest.singleTapAppPackage.orEmpty())
                put("doubleTap", gest.doubleTap.name)
                put("doubleTapAppPackage", gest.doubleTapAppPackage.orEmpty())
                put("longPress", gest.longPress.name)
                put("longPressAppPackage", gest.longPressAppPackage.orEmpty())
                put("hapticFeedbackEnabled", gest.hapticFeedbackEnabled)
                put("soundFeedbackEnabled", gest.soundFeedbackEnabled)
            })
            put("eventToggles", JSONObject().apply {
                put("mediaEnabled", toggles.mediaEnabled)
                put("callsEnabled", toggles.callsEnabled)
                put("notificationsEnabled", toggles.notificationsEnabled)
                put("navigationEnabled", toggles.navigationEnabled)
                put("progressEnabled", toggles.progressEnabled)
                put("timerEnabled", toggles.timerEnabled)
                put("screenRecordingEnabled", toggles.screenRecordingEnabled)
                put("voiceRecordingEnabled", toggles.voiceRecordingEnabled)
                put("chargingEnabled", toggles.chargingEnabled)
                put("lowBatteryEnabled", toggles.lowBatteryEnabled)
                put("flashlightEnabled", toggles.flashlightEnabled)
                put("wifiAlertsEnabled", toggles.wifiAlertsEnabled)
                put("mobileDataAlertsEnabled", toggles.mobileDataAlertsEnabled)
                put("headphoneAlertsEnabled", toggles.headphoneAlertsEnabled)
                put("ringerModeAlertsEnabled", toggles.ringerModeAlertsEnabled)
                put("bluetoothAlertsEnabled", toggles.bluetoothAlertsEnabled)
                put("airplaneAlertsEnabled", toggles.airplaneAlertsEnabled)
                put("hotspotAlertsEnabled", toggles.hotspotAlertsEnabled)
                put("vpnAlertsEnabled", toggles.vpnAlertsEnabled)
                put("dndAlertsEnabled", toggles.dndAlertsEnabled)
                put("adaptiveBrightnessAlertsEnabled", toggles.adaptiveBrightnessAlertsEnabled)
                put("darkModeAlertsEnabled", toggles.darkModeAlertsEnabled)
                put("autoRotateAlertsEnabled", toggles.autoRotateAlertsEnabled)
                put("usbAlertsEnabled", toggles.usbAlertsEnabled)
                put("autoVibrateOnDnd", toggles.autoVibrateOnDnd)
                put("hideActiveAppActivity", toggles.hideActiveAppActivity)
                put("todoEnabled", toggles.todoEnabled)
                put("notificationAllowlistMode", toggles.notificationAllowlistMode)
                put("filteredNotificationPackages", JSONArray(toggles.filteredNotificationPackages.toList()))
                put("hiddenOverlayPackages", JSONArray(toggles.hiddenOverlayPackages.toList()))
            })
            put("priorityOrder", JSONArray(prio.map { it.name }))
            put("petShortcuts", JSONArray(shortcuts))
            put("todoItems", JSONArray(encodeTodoItems(todos)))
        }.toString(2)
    }

    suspend fun importAllSettingsJson(jsonString: String): Boolean {
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return false
        return runCatching {
            root.optJSONObject("positionOffset")?.let { o ->
                setPositionOffset(
                    IslandPositionOffset(
                        xDp = o.optDouble("xDp", 0.0).toFloat(),
                        yDp = o.optDouble("yDp", 4.0).toFloat()
                    )
                )
            }
            root.optJSONObject("landscapeOffset")?.let { o ->
                setLandscapeOffset(
                    IslandPositionOffset(
                        xDp = o.optDouble("xDp", 0.0).toFloat(),
                        yDp = o.optDouble("yDp", 4.0).toFloat()
                    )
                )
            }
            root.optJSONObject("expandedOffset")?.let { o ->
                setExpandedOffset(
                    IslandPositionOffset(
                        xDp = o.optDouble("xDp", 0.0).toFloat(),
                        yDp = o.optDouble("yDp", 6.0).toFloat()
                    )
                )
            }
            root.optJSONObject("appearanceConfig")?.let { o ->
                setAppearanceConfig(
                    IslandAppearanceConfig(
                        widthPercent = o.optInt("widthPercent", IslandAppearanceConfig.DEFAULT_WIDTH_PERCENT),
                        compactHeightDp = o.optInt("compactHeightDp", IslandAppearanceConfig.DEFAULT_COMPACT_HEIGHT_DP),
                        expandedWidthDp = o.optInt("expandedWidthDp", IslandAppearanceConfig.DEFAULT_EXPANDED_WIDTH_DP),
                        expandedHeightDp = o.optInt("expandedHeightDp", IslandAppearanceConfig.DEFAULT_EXPANDED_HEIGHT_DP),
                        autoCollapseSeconds = o.optInt("autoCollapseSeconds", IslandAppearanceConfig.DEFAULT_AUTO_COLLAPSE_SECONDS),
                        memoryDurationSeconds = o.optInt("memoryDurationSeconds", IslandAppearanceConfig.DEFAULT_MEMORY_DURATION_SECONDS),
                        lockToCameraOrientation = o.optBoolean("lockToCameraOrientation", true),
                        chargingDisplayMode = parseEnum(o.optString("chargingDisplayMode"), ChargingDisplayMode.ALWAYS_WHILE_CHARGING),
                        dualSplitEnabled = o.optBoolean("dualSplitEnabled", true),
                        dualIslandSide = parseEnum(o.optString("dualIslandSide"), DualIslandSide.LEFT),
                        hideInFullscreen = o.optBoolean("hideInFullscreen", false),
                        hideOnLockScreen = o.optBoolean("hideOnLockScreen", false),
                        isAppearanceLocked = o.optBoolean("isAppearanceLocked", false),
                        darkThemeEnabled = o.optBoolean("darkThemeEnabled", true),
                        autoHideOnLowBattery = o.optBoolean("autoHideOnLowBattery", false)
                    )
                )
            }
            root.optJSONObject("cameraCutout")?.let { o ->
                setCameraCutout(
                    CameraCutoutConfig(
                        enabled = o.optBoolean("enabled", true),
                        diameterDp = o.optInt("diameterDp", CameraCutoutConfig.DEFAULT_DIAMETER_DP),
                        offsetXDp = o.optDouble("offsetXDp", 0.0).toFloat(),
                        offsetYDp = o.optDouble("offsetYDp", CameraCutoutConfig.DEFAULT_OFFSET_Y_DP.toDouble()).toFloat()
                    )
                )
            }
            root.optJSONObject("gestureConfig")?.let { o ->
                setGestureConfig(
                    GestureConfig(
                        singleTap = parseGestureAction(o.optString("singleTap"), IslandGestureAction.EXPAND_OR_COLLAPSE),
                        singleTapAppPackage = o.optString("singleTapAppPackage").takeIf { it.isNotBlank() },
                        doubleTap = parseGestureAction(o.optString("doubleTap"), IslandGestureAction.MEDIA_PLAY_PAUSE),
                        doubleTapAppPackage = o.optString("doubleTapAppPackage").takeIf { it.isNotBlank() },
                        longPress = parseGestureAction(o.optString("longPress"), IslandGestureAction.OPEN_ACTIVE_APP),
                        longPressAppPackage = o.optString("longPressAppPackage").takeIf { it.isNotBlank() },
                        hapticFeedbackEnabled = o.optBoolean("hapticFeedbackEnabled", true),
                        soundFeedbackEnabled = o.optBoolean("soundFeedbackEnabled", true)
                    )
                )
            }
            root.optJSONObject("eventToggles")?.let { o ->
                val filtered = o.optJSONArray("filteredNotificationPackages")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.toSet()
                } ?: emptySet()
                val hiddenApps = o.optJSONArray("hiddenOverlayPackages")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.toSet()
                } ?: emptySet()
                setEventToggles(
                    EventTogglesConfig(
                        mediaEnabled = o.optBoolean("mediaEnabled", true),
                        callsEnabled = o.optBoolean("callsEnabled", true),
                        notificationsEnabled = o.optBoolean("notificationsEnabled", true),
                        navigationEnabled = o.optBoolean("navigationEnabled", true),
                        progressEnabled = o.optBoolean("progressEnabled", true),
                        timerEnabled = o.optBoolean("timerEnabled", true),
                        screenRecordingEnabled = o.optBoolean("screenRecordingEnabled", true),
                        voiceRecordingEnabled = o.optBoolean("voiceRecordingEnabled", true),
                        chargingEnabled = o.optBoolean("chargingEnabled", true),
                        lowBatteryEnabled = o.optBoolean("lowBatteryEnabled", true),
                        flashlightEnabled = o.optBoolean("flashlightEnabled", true),
                        wifiAlertsEnabled = o.optBoolean("wifiAlertsEnabled", true),
                        mobileDataAlertsEnabled = o.optBoolean("mobileDataAlertsEnabled", true),
                        headphoneAlertsEnabled = o.optBoolean("headphoneAlertsEnabled", true),
                        ringerModeAlertsEnabled = o.optBoolean("ringerModeAlertsEnabled", true),
                        bluetoothAlertsEnabled = o.optBoolean("bluetoothAlertsEnabled", true),
                        airplaneAlertsEnabled = o.optBoolean("airplaneAlertsEnabled", true),
                        hotspotAlertsEnabled = o.optBoolean("hotspotAlertsEnabled", true),
                        vpnAlertsEnabled = o.optBoolean("vpnAlertsEnabled", true),
                        dndAlertsEnabled = o.optBoolean("dndAlertsEnabled", true),
                        adaptiveBrightnessAlertsEnabled = o.optBoolean("adaptiveBrightnessAlertsEnabled", true),
                        darkModeAlertsEnabled = o.optBoolean("darkModeAlertsEnabled", true),
                        autoRotateAlertsEnabled = o.optBoolean("autoRotateAlertsEnabled", true),
                        usbAlertsEnabled = o.optBoolean("usbAlertsEnabled", true),
                        autoVibrateOnDnd = o.optBoolean("autoVibrateOnDnd", false),
                        hideActiveAppActivity = o.optBoolean("hideActiveAppActivity", false),
                        todoEnabled = o.optBoolean("todoEnabled", true),
                        notificationAllowlistMode = o.optBoolean("notificationAllowlistMode", false),
                        filteredNotificationPackages = filtered,
                        hiddenOverlayPackages = hiddenApps
                    )
                )
            }
            root.optJSONArray("priorityOrder")?.let { arr ->
                val parsed = (0 until arr.length()).mapNotNull { i ->
                    ActivitySource.entries.firstOrNull { it.name == arr.optString(i) }
                }
                setPriorityOrder(parsed)
            }
            root.optJSONArray("petShortcuts")?.let { arr ->
                val list = (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
                setPetShortcuts(list)
            }
            if (root.has("showTodoInIsland")) {
                setShowTodoInIsland(root.optBoolean("showTodoInIsland", true))
            }
            root.optJSONArray("todoItems")?.let { arr ->
                val items = decodeTodoItems(arr.toString())
                context.OrbitDataStore.edit { it[Keys.TODO_ITEMS_JSON] = encodeTodoItems(items) }
            }
            true
        }.getOrDefault(false)
    }

    private fun parseGestureAction(raw: String?, fallback: IslandGestureAction): IslandGestureAction {
        return IslandGestureAction.entries.firstOrNull { it.name == raw } ?: fallback
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }

    private fun encodeTodoItems(items: List<TodoItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("isDone", item.isDone)
                    put("createdAtEpochMs", item.createdAtEpochMs)
                    put("targetCount", item.targetCount)
                    put("completedCount", item.completedCount)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeTodoItems(raw: String): List<TodoItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val isDone = obj.optBoolean("isDone", false)
                    val targetCount = obj.optInt("targetCount", 1).coerceAtLeast(1)
                    val completedCount = obj.optInt("completedCount", if (isDone) targetCount else 0)
                        .coerceIn(0, targetCount)
                    add(
                        TodoItem(
                            id = id,
                            title = title,
                            isDone = isDone || completedCount >= targetCount,
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
                            targetCount = targetCount,
                            completedCount = if (isDone && completedCount < targetCount) targetCount else completedCount
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
