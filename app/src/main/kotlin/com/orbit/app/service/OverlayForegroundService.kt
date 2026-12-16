package com.orbit.app.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.core.activity.ActivityCoordinator
import com.orbit.app.core.data.OverlayPreferencesRepository
import com.orbit.app.core.events.CallAndNotificationMonitor
import com.orbit.app.core.events.ChargingMonitor
import com.orbit.app.core.events.ClockAndProgressMonitor
import com.orbit.app.core.events.FlashlightController
import com.orbit.app.core.events.MediaSessionMonitor
import com.orbit.app.core.events.NavigationMonitor
import com.orbit.app.core.events.NotificationActionStore
import com.orbit.app.core.events.SystemEventMonitor
import com.orbit.app.core.model.ActivityId
import com.orbit.app.core.model.ActivityPriority
import com.orbit.app.core.model.ActivitySource
import com.orbit.app.core.model.IslandGestureAction
import com.orbit.app.core.model.IslandPresentationMode
import com.orbit.app.core.model.LiveActivity
import com.orbit.app.core.model.OverlayServiceStatus
import com.orbit.app.core.model.TodoActivityPayload
import com.orbit.app.core.overlay.AccessibilityOverlayHost
import com.orbit.app.core.overlay.AppShortcutCatalog
import com.orbit.app.core.overlay.OverlayWindowController
import com.orbit.app.widget.GoalWidgetProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps Orbit Live Activities, monitors, visibility rules, and gesture actions active.
 */
@AndroidEntryPoint
class OverlayForegroundService : Service() {

    @Inject lateinit var activityCoordinator: ActivityCoordinator
    @Inject lateinit var overlayController: OverlayWindowController
    @Inject lateinit var preferencesRepository: OverlayPreferencesRepository
    @Inject lateinit var mediaSessionMonitor: MediaSessionMonitor
    @Inject lateinit var flashlightController: FlashlightController
    @Inject lateinit var chargingMonitor: ChargingMonitor
    @Inject lateinit var navigationMonitor: NavigationMonitor
    @Inject lateinit var clockAndProgressMonitor: ClockAndProgressMonitor
    @Inject lateinit var callAndNotificationMonitor: CallAndNotificationMonitor
    @Inject lateinit var systemEventMonitor: SystemEventMonitor
    @Inject lateinit var notificationActionStore: NotificationActionStore
    @Inject lateinit var appShortcutCatalog: AppShortcutCatalog

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observingPreferences = false
    private var autoCollapseJob: Job? = null
    private var todoAutoHideJob: Job? = null
    private var lastCollapseElapsedMs: Long = 0L
    private val keyguardLocked = MutableStateFlow(false)
    private val idleBurnInHidden = MutableStateFlow(false)
    private var idleBurnInJob: Job? = null
    private var keyguardReceiverRegistered = false

