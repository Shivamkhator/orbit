package com.orbit.app.core.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.orbit.app.core.designsystem.OrbitTheme
import com.orbit.app.core.model.ActivityId
import com.orbit.app.core.model.CameraCutoutConfig
import com.orbit.app.core.model.FlashlightControllerContract
import com.orbit.app.core.model.IslandAppearanceConfig
import com.orbit.app.core.model.IslandGestureAction
import com.orbit.app.core.model.IslandPositionOffset
import com.orbit.app.core.model.IslandPresentationMode
import com.orbit.app.core.model.IslandUiState
import com.orbit.app.core.model.MediaTransportController
import com.orbit.app.core.model.NotificationActionController
import com.orbit.app.core.model.OrbitQuickAction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Manages the floating WindowManager overlay view hosting Jetpack Compose UI.
 *
 * Uses `TYPE_ACCESSIBILITY_OVERLAY` (highest Z-index, draws above Status Bar) whenever
 * [OrbitAccessibilityService] is enabled, falling back cleanly to `TYPE_APPLICATION_OVERLAY`.
 * Supports camera-anchored rotation locking, independent portrait/landscape offsets, dynamic
 * IME focus switching for inline notification replies, and DisplayCutout auto-detection.
 */
@Singleton
class OverlayWindowController @Inject constructor(
    @param:ApplicationContext private val appContext: Context
) {
    private val displayManager: DisplayManager? by lazy {
        appContext.getSystemService(DisplayManager::class.java)
    }

    private val appWindowContext: Context by lazy {
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        if (defaultDisplay != null) {
            appContext.createWindowContext(
                defaultDisplay,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null
            )
        } else {
            appContext
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeWindowManager: WindowManager? = null
    private var activeWindowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    private var composeView: ComposeView? = null
    private var expandedComposeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var expandedLayoutParams: WindowManager.LayoutParams? = null

    private var stateCollectorJob: Job? = null
    private var accessibilityWatcherJob: Job? = null
    private var activeFlashlightController: FlashlightControllerContract? = null
    private var activeOnExpand: (() -> Unit)? = null

    private var lastPortraitOffset = IslandPositionOffset()
    private var lastLandscapeOffset = IslandPositionOffset()
    private var lastLockToCameraOrientation = true
    private var lastWantsFullWidth = false
    private var isImeFocusActive = false
    private val displayRotation = MutableStateFlow(Surface.ROTATION_0)
    private val visualExpandActive = MutableStateFlow(false)
    private val appliedFullWidth = MutableStateFlow(false)

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                val rot = currentDisplayRotation()
                displayRotation.value = rot
                updatePositionAndOrientation(
                    portraitOffset = lastPortraitOffset,
                    landscapeOffset = lastLandscapeOffset,
                    lockToCamera = lastLockToCameraOrientation,
                    rotation = rot
                )
            }
        }
    }

    val isAttached: Boolean
        get() = composeView != null

    @SuppressLint("ClickableViewAccessibility")
    fun attach(
        uiState: StateFlow<IslandUiState>,
        mediaArtwork: StateFlow<Bitmap?>,
        mediaController: MediaTransportController,
        flashlightController: FlashlightControllerContract,
        notificationController: NotificationActionController,
        onExpand: () -> Unit,
        onCollapse: () -> Unit,
        onCycleActivity: (Int) -> Unit,
        onDismissActivity: (ActivityId) -> Unit,
        onGestureAction: (IslandGestureAction, String?) -> Unit,
        onInteraction: () -> Unit,
        onOpenApp: () -> Unit,
        onOpenActiveApp: () -> Unit,
        onTodoToggle: (String) -> Unit = {},
        onTodoQuickAdd: (String) -> Unit = {},
        onOpenShortcutPicker: () -> Unit = {}
    ): Boolean {
        if (composeView != null) return true
        activeFlashlightController = flashlightController
        activeOnExpand = onExpand

        val accService = AccessibilityOverlayHost.service.value
        val useAccessibility = accService != null
        if (!useAccessibility && !Settings.canDrawOverlays(appContext)) {
            Log.w(TAG, "Cannot attach overlay: neither Accessibility nor Overlay permission granted")
            return false
        }

        val hostContext: Context = accService ?: appWindowContext
        val wm = hostContext.getSystemService(WindowManager::class.java)
        val windowType = if (useAccessibility) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val initial = uiState.value
        lastPortraitOffset = initial.offset
        lastLandscapeOffset = initial.landscapeOffset
        lastLockToCameraOrientation = initial.appearanceConfig.lockToCameraOrientation
        val rot = currentDisplayRotation()
        displayRotation.value = rot

        val owner = OverlayLifecycleOwner()
        val params = createLayoutParams(
            windowType = windowType,
            portraitOffset = initial.offset,
            landscapeOffset = initial.landscapeOffset,
            lockToCamera = initial.appearanceConfig.lockToCameraOrientation,
            rotation = rot,
            hostContext = hostContext
        )

        val view = ComposeView(hostContext).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setOnApplyWindowInsetsListener { _, insets ->
                val statusVisible = insets.isVisible(WindowInsets.Type.statusBars())
                AccessibilityOverlayHost.updateFullscreen(!statusVisible)
                insets
            }
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE &&
                    uiState.value.presentationMode == IslandPresentationMode.EXPANDED
                ) {
                    setTextInputFocused(false)
                    onCollapse()
                }
                false
            }
            setContent {
                val state by uiState.collectAsState()
                val artwork by mediaArtwork.collectAsState()
                val activeRot by displayRotation.collectAsState()
                val isLandscapeScreen = activeRot == Surface.ROTATION_90 || activeRot == Surface.ROTATION_270
                val effectiveLockToCamera = state.appearanceConfig.lockToCameraOrientation
                val cameraRotationDeg = resolveRotationDegrees(
                    rotation = activeRot,
                    lockToCamera = effectiveLockToCamera
                )
                val activeWidthPx = resolveActiveWidthPx(
                    hostContext = hostContext,
                    wm = wm,
                    rotation = activeRot,
                    lockToCamera = effectiveLockToCamera
                )
                val activeHeightPx = resolveActiveHeightPx(
                    hostContext = hostContext,
                    wm = wm,
                    rotation = activeRot,
                    lockToCamera = effectiveLockToCamera
                )
                val density = hostContext.resources.displayMetrics.density.coerceAtLeast(1f)
                val currentWidthDp = kotlin.math.ceil((activeWidthPx / density).toDouble())
                    .toInt()
                    .coerceAtLeast(320)
                val screenHeightDp = kotlin.math.floor((activeHeightPx / density).toDouble())
                    .toInt()
                    .coerceAtLeast(300)
                val expandedWidthDp = currentWidthDp
                    .coerceAtLeast(IslandAppearanceConfig.MIN_EXPANDED_WIDTH_DP)
                OrbitTheme(darkTheme = true) {
                    Box(
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val sideRotated = kotlin.math.abs(cameraRotationDeg) == 90f
                                val childConstraints = if (sideRotated) {
                                    Constraints(
                                        minWidth = 0,
                                        maxWidth = constraints.maxHeight,
                                        minHeight = 0,
                                        maxHeight = constraints.maxWidth
                                    )
                                } else {
                                    constraints
                                }
                                val placeable = measurable.measure(childConstraints)
                                val layoutW = if (sideRotated) placeable.height else placeable.width
                                val layoutH = if (sideRotated) placeable.width else placeable.height
                                layout(layoutW, layoutH) {
                                    val xPos = (layoutW - placeable.width) / 2
                                    val yPos = (layoutH - placeable.height) / 2
                                    placeable.placeWithLayer(xPos, yPos) {
                                        rotationZ = cameraRotationDeg
                                    }
                                }
                            }
                    ) {
                        IslandOverlayContent(
                            uiState = state,
                            mediaArtwork = artwork,
                            expandedWidthDp = expandedWidthDp,
                            maxCompactWidthDp = (currentWidthDp - 16).coerceAtLeast(160),
                            maxScreenHeightDp = screenHeightDp,
                            isLandscape = isLandscapeScreen,
                            onExpand = onExpand,
                            onCollapse = {
                                setTextInputFocused(false)
                                onCollapse()
                            },
                            onCycleActivity = onCycleActivity,
                            onDismissActivity = onDismissActivity,
                            onGestureAction = onGestureAction,
                            onInteraction = onInteraction,
                            onOpenApp = onOpenActiveApp,
                            onOpenShortcutPicker = onOpenShortcutPicker,
                            onLaunchShortcut = { packageName ->
                                launchShortcutPackage(packageName)
                                onCollapse()
                            },
                            onMediaPrev = mediaController::skipToPrevious,
                            onMediaPlayPause = mediaController::togglePlayPause,
                            onMediaNext = mediaController::skipToNext,
                            onMediaSeek = mediaController::seekTo,
                            onFlashlightToggle = flashlightController::toggle,
                            onFlashlightBrightnessChange = flashlightController::setBrightnessPercent,
                            onFlashlightTurnOff = flashlightController::turnOff,
                            onNotificationOpen = { key ->
                                notificationController.openNotification(key)
                                setTextInputFocused(false)
                                onCollapse()
                            },
                            onNotificationAction = { key, actionId, reply ->
                                notificationController.triggerAction(key, actionId, reply)
                                if (!reply.isNullOrBlank()) {
                                    setTextInputFocused(false)
                                }
                            },
                            onCopyOtp = { otp ->
                                notificationController.copyText("Verification code", otp)
                            },
                            onTextInputFocusChanged = ::setTextInputFocused,
                            onOpenBatterySettings = {
                                openBatterySettings()
                                setTextInputFocused(false)
                                onCollapse()
                            },
                            onTodoToggle = onTodoToggle,
                            onTodoQuickAdd = onTodoQuickAdd,
                            onVisualExpandActiveChanged = {},
                            showCompactPill = true,
                            showExpandedCard = false,
                            fillContainer = false,
                            isLiveOverlay = true,
                            showCameraCalibrationRing = state.isCalibratingCamera
                        )
                    }
                }
            }
        }

        val expandedParams = createLayoutParams(
            windowType = windowType,
            portraitOffset = IslandPositionOffset(
                xDp = initial.expandedOffset.xDp,
                yDp = initial.appearanceConfig.compactHeightDp + 10f + initial.expandedOffset.yDp
            ),
            landscapeOffset = IslandPositionOffset(xDp = initial.expandedOffset.xDp, yDp = 6f),
            lockToCamera = false,
            rotation = rot,
            hostContext = hostContext
        )

        val expandedView = ComposeView(hostContext).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            visibility = View.GONE
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE &&
                    uiState.value.presentationMode == IslandPresentationMode.EXPANDED
                ) {
                    setTextInputFocused(false)
                    onCollapse()
                }
                false
            }
            setContent {
                val state by uiState.collectAsState()
                val artwork by mediaArtwork.collectAsState()
                val activeRot by displayRotation.collectAsState()
                val isLandscapeScreen = activeRot == Surface.ROTATION_90 || activeRot == Surface.ROTATION_270
                val activeWidthPx = resolveActiveWidthPx(
                    hostContext = hostContext,
                    wm = wm,
                    rotation = activeRot,
                    lockToCamera = false
                )
                val activeHeightPx = resolveActiveHeightPx(
                    hostContext = hostContext,
                    wm = wm,
                    rotation = activeRot,
                    lockToCamera = false
                )
                val density = hostContext.resources.displayMetrics.density.coerceAtLeast(1f)
                val currentWidthDp = kotlin.math.ceil((activeWidthPx / density).toDouble())
                    .toInt()
                    .coerceAtLeast(320)
                val screenHeightDp = kotlin.math.floor((activeHeightPx / density).toDouble())
                    .toInt()
                    .coerceAtLeast(300)
                val expandedWidthDp = currentWidthDp
                    .coerceAtLeast(IslandAppearanceConfig.MIN_EXPANDED_WIDTH_DP)
                OrbitTheme(darkTheme = true) {
                    IslandOverlayContent(
                        uiState = state,
                        mediaArtwork = artwork,
                        expandedWidthDp = expandedWidthDp,
                        maxCompactWidthDp = (currentWidthDp - 16).coerceAtLeast(160),
                        maxScreenHeightDp = screenHeightDp,
                        isLandscape = isLandscapeScreen,
                        showCompactPill = false,
                        showExpandedCard = true,
                        onExpand = onExpand,
                        onCollapse = {
                            setTextInputFocused(false)
                            onCollapse()
                        },
                        onCycleActivity = onCycleActivity,
                        onDismissActivity = onDismissActivity,
                        onGestureAction = onGestureAction,
                        onInteraction = onInteraction,
                        onOpenApp = onOpenActiveApp,
                        onOpenShortcutPicker = onOpenShortcutPicker,
                        onLaunchShortcut = { packageName ->
                            launchShortcutPackage(packageName)
                            onCollapse()
                        },
                        onMediaPrev = mediaController::skipToPrevious,
                        onMediaPlayPause = mediaController::togglePlayPause,
                        onMediaNext = mediaController::skipToNext,
                        onMediaSeek = mediaController::seekTo,
                        onFlashlightToggle = flashlightController::toggle,
                        onFlashlightBrightnessChange = flashlightController::setBrightnessPercent,
                        onFlashlightTurnOff = flashlightController::turnOff,
                        onNotificationOpen = { key ->
                            notificationController.openNotification(key)
                            setTextInputFocused(false)
                            onCollapse()
                        },
                        onNotificationAction = { key, actionId, reply ->
                            notificationController.triggerAction(key, actionId, reply)
                            if (!reply.isNullOrBlank()) {
                                setTextInputFocused(false)
                            }
                        },
                        onCopyOtp = { otp ->
                            notificationController.copyText("Verification code", otp)
                        },
                        onTextInputFocusChanged = ::setTextInputFocused,
                        onOpenBatterySettings = {
                            openBatterySettings()
                            setTextInputFocused(false)
                            onCollapse()
                        },
                        onTodoToggle = onTodoToggle,
                        onTodoQuickAdd = onTodoQuickAdd,
                        onVisualExpandActiveChanged = { active ->
                            visualExpandActive.value = active
                        },
                        fillContainer = false,
                        isLiveOverlay = true,
                        showCameraCalibrationRing = false
                    )
                }
            }
        }

        return try {
            owner.onCreateAndResume()
            wm.addView(view, params)
            wm.addView(expandedView, expandedParams)
            activeWindowManager = wm
            activeWindowType = windowType
            composeView = view
            expandedComposeView = expandedView
            lifecycleOwner = owner
            layoutParams = params
            expandedLayoutParams = expandedParams

            displayManager?.registerDisplayListener(displayListener, null)
            observeWindowSizeChanges(uiState)
            watchAccessibilityUpgrade(
                uiState = uiState,
                mediaArtwork = mediaArtwork,
                mediaController = mediaController,
                flashlightController = flashlightController,
                notificationController = notificationController,
                onExpand = onExpand,
                onCollapse = onCollapse,
                onCycleActivity = onCycleActivity,
                onDismissActivity = onDismissActivity,
                onGestureAction = onGestureAction,
                onInteraction = onInteraction,
                onOpenApp = onOpenApp,
                onOpenActiveApp = onOpenActiveApp,
                onTodoToggle = onTodoToggle,
                onTodoQuickAdd = onTodoQuickAdd,
                onOpenShortcutPicker = onOpenShortcutPicker
            )
            Log.i(TAG, "Overlay attached (type=$windowType, accessibility=$useAccessibility)")
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to attach overlay window", t)
            owner.onDestroy()
            false
        }
    }

    fun updateOffsets(
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset = lastLandscapeOffset,
        lockToCameraOrientation: Boolean = lastLockToCameraOrientation
    ) {
        lastPortraitOffset = portraitOffset
        lastLandscapeOffset = landscapeOffset
        lastLockToCameraOrientation = lockToCameraOrientation
        updatePositionAndOrientation(portraitOffset, landscapeOffset, lockToCameraOrientation)
    }

    /**
     * Switches between pass-through (`FLAG_NOT_FOCUSABLE`) and keyboard-ready (`FLAG_ALT_FOCUSABLE_IM`)
     * only while an inline notification reply input field is active.
     */
    fun setTextInputFocused(focused: Boolean) {
        if (isImeFocusActive == focused) return
        val view = expandedComposeView ?: composeView ?: return
        val params = expandedLayoutParams ?: layoutParams ?: return
        val wm = activeWindowManager ?: return
        isImeFocusActive = focused
        if (focused) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        } else {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM.inv()
        }
        runCatching { wm.updateViewLayout(view, params) }
    }

    fun launchShortcutPackage(packageName: String) {
        val quickAction = OrbitQuickAction.fromShortcutKey(packageName)
        if (quickAction != null) {
            when (quickAction) {
                OrbitQuickAction.QR_SCANNER -> {
                    val qrIntent = Intent("com.android.camera.action.QR_CODE_SCANNER").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val ok = runCatching { appContext.startActivity(qrIntent) }.isSuccess
                    if (!ok) {
                        runCatching {
                            appContext.startActivity(
                                Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                OrbitQuickAction.SCREENSHOT -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        AccessibilityOverlayHost.service.value?.performGlobalAction(
                            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT
                        )
                    }
                }
                OrbitQuickAction.LOCK_SCREEN -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        AccessibilityOverlayHost.service.value?.performGlobalAction(
                            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
                        )
                    }
                }
                OrbitQuickAction.AUTO_BRIGHTNESS -> {
                    val toggled = if (Settings.System.canWrite(appContext)) {
                        runCatching {
                            val current = Settings.System.getInt(
                                appContext.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS_MODE,
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                            )
                            val next = if (current == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                            } else {
                                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                            }
                            Settings.System.putInt(
                                appContext.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS_MODE,
                                next
                            )
                            true
                        }.getOrDefault(false)
                    } else false
                    if (!toggled) {
                        runCatching {
                            appContext.startActivity(
                                Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                OrbitQuickAction.DARK_MODE -> {
                    runCatching {
                        appContext.startActivity(
                            Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                OrbitQuickAction.MOBILE_DATA -> {
                    val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                    } else {
                        Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
                    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    val ok = runCatching { appContext.startActivity(panelIntent) }.isSuccess
                    if (!ok) {
                        runCatching {
                            appContext.startActivity(
                                Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                OrbitQuickAction.WIFI -> {
                    val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    val ok = runCatching { appContext.startActivity(panelIntent) }.isSuccess
                    if (!ok) {
                        runCatching {
                            appContext.startActivity(
                                Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                OrbitQuickAction.BLUETOOTH -> {
                    runCatching {
                        appContext.startActivity(
                            Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                OrbitQuickAction.FLASHLIGHT -> {
                    activeFlashlightController?.toggle()
                }
                OrbitQuickAction.SOUND_MODE -> {
                    val am = appContext.getSystemService(android.media.AudioManager::class.java)
                    val cycled = runCatching {
                        if (am != null) {
                            am.ringerMode = when (am.ringerMode) {
                                android.media.AudioManager.RINGER_MODE_NORMAL -> android.media.AudioManager.RINGER_MODE_VIBRATE
                                android.media.AudioManager.RINGER_MODE_VIBRATE -> android.media.AudioManager.RINGER_MODE_SILENT
                                else -> android.media.AudioManager.RINGER_MODE_NORMAL
                            }
                            true
                        } else false
                    }.getOrDefault(false)
                    if (!cycled) {
                        runCatching {
                            appContext.startActivity(
                                Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                OrbitQuickAction.DND -> {
                    val dndIntent = Intent("android.settings.ZEN_MODE_SETTINGS").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val ok = runCatching { appContext.startActivity(dndIntent) }.isSuccess
                    if (!ok) {
                        runCatching {
                            appContext.startActivity(
                                Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                OrbitQuickAction.HOTSPOT -> {
                    val tetherIntent = Intent().apply {
                        setClassName("com.android.settings", "com.android.settings.TetherSettings")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val ok = runCatching { appContext.startActivity(tetherIntent) }.isSuccess
                    if (!ok) {
                        runCatching {
                            appContext.startActivity(
                                Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
            }
            return
        }
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(launchIntent) }
    }

    fun openBatterySettings() {
        val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { appContext.startActivity(intent) }.isSuccess
        if (!launched) {
            runCatching {
                appContext.startActivity(
                    Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    fun detach() {
        stateCollectorJob?.cancel()
        stateCollectorJob = null
        accessibilityWatcherJob?.cancel()
        accessibilityWatcherJob = null
        isImeFocusActive = false
        runCatching { displayManager?.unregisterDisplayListener(displayListener) }

        val view = composeView ?: return
        val expView = expandedComposeView
        val wm = activeWindowManager
        try {
            wm?.removeViewImmediate(view)
            if (expView != null) {
                runCatching { wm?.removeViewImmediate(expView) }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to remove overlay view cleanly", t)
        } finally {
            lifecycleOwner?.onDestroy()
            composeView = null
            expandedComposeView = null
            lifecycleOwner = null
            layoutParams = null
            expandedLayoutParams = null
            activeWindowManager = null
            Log.i(TAG, "Overlay detached")
        }
    }

    private fun updatePositionAndOrientation(
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset,
        lockToCamera: Boolean,
        rotation: Int = currentDisplayRotation(),
        fullWidthWindow: Boolean = lastWantsFullWidth
    ) {
        val view = composeView ?: return
        val params = layoutParams ?: return
        val wm = activeWindowManager ?: return
        val density = view.context.resources.displayMetrics.density.coerceAtLeast(1f)
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        applyGravityAndOffsets(params, portraitOffset, landscapeOffset, lockToCamera, rotation, density)
        try {
            wm.updateViewLayout(view, params)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to update overlay layout", t)
        }
    }

    private fun currentDisplayRotation(): Int =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

    private fun resolveRotationDegrees(rotation: Int, lockToCamera: Boolean): Float {
        if (!lockToCamera) return 0f
        return when (rotation) {
            Surface.ROTATION_90 -> -90f
            Surface.ROTATION_270 -> 90f
            Surface.ROTATION_180 -> 180f
            else -> 0f
        }
    }

    private fun applyGravityAndOffsets(
        params: WindowManager.LayoutParams,
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset,
        lockToCamera: Boolean,
        rotation: Int,
        density: Float
    ) {
        if (!lockToCamera) {
            val isLandscape = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
            val active = if (isLandscape) landscapeOffset else portraitOffset
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.x = (active.xDp * density).roundToInt()
            params.y = (active.yDp * density).roundToInt()
            return
        }

        when (rotation) {
            Surface.ROTATION_0 -> {
                params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                params.x = (portraitOffset.xDp * density).roundToInt()
                params.y = (portraitOffset.yDp * density).roundToInt()
            }
            Surface.ROTATION_90 -> {
                params.gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                params.x = (portraitOffset.yDp * density).roundToInt()
                params.y = -(portraitOffset.xDp * density).roundToInt()
            }
            Surface.ROTATION_270 -> {
                params.gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                params.x = (portraitOffset.yDp * density).roundToInt()
                params.y = (portraitOffset.xDp * density).roundToInt()
            }
            else -> {
                params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                params.x = -(portraitOffset.xDp * density).roundToInt()
                params.y = (portraitOffset.yDp * density).roundToInt()
            }
        }
    }

    private fun watchAccessibilityUpgrade(
        uiState: StateFlow<IslandUiState>,
        mediaArtwork: StateFlow<Bitmap?>,
        mediaController: MediaTransportController,
        flashlightController: FlashlightControllerContract,
        notificationController: NotificationActionController,
        onExpand: () -> Unit,
        onCollapse: () -> Unit,
        onCycleActivity: (Int) -> Unit,
        onDismissActivity: (ActivityId) -> Unit,
        onGestureAction: (IslandGestureAction, String?) -> Unit,
        onInteraction: () -> Unit,
        onOpenApp: () -> Unit,
        onOpenActiveApp: () -> Unit,
        onTodoToggle: (String) -> Unit = {},
        onTodoQuickAdd: (String) -> Unit = {},
        onOpenShortcutPicker: () -> Unit = {}
    ) {
        accessibilityWatcherJob?.cancel()
        accessibilityWatcherJob = scope.launch {
            AccessibilityOverlayHost.service.collectLatest { accService ->
                val desiredType = if (accService != null) {
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                }
                if (composeView != null && desiredType != activeWindowType) {
                    Log.i(TAG, "Switching overlay window type to $desiredType")
                    detach()
                    attach(
                        uiState = uiState,
                        mediaArtwork = mediaArtwork,
                        mediaController = mediaController,
                        flashlightController = flashlightController,
                        notificationController = notificationController,
                        onExpand = onExpand,
                        onCollapse = onCollapse,
                        onCycleActivity = onCycleActivity,
                        onDismissActivity = onDismissActivity,
                        onGestureAction = onGestureAction,
                        onInteraction = onInteraction,
                        onOpenApp = onOpenApp,
                        onOpenActiveApp = onOpenActiveApp,
                        onTodoToggle = onTodoToggle,
                        onTodoQuickAdd = onTodoQuickAdd,
                        onOpenShortcutPicker = onOpenShortcutPicker
                    )
                }
            }
        }
    }

    private data class WindowVisibilitySpec(
        val shouldHide: Boolean,
        val lockToCamera: Boolean,
        val rotation: Int,
        val showExpandedWindow: Boolean,
        val expandedX: Float,
        val expandedY: Float
    )

    private fun observeWindowSizeChanges(uiState: StateFlow<IslandUiState>) {
        stateCollectorJob?.cancel()
        stateCollectorJob = scope.launch {
            combine(uiState, displayRotation, visualExpandActive) { state, rotation, expandAnimating ->
                val shouldHide = state.isTemporarilyHidden ||
                    state.presentationMode == IslandPresentationMode.HIDDEN
                if (state.presentationMode != IslandPresentationMode.EXPANDED && isImeFocusActive) {
                    setTextInputFocused(false)
                }
                val showExpanded = state.presentationMode == IslandPresentationMode.EXPANDED ||
                    state.isCalibratingExpandedPosition ||
                    expandAnimating
                val isLandscape = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
                val expY = if (isLandscape) {
                    6f
                } else {
                    state.offset.yDp + state.appearanceConfig.compactHeightDp + 10f + state.expandedOffset.yDp
                }
                WindowVisibilitySpec(
                    shouldHide = shouldHide,
                    lockToCamera = state.appearanceConfig.lockToCameraOrientation,
                    rotation = rotation,
                    showExpandedWindow = showExpanded,
                    expandedX = state.expandedOffset.xDp,
                    expandedY = expY
                )
            }
                .distinctUntilChanged()
                .collectLatest { spec ->
                    val view = composeView ?: return@collectLatest
                    val expView = expandedComposeView
                    val expParams = expandedLayoutParams
                    val wm = activeWindowManager
                    if (spec.shouldHide) {
                        view.visibility = View.GONE
                        expView?.visibility = View.GONE
                        return@collectLatest
                    } else if (view.visibility != View.VISIBLE) {
                        view.visibility = View.VISIBLE
                    }
                    lastLockToCameraOrientation = spec.lockToCamera
                    updatePositionAndOrientation(
                        portraitOffset = lastPortraitOffset,
                        landscapeOffset = lastLandscapeOffset,
                        lockToCamera = spec.lockToCamera,
                        rotation = spec.rotation,
                        fullWidthWindow = false
                    )
                    if (expView != null && expParams != null && wm != null) {
                        val density = expView.context.resources.displayMetrics.density.coerceAtLeast(1f)
                        expParams.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        expParams.width = WindowManager.LayoutParams.WRAP_CONTENT
                        expParams.height = WindowManager.LayoutParams.WRAP_CONTENT
                        expParams.x = (spec.expandedX * density).roundToInt()
                        expParams.y = (spec.expandedY * density).roundToInt()
                        expView.visibility = if (spec.showExpandedWindow) View.VISIBLE else View.GONE
                        runCatching { wm.updateViewLayout(expView, expParams) }
                    }
                }
        }
    }

    private fun resolveActiveWidthPx(
        hostContext: Context,
        wm: WindowManager?,
        rotation: Int,
        lockToCamera: Boolean
    ): Int {
        val bounds = wm?.maximumWindowMetrics?.bounds ?: wm?.currentWindowMetrics?.bounds
        val w = bounds?.width() ?: hostContext.resources.displayMetrics.widthPixels
        val h = bounds?.height() ?: hostContext.resources.displayMetrics.heightPixels
        val sideRotated = lockToCamera && (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270)
        return (if (sideRotated) minOf(w, h) else w).coerceAtLeast(320)
    }

    private fun resolveActiveHeightPx(
        hostContext: Context,
        wm: WindowManager?,
        rotation: Int,
        lockToCamera: Boolean
    ): Int {
        val bounds = wm?.maximumWindowMetrics?.bounds ?: wm?.currentWindowMetrics?.bounds
        val w = bounds?.width() ?: hostContext.resources.displayMetrics.widthPixels
        val h = bounds?.height() ?: hostContext.resources.displayMetrics.heightPixels
        val sideRotated = lockToCamera && (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270)
        return (if (sideRotated) maxOf(w, h) else h).coerceAtLeast(320)
    }

    private fun resolveActiveWidthDp(
        hostContext: Context,
        wm: WindowManager?,
        rotation: Int,
        lockToCamera: Boolean
    ): Int {
        val density = hostContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val widthPx = resolveActiveWidthPx(hostContext, wm, rotation, lockToCamera)
        return kotlin.math.ceil((widthPx / density).toDouble()).toInt().coerceAtLeast(320)
    }

    private fun createLayoutParams(
        windowType: Int,
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset,
        lockToCamera: Boolean,
        rotation: Int,
        hostContext: Context
    ): WindowManager.LayoutParams {
        val density = hostContext.resources.displayMetrics.density
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                isFitInsetsIgnoringVisibility = true
            }
            applyGravityAndOffsets(
                this,
                portraitOffset,
                landscapeOffset,
                lockToCamera,
                rotation,
                density
            )
        }
    }

    companion object {
        private const val TAG = "OrbitOverlay"

        /**
         * Reads the hardware [android.view.DisplayCutout] bounding rect from the current window
         * metrics and maps it into calibrated [CameraCutoutConfig] dp values.
         */
        fun detectDisplayCutoutConfig(context: Context): CameraCutoutConfig? {
            val wm = context.getSystemService(WindowManager::class.java) ?: return null
            val metrics = wm.currentWindowMetrics
            val cutout = metrics.windowInsets.displayCutout ?: return null
            val rect = cutout.boundingRects.firstOrNull() ?: return null
            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
            val screenWidthPx = metrics.bounds.width().toFloat()
            val centerXPx = rect.exactCenterX()
            val centerYPx = rect.exactCenterY()
            val diameterDp = (maxOf(rect.width(), rect.height()) / density)
                .roundToInt()
                .coerceIn(CameraCutoutConfig.MIN_DIAMETER_DP, CameraCutoutConfig.MAX_DIAMETER_DP)
            val offsetXDp = (centerXPx - screenWidthPx * 0.5f) / density
            val offsetYDp = (centerYPx / density) - (diameterDp * 0.5f)
            return CameraCutoutConfig(
                enabled = true,
                diameterDp = diameterDp,
                offsetXDp = offsetXDp,
                offsetYDp = offsetYDp
            ).clamped()
        }
    }
}