    private val keyguardReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    keyguardLocked.value = true
                    serviceScope.launch { activityCoordinator.setKeyguardLocked(true) }
                }
                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                    idleBurnInHidden.value = false
                    if (intent.action == Intent.ACTION_USER_PRESENT) {
                        keyguardLocked.value = false
                        serviceScope.launch { activityCoordinator.setKeyguardLocked(false) }
                    } else {
                        refreshKeyguardState()
                    }
                }
                else -> refreshKeyguardState()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        appShortcutCatalog.preload()
        registerKeyguardReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NOTIFICATION_ID,
            buildServiceNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )

        if (intent?.action == ACTION_STOP) {
            stopOverlayAndSelf()
            return START_NOT_STICKY
        }

        val hasOverlaySurfacePermission =
            Settings.canDrawOverlays(this) || AccessibilityOverlayHost.isConnected()
        if (!hasOverlaySurfacePermission) {
            Log.w(TAG, "Overlay permission missing; stopping service")
            serviceScope.launch {
                activityCoordinator.setServiceStatus(OverlayServiceStatus.PERMISSION_MISSING)
                preferencesRepository.setOverlayEnabled(false)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val attached = overlayController.attach(
            uiState = activityCoordinator.uiState,
            mediaArtwork = mediaSessionMonitor.artwork,
            mediaController = mediaSessionMonitor,
            flashlightController = flashlightController,
            notificationController = notificationActionStore,
            onExpand = ::expandOverlay,
            onCollapse = ::collapseOverlay,
            onCycleActivity = ::cycleActiveActivity,
            onDismissActivity = ::dismissActivityById,
            onGestureAction = ::handleGestureAction,
            onInteraction = ::resetAutoCollapseTimer,
            onOpenApp = ::openMainApp,
            onOpenActiveApp = ::openPrimaryActivityApp,
            onOpenShortcutPicker = ::openShortcutPicker,
            onTodoToggle = { id ->
                serviceScope.launch {
                    preferencesRepository.toggleTodoItem(id)
                    GoalWidgetProvider.notifyDataChanged(applicationContext)
                }
            },
            onTodoQuickAdd = { title ->
                serviceScope.launch {
                    preferencesRepository.addTodoItem(title)
                    GoalWidgetProvider.notifyDataChanged(applicationContext)
                }
            }
        )

        serviceScope.launch {
            if (attached) {
                activityCoordinator.setServiceStatus(OverlayServiceStatus.RUNNING)
                preferencesRepository.setOverlayEnabled(true)
                systemEventMonitor.start()
                observePreferencesOnce()
            } else {
                activityCoordinator.setServiceStatus(OverlayServiceStatus.ERROR)
                stopSelf()
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        autoCollapseJob?.cancel()
        unregisterKeyguardReceiver()
        stopAllEventMonitors()
        overlayController.detach()
        val cleanupJob = serviceScope.launch {
            activityCoordinator.setServiceStatus(OverlayServiceStatus.STOPPED)
        }
        cleanupJob.invokeOnCompletion {
            serviceScope.cancel()
        }
        super.onDestroy()
    }

    private fun registerKeyguardReceiver() {
        if (keyguardReceiverRegistered) return
        refreshKeyguardState()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            registerReceiver(keyguardReceiver, filter, RECEIVER_EXPORTED)
            keyguardReceiverRegistered = true
        }
    }

    private fun unregisterKeyguardReceiver() {
        if (!keyguardReceiverRegistered) return
        keyguardReceiverRegistered = false
        runCatching { unregisterReceiver(keyguardReceiver) }
    }

    private fun refreshKeyguardState() {
        val km = getSystemService(KeyguardManager::class.java)
        val locked = km?.isKeyguardLocked == true
        keyguardLocked.value = locked
        serviceScope.launch {
            activityCoordinator.setKeyguardLocked(locked)
        }
    }

    private fun stopAllEventMonitors() {
        systemEventMonitor.stop()
        callAndNotificationMonitor.stop()
        clockAndProgressMonitor.stop()
        navigationMonitor.stop()
        chargingMonitor.stop()
        flashlightController.stop()
        mediaSessionMonitor.stop()
    }

    private fun observePreferencesOnce() {
        if (observingPreferences) return
        observingPreferences = true
        serviceScope.launch {
            combine(
                preferencesRepository.positionOffset,
                preferencesRepository.landscapeOffset,
                preferencesRepository.appearanceConfig
            ) { portrait, landscape, config ->
                Triple(portrait, landscape, config)
            }.collectLatest { (portrait, landscape, config) ->
                activityCoordinator.updateOffset(portrait)
                activityCoordinator.updateLandscapeOffset(landscape)
                activityCoordinator.updateAppearanceConfig(config)
                overlayController.updateOffsets(
                    portraitOffset = portrait,
                    landscapeOffset = landscape,
                    lockToCameraOrientation = config.lockToCameraOrientation
                )
                chargingMonitor.setDisplayMode(config.chargingDisplayMode)
                flashlightController.setMemoryDurationSeconds(config.memoryDurationSeconds)
                mediaSessionMonitor.setMemoryDurationSeconds(config.memoryDurationSeconds)
                if (activityCoordinator.uiState.value.presentationMode ==
                    IslandPresentationMode.EXPANDED
                ) {
                    resetAutoCollapseTimer()
                }
            }
        }
        serviceScope.launch {
            chargingMonitor.batteryPercent.collectLatest { pct ->
                activityCoordinator.updateBatteryPercent(pct)
            }
        }
        serviceScope.launch {
            preferencesRepository.expandedOffset.collectLatest { expOffset ->
                activityCoordinator.updateExpandedOffset(expOffset)
            }
        }
        serviceScope.launch {
            preferencesRepository.cameraCutout.collectLatest { camera ->
                activityCoordinator.updateCameraCutout(camera)
            }
        }
        serviceScope.launch {
            var previousItems: List<com.orbit.app.core.model.TodoItem>? = null
            var previousEnabled: Boolean? = null
            combine(
                preferencesRepository.todoItems,
                preferencesRepository.showTodoInIsland,
                preferencesRepository.eventToggles
            ) { items, showInIsland, toggles ->
                Triple(items, showInIsland, toggles.todoEnabled)
            }.collectLatest { (items, showInIsland, enabled) ->
                val todoId = ActivityId("todo:list")
                val prev = previousItems
                val prevEn = previousEnabled
                previousItems = items
                previousEnabled = enabled
                val justTurnedOn = prevEn == false && enabled
                // Do not show Task on service startup; show when user adds, completes, deletes, undoes, or turns Tasks on
                if ((prev == null || prev == items) && !justTurnedOn) {
                    if (!showInIsland || !enabled || items.isEmpty()) {
                        todoAutoHideJob?.cancel()
                        activityCoordinator.removeActivity(todoId)
                    }
                    return@collectLatest
                }
                todoAutoHideJob?.cancel()
                val wasDeleted = prev != null && items.size < prev.size
                if (!showInIsland || !enabled || items.isEmpty()) {
                    activityCoordinator.removeActivity(todoId)
                } else if (wasDeleted) {
                    // Do not show task deletion in Orbital Path, and dismiss if currently visible
                    activityCoordinator.removeActivity(todoId)
                    return@collectLatest
                } else {
                    val pending = items.count { !it.isDone }
                    val topPending = items.firstOrNull { !it.isDone }?.title ?: "All tasks complete"
                    activityCoordinator.upsertActivity(
                        LiveActivity(
                            id = todoId,
                            source = ActivitySource.TODO,
                            priority = ActivityPriority.AMBIENT,
                            title = if (pending > 0) "$pending Tasks" else "Tasks Done",
                            subtitle = topPending,
                            todo = TodoActivityPayload(
                                items = items,
                                pendingCount = pending,
                                totalCount = items.size
                            ),
                            updatedAtEpochMs = System.currentTimeMillis()
                        ),
                        bringToFront = true
                    )
                    todoAutoHideJob = serviceScope.launch {
                        val durationMs = (activityCoordinator.uiState.value.appearanceConfig.memoryDurationSeconds
                            .coerceAtLeast(5)) * 1000L
                        var idleElapsed = 0L
                        while (idleElapsed < durationMs) {
                            delay(500L)
                            val ui = activityCoordinator.uiState.value
                            val isTodoExpanded = ui.presentationMode == IslandPresentationMode.EXPANDED &&
                                ui.primaryActivity?.id == todoId
                            if (isTodoExpanded) {
                                idleElapsed = 0L
                            } else {
                                idleElapsed += 500L
                            }
                        }
                        activityCoordinator.removeActivity(todoId)
                    }
                }
            }
        }
        serviceScope.launch {
            preferencesRepository.gestureConfig.collectLatest { gestures ->
                activityCoordinator.updateGestureConfig(gestures)
            }
        }
        serviceScope.launch {
            preferencesRepository.eventToggles.collectLatest { toggles ->
                activityCoordinator.updateEventToggles(toggles)
                systemEventMonitor.setEventToggles(toggles)
                callAndNotificationMonitor.setEventToggles(toggles)
                if (toggles.callsEnabled || toggles.notificationsEnabled || toggles.screenRecordingEnabled || toggles.voiceRecordingEnabled) {
                    callAndNotificationMonitor.start()
                } else {
                    callAndNotificationMonitor.stop()
                }
                clockAndProgressMonitor.setToggles(
                    timer = toggles.timerEnabled,
                    progress = toggles.progressEnabled
                )
                if (toggles.timerEnabled || toggles.progressEnabled) {
                    clockAndProgressMonitor.start()
                } else {
                    clockAndProgressMonitor.stop()
                }
                if (toggles.mediaEnabled) mediaSessionMonitor.start() else mediaSessionMonitor.stop()
                if (toggles.navigationEnabled) navigationMonitor.start() else navigationMonitor.stop()
                if (toggles.chargingEnabled) chargingMonitor.start() else chargingMonitor.stop()
                if (toggles.flashlightEnabled) flashlightController.start() else flashlightController.stop()
            }
        }
        serviceScope.launch {
            preferencesRepository.priorityOrder.collectLatest { order ->
                activityCoordinator.updatePriorityOrder(order)
            }
        }
        serviceScope.launch {
            preferencesRepository.petShortcuts.collectLatest { shortcuts ->
                activityCoordinator.updatePetShortcuts(shortcuts)
            }
        }
        serviceScope.launch {
            combine(
                activityCoordinator.uiState,
                AccessibilityOverlayHost.isFullscreenWindow,
                AccessibilityOverlayHost.foregroundPackage,
                idleBurnInHidden
            ) { state, isFullscreen, fgPkg, burnInHidden ->
                val km = getSystemService(KeyguardManager::class.java)
                val liveLocked = km?.isKeyguardLocked == true
                if (liveLocked != keyguardLocked.value) {
                    keyguardLocked.value = liveLocked
                    serviceScope.launch { activityCoordinator.setKeyguardLocked(liveLocked) }
                }
                val isIdleAndStill = state.presentationMode == IslandPresentationMode.IDLE &&
                    state.activeActivities.isEmpty() &&
                    !state.isCalibratingPosition &&
                    !state.isCalibratingCamera &&
                    !state.isCalibratingExpandedPosition
                if (!isIdleAndStill) {
                    idleBurnInJob?.cancel()
                    idleBurnInJob = null
                    if (burnInHidden) idleBurnInHidden.value = false
                } else if (!burnInHidden && idleBurnInJob?.isActive != true) {
                    idleBurnInJob = serviceScope.launch {
                        delay(7_000L)
                        idleBurnInHidden.value = true
                    }
                }
                val shouldHideLogo = isIdleAndStill && burnInHidden
                if (state.isIdleLogoHidden != shouldHideLogo) {
                    serviceScope.launch { activityCoordinator.setIdleLogoHidden(shouldHideLogo) }
                }
                val cfg = state.appearanceConfig
                val hiddenByFullscreen = cfg.hideInFullscreen && isFullscreen
                val hiddenByApp = fgPkg != null && fgPkg in state.eventToggles.hiddenOverlayPackages
                val bm = getSystemService(android.os.BatteryManager::class.java)
                val isLowBattery = state.batteryPercent in 1..15 && bm?.isCharging != true
                val hiddenByLowBattery = cfg.autoHideOnLowBattery && isLowBattery
                hiddenByFullscreen || hiddenByApp || hiddenByLowBattery
            }.collectLatest { shouldHide ->
                activityCoordinator.setTemporarilyHidden(shouldHide)
            }
        }
    }

    private fun expandOverlay() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastCollapseElapsedMs < 280L) return
        serviceScope.launch {
            activityCoordinator.setPresentationMode(IslandPresentationMode.EXPANDED)
            resetAutoCollapseTimer()
        }
    }

    private fun collapseOverlay() {
        lastCollapseElapsedMs = android.os.SystemClock.elapsedRealtime()
        autoCollapseJob?.cancel()
        autoCollapseJob = null
        serviceScope.launch {
            val current = activityCoordinator.uiState.value
            val next = when {
                current.primaryActivity == null -> IslandPresentationMode.IDLE
                current.appearanceConfig.dualSplitEnabled && current.activeActivities.size > 1 ->
                    IslandPresentationMode.DUAL_SPLIT
                else -> IslandPresentationMode.COMPACT
            }
            activityCoordinator.setPresentationMode(next)
        }
    }

    private fun cycleActiveActivity(delta: Int) {
        serviceScope.launch {
            activityCoordinator.cyclePrimaryActivity(delta)
        }
    }

    private fun dismissActivityById(id: ActivityId) {
        val target = activityCoordinator.uiState.value.activeActivities.firstOrNull { it.id == id }
        if (target?.flashlight?.isOn == true) {
            flashlightController.turnOff()
        }
        val notifKey = target?.notification?.notificationKey
        if (!notifKey.isNullOrBlank()) {
            notificationActionStore.dismissNotification(notifKey, id)
        } else {
            serviceScope.launch { activityCoordinator.removeActivity(id) }
        }
    }

    private fun handleGestureAction(action: IslandGestureAction, appPackage: String?) {
        when (action) {
            IslandGestureAction.EXPAND_OR_COLLAPSE -> {
                if (activityCoordinator.uiState.value.presentationMode == IslandPresentationMode.EXPANDED) {
                    collapseOverlay()
                } else {
                    expandOverlay()
                }
            }
            IslandGestureAction.MEDIA_PLAY_PAUSE -> mediaSessionMonitor.togglePlayPause()
            IslandGestureAction.MEDIA_NEXT -> mediaSessionMonitor.skipToNext()
            IslandGestureAction.MEDIA_PREVIOUS -> mediaSessionMonitor.skipToPrevious()
            IslandGestureAction.OPEN_ACTIVE_APP -> openPrimaryActivityApp()
            IslandGestureAction.DISMISS_ACTIVITY -> {
                val primary = activityCoordinator.uiState.value.primaryActivity
                collapseOverlay()
                if (primary != null) {
                    dismissActivityById(primary.id)
                }
            }
            IslandGestureAction.LAUNCH_APP -> {
                val target = appPackage ?: activityCoordinator.uiState.value.petShortcuts.firstOrNull()
                if (!target.isNullOrBlank()) {
                    overlayController.launchShortcutPackage(target)
                }
            }
            IslandGestureAction.TAKE_SCREENSHOT -> {
                AccessibilityOverlayHost.takeScreenshot()
            }
            IslandGestureAction.TOGGLE_FLASHLIGHT -> {
                flashlightController.toggle()
            }
            IslandGestureAction.NONE -> Unit
        }
    }

    private fun openPrimaryActivityApp() {
        val primary = activityCoordinator.uiState.value.primaryActivity
        if (primary?.charging != null) {
            overlayController.openBatterySettings()
            collapseOverlay()
            return
        }
        val notifKey = primary?.notification?.notificationKey
            ?: primary?.call?.notificationKey
            ?: primary?.navigation?.notificationKey
            ?: primary?.progress?.notificationKey
            ?: primary?.clock?.notificationKey
        if (!notifKey.isNullOrBlank()) {
            notificationActionStore.openNotification(notifKey)
            collapseOverlay()
            return
        }
        val pkg = resolvePrimaryPackageName()
        if (!pkg.isNullOrBlank()) {
            overlayController.launchShortcutPackage(pkg)
            collapseOverlay()
        } else {
            openMainApp()
        }
    }

    private fun resolvePrimaryPackageName(): String? {
        val primary = activityCoordinator.uiState.value.primaryActivity ?: return null
        return primary.media?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.call?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.notification?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.progress?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.clock?.packageName?.takeIf { it.isNotBlank() }
            ?: if (primary.navigation != null) "com.google.android.apps.maps" else null
    }

    private fun resetAutoCollapseTimer() {
        autoCollapseJob?.cancel()
        val timeoutSeconds = activityCoordinator.uiState.value.appearanceConfig.autoCollapseSeconds
        if (timeoutSeconds <= 0) return
        autoCollapseJob = serviceScope.launch {
            delay(timeoutSeconds * 1000L)
            if (activityCoordinator.uiState.value.presentationMode == IslandPresentationMode.EXPANDED) {
                collapseOverlay()
            }
        }
    }

    private fun openMainApp() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(launchIntent)
    }

    private fun openShortcutPicker() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_SHORTCUTS_DRAWER, true)
        }
        startActivity(launchIntent)
    }

    private fun stopOverlayAndSelf() {
        autoCollapseJob?.cancel()
        stopAllEventMonitors()
        overlayController.detach()
        serviceScope.launch {
            preferencesRepository.setOverlayEnabled(false)
            activityCoordinator.setServiceStatus(OverlayServiceStatus.STOPPED)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = getString(R.string.overlay_channel_description)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildServiceNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_orbit_notification)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openAppIntent)
            .build()
    }

    companion object {
        private const val TAG = "OrbitService"
        private const val CHANNEL_ID = "Orbit_overlay"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_START = "com.orbit.app.action.START_OVERLAY"
        private const val ACTION_STOP = "com.orbit.app.action.STOP_OVERLAY"

        fun createStartIntent(context: Context): Intent =
            Intent(context, OverlayForegroundService::class.java).setAction(ACTION_START)

        fun createStopIntent(context: Context): Intent =
            Intent(context, OverlayForegroundService::class.java).setAction(ACTION_STOP)
    }
}
