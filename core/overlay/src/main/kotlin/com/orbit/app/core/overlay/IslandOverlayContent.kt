package com.orbit.app.core.overlay

import android.content.res.Configuration
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.model.ActivityId
import com.orbit.app.core.model.IslandGestureAction
import com.orbit.app.core.model.IslandPresentationMode
import com.orbit.app.core.model.IslandUiState
import com.orbit.app.core.model.LiveActivity
import com.orbit.app.core.model.SystemAlertType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

internal enum class IslandVisualTarget {
    IDLE,
    CALL,
    NOTIFICATION,
    SCREEN_RECORD,
    MEDIA,
    NAVIGATION,
    CLOCK,
    PROGRESS,
    FLASHLIGHT,
    CHARGING,
    TODO,
    SYSTEM_ALERT
}

internal fun classifyActivity(activity: LiveActivity?): IslandVisualTarget = when {
    activity == null -> IslandVisualTarget.IDLE
    activity.call != null -> IslandVisualTarget.CALL
    activity.systemAlert != null -> IslandVisualTarget.SYSTEM_ALERT
    activity.screenRecord != null -> IslandVisualTarget.SCREEN_RECORD
    activity.charging != null -> IslandVisualTarget.CHARGING
    activity.navigation != null -> IslandVisualTarget.NAVIGATION
    activity.clock != null -> IslandVisualTarget.CLOCK
    activity.progress != null -> IslandVisualTarget.PROGRESS
    activity.notification != null -> IslandVisualTarget.NOTIFICATION
    activity.media != null -> IslandVisualTarget.MEDIA
    activity.flashlight != null -> IslandVisualTarget.FLASHLIGHT
    activity.todo != null -> IslandVisualTarget.TODO
    else -> IslandVisualTarget.IDLE
}

/**
 * Floating pure OLED black Live Activities overlay supporting:
 * - Circular Camera Cutout masking & calibration reticle
 * - 8-dot star idle emblem + Dual Islands (Left/Right with centered cutout alignment)
 * - Simultaneous stacked expanded view with swipe-to-dismiss & App Shortcuts
 */
@Composable
fun IslandOverlayContent(
    uiState: IslandUiState,
    mediaArtwork: Bitmap?,
    expandedWidthDp: Int,
    maxCompactWidthDp: Int,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onCycleActivity: (Int) -> Unit,
    onGestureAction: (IslandGestureAction, String?) -> Unit,
    onInteraction: () -> Unit,
    onOpenApp: () -> Unit,
    onLaunchShortcut: (String) -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onFlashlightToggle: () -> Unit,
    onFlashlightBrightnessChange: (Int) -> Unit,
    onFlashlightTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissActivity: (ActivityId) -> Unit = {},
    onNotificationOpen: (String) -> Unit = {},
    onNotificationAction: (String, String, String?) -> Unit = { _, _, _ -> },
    onCopyOtp: (String) -> Unit = {},
    onTextInputFocusChanged: (Boolean) -> Unit = {},
    onOpenBatterySettings: () -> Unit = {},
    onTodoToggle: (String) -> Unit = {},
    onTodoQuickAdd: (String) -> Unit = {},
    onOpenShortcutPicker: () -> Unit = {},
    onVisualExpandActiveChanged: (Boolean) -> Unit = {},
    maxScreenHeightDp: Int = 800,
    isLandscape: Boolean = false,
    showCompactPill: Boolean = true,
    showExpandedCard: Boolean = true,
    fillContainer: Boolean = false,
    isLiveOverlay: Boolean = false,
    showCameraCalibrationRing: Boolean = false
) {
    if (uiState.presentationMode == IslandPresentationMode.HIDDEN) {
        LaunchedEffect(Unit) { onVisualExpandActiveChanged(false) }
        return
    }

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val coroutineScope = rememberCoroutineScope()

    val config = uiState.appearanceConfig
    val cameraCutout = uiState.cameraCutout
    val gestures = uiState.gestures
    val widthScale = config.widthPercent / 100f

    val activeList = uiState.activeActivities
    val primary = if (uiState.isBlankMode) null else (uiState.primaryActivity ?: activeList.firstOrNull())
    val secondary = when {
        uiState.isBlankMode -> activeList.firstOrNull()
        config.dualSplitEnabled -> uiState.secondaryActivity ?: activeList.getOrNull(1)
        else -> null
    }
    val activeKind = classifyActivity(primary)

    val shortcuts = uiState.petShortcuts
    val isMicRecording = activeKind == IslandVisualTarget.SCREEN_RECORD &&
        primary?.screenRecord?.isMicRecording == true
    val isSoundSystemAlert = activeKind == IslandVisualTarget.SYSTEM_ALERT &&
        (primary?.systemAlert?.eventType == SystemAlertType.RINGER_MODE ||
            primary?.systemAlert?.eventType == SystemAlertType.DO_NOT_DISTURB)
    val isPomodoro = primary?.id?.value == "pomodoro:timer"
    val canExpand = !uiState.isKeyguardLocked &&
        !isMicRecording &&
        !isPomodoro &&
        activeKind != IslandVisualTarget.TODO &&
        activeKind != IslandVisualTarget.PROGRESS &&
        (activeKind != IslandVisualTarget.SYSTEM_ALERT || isSoundSystemAlert)
    val isExpanded = uiState.presentationMode == IslandPresentationMode.EXPANDED && canExpand

    var starExcited by remember { mutableStateOf(false) }
    var swipeDirection by remember { mutableIntStateOf(1) }
    var arrowInteractionTick by remember { mutableIntStateOf(0) }
    var arrowsVisible by remember { mutableStateOf(false) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
    var lastTapUpTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapActionTimeMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(starExcited) {
        if (starExcited) {
            delay(1600L)
            starExcited = false
        }
    }

    LaunchedEffect(activeList.size, primary?.id) {
        if (activeList.isNotEmpty()) {
            arrowInteractionTick++
        } else {
            arrowsVisible = false
        }
    }

    LaunchedEffect(arrowInteractionTick, activeList.size) {
        if (activeList.isNotEmpty()) {
            arrowsVisible = true
            delay(3000L)
            arrowsVisible = false
        } else {
            arrowsVisible = false
        }
    }

    val reducedMotion = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val morphDurationMs = if (reducedMotion) 40 else if (isExpanded) 320 else 260

    val cameraAllowanceDp = if (cameraCutout.enabled) cameraCutout.diameterDp + 10 else 0
    val compactBaseWidth = when (activeKind) {
        IslandVisualTarget.IDLE -> 90f + cameraAllowanceDp
        IslandVisualTarget.CALL -> 168f + cameraAllowanceDp
        IslandVisualTarget.NOTIFICATION -> if (primary?.notification?.otpCode != null) {
            174f + cameraAllowanceDp
        } else {
            154f + cameraAllowanceDp
        }
        IslandVisualTarget.SCREEN_RECORD -> 148f + cameraAllowanceDp
        IslandVisualTarget.MEDIA -> 136f + cameraAllowanceDp
        IslandVisualTarget.NAVIGATION -> 156f + cameraAllowanceDp
        IslandVisualTarget.CLOCK -> 158f + cameraAllowanceDp
        IslandVisualTarget.PROGRESS -> 132f + cameraAllowanceDp
        IslandVisualTarget.FLASHLIGHT -> 132f + cameraAllowanceDp
        IslandVisualTarget.CHARGING -> 140f + cameraAllowanceDp
        IslandVisualTarget.TODO -> 144f + cameraAllowanceDp
        IslandVisualTarget.SYSTEM_ALERT -> 96f + cameraAllowanceDp
    }
    val idleCompactWidth = ((90f + cameraAllowanceDp) * widthScale)
        .coerceIn(92f, maxCompactWidthDp.toFloat())
        .dp
    val cutoutGapDp = if (cameraCutout.enabled) (cameraCutout.diameterDp + 6).dp else 4.dp
    val fixedLeftSectionDp = ((idleCompactWidth - cutoutGapDp) / 2f).coerceAtLeast(24.dp)
    val compactTargetWidth = (compactBaseWidth * widthScale)
        .coerceIn(92f, maxCompactWidthDp.toFloat())
        .dp
    val compactTargetHeight = if (cameraCutout.enabled) {
        maxOf(config.compactHeightDp, cameraCutout.diameterDp + 4).toFloat().dp
    } else {
        config.compactHeightDp.toFloat().dp
    }

    val animatedCompactWidth by animateDpAsState(
        targetValue = compactTargetWidth,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 30)
        } else {
            spring(dampingRatio = 0.86f, stiffness = 400f)
        },
        label = "compactWidth"
    )
    val animatedCompactHeight by animateDpAsState(
        targetValue = compactTargetHeight,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 30)
        } else {
            spring(dampingRatio = 0.86f, stiffness = 400f)
        },
        label = "compactHeight"
    )

    val expandedContentTopPadding = 16.dp

    val rawCardHeight = when (activeKind) {
        IslandVisualTarget.IDLE -> 138.dp
        IslandVisualTarget.MEDIA -> config.expandedHeightDp.dp
        IslandVisualTarget.CALL -> 130.dp
        IslandVisualTarget.NAVIGATION -> 132.dp
        IslandVisualTarget.CHARGING -> 150.dp
        IslandVisualTarget.CLOCK -> 124.dp
        IslandVisualTarget.PROGRESS -> 128.dp
        IslandVisualTarget.SYSTEM_ALERT -> 118.dp
        IslandVisualTarget.NOTIFICATION -> config.expandedHeightDp.coerceIn(136, 176).dp
        IslandVisualTarget.FLASHLIGHT -> (if (primary?.flashlight?.supportsBrightness == true) 140 else 112).dp
        IslandVisualTarget.TODO -> config.expandedHeightDp.coerceIn(168, 224).dp
        IslandVisualTarget.SCREEN_RECORD -> (if (primary?.screenRecord?.isMicRecording == true) 168 else 124).dp
    }
    val singleCardHeight = if (isLandscape) {
        rawCardHeight.coerceAtMost((maxScreenHeightDp - 44).coerceIn(112, 168).dp)
    } else {
        rawCardHeight
    }

    val expandProgress = remember { Animatable(if (isExpanded) 1f else 0f) }

    LaunchedEffect(isExpanded) {
        val target = if (isExpanded) 1f else 0f
        expandProgress.animateTo(
            targetValue = target,
            animationSpec = if (reducedMotion) {
                tween(durationMillis = 40)
            } else {
                tween(durationMillis = 220)
            }
        )
    }

    val visualExpandActive = isExpanded
    LaunchedEffect(visualExpandActive) {
        onVisualExpandActiveChanged(visualExpandActive)
    }

    var verticalRubberY by remember { mutableFloatStateOf(0f) }
    var horizontalNudgeX by remember { mutableFloatStateOf(0f) }
    val animatedVerticalRubberY by animateFloatAsState(
        targetValue = verticalRubberY,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "verticalRubberY"
    )
    val animatedHorizontalNudgeX by animateFloatAsState(
        targetValue = horizontalNudgeX,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "horizontalNudgeX"
    )

    val compactCorner = (compactTargetHeight / 2f).coerceAtLeast(15.dp)
    val pillShape = RoundedCornerShape(compactCorner)
    val cardShape = RoundedCornerShape(28.dp)

    val isChargingFull = activeKind == IslandVisualTarget.CHARGING &&
        (primary?.charging?.batteryPercent ?: 0) >= 100
    val isCalibratingPos = uiState.isCalibratingPosition
    val hasWhiteBorder = isCalibratingPos || isChargingFull
    val borderWidth = when {
        isCalibratingPos -> 2.dp
        hasWhiteBorder -> 1.2.dp
        else -> 1.dp
    }
    val pillBorderColor = when {
        hasWhiteBorder -> Color.White
        activeKind == IslandVisualTarget.CALL -> OrbitColors.Mint.copy(alpha = 0.12f)
        activeKind == IslandVisualTarget.SCREEN_RECORD -> OrbitColors.Coral.copy(alpha = 0.12f)
        else -> Color(0x0FFFFFFF)
    }

    fun performFeedback(event: IslandFeedbackEvent = IslandFeedbackEvent.EVENT_SWITCH) {
        IslandFeedbackManager.trigger(
            context = context,
            event = event,
            hapticEnabled = true,
            soundEnabled = true,
            composeHaptics = haptics
        )
    }

    fun toggleMediaOrFlashlight() {
        when (activeKind) {
            IslandVisualTarget.FLASHLIGHT -> onFlashlightToggle()
            IslandVisualTarget.MEDIA -> onMediaPlayPause()
            else -> Unit
        }
    }

    fun triggerExpandOrCollapse() {
        if (!canExpand) return
        if (isExpanded) {
            performFeedback(IslandFeedbackEvent.COLLAPSE)
            onCollapse()
        } else {
            performFeedback(IslandFeedbackEvent.EXPAND)
            onExpand()
        }
    }

    fun handleSingleTap() {
        // Single click only triggers for items that support both single & double click (Media & Flashlight).
        when (activeKind) {
            IslandVisualTarget.MEDIA -> {
                performFeedback(IslandFeedbackEvent.EVENT_SWITCH)
                onMediaPlayPause()
            }
            IslandVisualTarget.FLASHLIGHT -> {
                performFeedback(IslandFeedbackEvent.EVENT_SWITCH)
                onFlashlightToggle()
            }
            else -> Unit
        }
    }

    fun handleDoubleTap() {
        // Double click expands/collapses for all items (including Night Sky, Call, Battery, Maps, Media, Flashlight).
        triggerExpandOrCollapse()
    }

    fun handleLongPress() {
        // Hold always opens the active item (Battery for charging, Orbit app for Night Sky, or the active app).
        performFeedback(IslandFeedbackEvent.EXPAND)
        onGestureAction(IslandGestureAction.OPEN_ACTIVE_APP, null)
    }

    val rootModifier = when {
        fillContainer -> modifier.fillMaxSize().padding(top = 4.dp)
        isLiveOverlay -> modifier.wrapContentSize(Alignment.TopCenter).padding(top = 4.dp)
        else -> modifier
    }

    val latestIsExpanded by rememberUpdatedState(isExpanded)
    val latestIsLandscape by rememberUpdatedState(isLandscape)
    val latestCanExpand by rememberUpdatedState(canExpand)
    val latestActiveKind by rememberUpdatedState(activeKind)
    val latestActiveList by rememberUpdatedState(activeList)
    val latestGestures by rememberUpdatedState(gestures)

    val gestureModifier = Modifier.pointerInput(Unit) {
        val slopPx = (viewConfig.touchSlop * 0.9f).coerceAtLeast(with(density) { 14.dp.toPx() })
        val tapSlopPx = with(density) { 14.dp.toPx() }
        val collapseThresholdPx = with(density) { 16.dp.toPx() }
        val flickDyPx = with(density) { 2.5.dp.toPx() }
        val expandThresholdPx = with(density) { 16.dp.toPx() }
        val horizontalSwipePx = with(density) { 16.dp.toPx() }
        val maxRubberPx = with(density) { 10.dp.toPx() }
        val minValidTapMs = 8L
        val longPressMs = 460L
        val doubleTapWindowMs = 180L

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onInteraction()
            arrowInteractionTick++

            val downTimeMs = down.uptimeMillis
            val downPos = down.position
            var totalDx = 0f
            var totalDy = 0f
            var maxTravelPx = 0f
            var lastStepDy = 0f
            var lockMode = 0 // 0=undecided, 1=vertical, 2=horizontal
            var longPressTriggered = false

            val longPressJob = coroutineScope.launch {
                delay(longPressMs)
                if (lockMode == 0 && maxTravelPx <= tapSlopPx) {
                    longPressTriggered = true
                    handleLongPress()
                }
            }

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                val delta = change.position - change.previousPosition
                lastStepDy = delta.y
                totalDx += delta.x
                totalDy += delta.y
                val distFromDown = hypot(
                    (change.position.x - downPos.x).toDouble(),
                    (change.position.y - downPos.y).toDouble()
                ).toFloat()
                if (distFromDown > maxTravelPx) maxTravelPx = distFromDown

                if (!change.pressed) {
                    longPressJob.cancel()
                    val pressDurationMs = (change.uptimeMillis - downTimeMs).coerceAtLeast(0L)
                    val expNow = latestIsExpanded
                    val landNow = latestIsLandscape
                    val canExpNow = latestCanExpand
                    val quickHorizontalFlick = lockMode == 0 &&
                        ((!expNow && abs(totalDx) >= horizontalSwipePx) || (expNow && landNow && abs(totalDx) >= horizontalSwipePx)) &&
                        abs(totalDx) > abs(totalDy)

                    if (lockMode == 2 || quickHorizontalFlick) {
                        change.consume()
                        if (expNow && landNow && abs(totalDx) >= horizontalSwipePx) {
                            performFeedback(IslandFeedbackEvent.COLLAPSE)
                            onCollapse()
                        } else if (!expNow && abs(totalDx) >= horizontalSwipePx) {
                            performFeedback(IslandFeedbackEvent.EVENT_SWITCH)
                            val deltaDir = if (totalDx > 0f) 1 else -1
                            if (latestActiveList.isNotEmpty()) {
                                swipeDirection = if (totalDx > 0f) -1 else 1
                                onCycleActivity(deltaDir)
                            } else {
                                starExcited = true
                            }
                        }
                        horizontalNudgeX = 0f
                    } else if (lockMode == 1) {
                        change.consume()
                        val quickUpFlick = expNow && !landNow && totalDy < -6f && lastStepDy < -flickDyPx
                        if (expNow && !landNow && (totalDy < -collapseThresholdPx || quickUpFlick)) {
                            performFeedback(IslandFeedbackEvent.COLLAPSE)
                            onCollapse()
                        } else if (!expNow && canExpNow && totalDy > expandThresholdPx) {
                            performFeedback(IslandFeedbackEvent.EXPAND)
                            onExpand()
                        }
                        verticalRubberY = 0f
                    } else if (!longPressTriggered && lockMode == 0) {
                        // Strict tap validation (no accidental palm/edge brushes)
                        val isStrictTap = maxTravelPx <= tapSlopPx &&
                            pressDurationMs in minValidTapMs until longPressMs
                        if (isStrictTap) {
                            if (expNow) {
                                // When expanded, tapping the pill or drawer closes it simply without reopening
                                pendingSingleTapJob?.cancel()
                                pendingSingleTapJob = null
                                lastTapActionTimeMs = System.currentTimeMillis()
                                performFeedback(IslandFeedbackEvent.COLLAPSE)
                                onCollapse()
                            } else {
                                val now = System.currentTimeMillis()
                                val hasSingleClickAction = latestActiveKind == IslandVisualTarget.MEDIA ||
                                    latestActiveKind == IslandVisualTarget.FLASHLIGHT
                                if (pendingSingleTapJob?.isActive == true &&
                                    (now - lastTapUpTimeMs) <= doubleTapWindowMs
                                ) {
                                    pendingSingleTapJob?.cancel()
                                    pendingSingleTapJob = null
                                    lastTapUpTimeMs = 0L
                                    lastTapActionTimeMs = now
                                    handleDoubleTap()
                                } else {
                                    lastTapUpTimeMs = now
                                    pendingSingleTapJob?.cancel()
                                    pendingSingleTapJob = coroutineScope.launch {
                                        delay(doubleTapWindowMs)
                                        if (hasSingleClickAction) {
                                            lastTapActionTimeMs = System.currentTimeMillis()
                                            handleSingleTap()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    break
                }

                if (lockMode == 0) {
                    val absX = abs(totalDx)
                    val absY = abs(totalDy)
                    // Compact pill: left or right swipe cycles events. Expanded card: horizontal in landscape, up in portrait.
                    val allowHoriz = !latestIsExpanded || latestIsLandscape
                    val allowVert = (latestIsExpanded && !latestIsLandscape && totalDy < 0f) || (!latestIsExpanded && latestCanExpand && totalDy > 0f)
                    if (allowHoriz && absX > slopPx && absX >= absY) {
                        lockMode = 2
                        longPressJob.cancel()
                    } else if (allowVert && absY > slopPx && absY > absX * 1.15f) {
                        lockMode = 1
                        longPressJob.cancel()
                    }
                }

                if (lockMode == 1) {
                    change.consume()
                    verticalRubberY = (totalDy * 0.28f).coerceIn(-maxRubberPx, maxRubberPx * 0.45f)
                } else if (lockMode == 2) {
                    change.consume()
                    horizontalNudgeX = if (latestIsExpanded) {
                        (totalDx * 0.35f).coerceIn(-maxRubberPx * 2f, maxRubberPx * 2f)
                    } else {
                        (totalDx * 0.30f).coerceIn(-maxRubberPx, maxRubberPx)
                    }
                }
            }
        }
    }

    val expandedSwipeModifier = Modifier.pointerInput(Unit) {
        val slopPx = (viewConfig.touchSlop * 0.75f).coerceAtLeast(with(density) { 10.dp.toPx() })
        val collapseThresholdPx = with(density) { 16.dp.toPx() }
        val flickDyPx = with(density) { 2.5.dp.toPx() }
        val horizontalSwipePx = with(density) { 18.dp.toPx() }
        val maxRubberPx = with(density) { 10.dp.toPx() }

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onInteraction()
            var totalDx = 0f
            var totalDy = 0f
            var lastStepDy = 0f
            var lockMode = 0 // 0=undecided, 1=vertical (portrait up), 2=horizontal (landscape L/R)

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val delta = change.position - change.previousPosition
                lastStepDy = delta.y
                totalDx += delta.x
                totalDy += delta.y

                if (!change.pressed) {
                    val landNow = latestIsLandscape
                    if (lockMode == 2 && landNow && abs(totalDx) >= horizontalSwipePx) {
                        change.consume()
                        performFeedback(IslandFeedbackEvent.COLLAPSE)
                        onCollapse()
                    } else if (lockMode == 1 && !landNow) {
                        change.consume()
                        val quickUpFlick = totalDy < -6f && lastStepDy < -flickDyPx
                        if (totalDy < -collapseThresholdPx || quickUpFlick) {
                            performFeedback(IslandFeedbackEvent.COLLAPSE)
                            onCollapse()
                        }
                    }
                        horizontalNudgeX = 0f
                        verticalRubberY = 0f
                    break
                }

                if (lockMode == 0) {
                    val absX = abs(totalDx)
                    val absY = abs(totalDy)
                    if (latestIsLandscape && absX > slopPx && absX >= absY) {
                        lockMode = 2
                    } else if (!latestIsLandscape && totalDy < 0f && absY > slopPx && absY > absX * 1.15f) {
                        lockMode = 1
                    }
                }

                if (lockMode == 1) {
                    change.consume()
                    verticalRubberY = (totalDy * 0.28f).coerceIn(-maxRubberPx, 0f)
                } else if (lockMode == 2) {
                    change.consume()
                    horizontalNudgeX = (totalDx * 0.35f).coerceIn(-maxRubberPx * 2f, maxRubberPx * 2f)
                }
            }
        }
    }

    Box(
        modifier = rootModifier,
        contentAlignment = Alignment.TopCenter
    ) {
        val outerContainerColor = OrbitColors.IslandSurface

        val chargingAccentArc = if (activeKind == IslandVisualTarget.CHARGING) {
            primary?.charging
        } else null

        val earAlpha by animateFloatAsState(
            targetValue = if (arrowsVisible && activeList.isNotEmpty()) 1f else 0f,
            animationSpec = tween(durationMillis = 200),
            label = "earAlpha"
        )
        val earSlotWidth = 10.dp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Static, centered compact pill + left ear wave (never moves or hides on expand)
            if (showCompactPill) {
                val asymmetricRightShiftPx = with(density) {
                    (((animatedCompactWidth - idleCompactWidth).coerceAtLeast(0.dp)) / 2f).roundToPx()
                }
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = earSlotWidth, height = animatedCompactHeight)
                            .offset {
                                IntOffset(
                                    x = animatedHorizontalNudgeX.roundToInt() + asymmetricRightShiftPx,
                                    y = animatedVerticalRubberY.roundToInt()
                                )
                            }
                            .graphicsLayer { alpha = earAlpha },
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (earAlpha > 0.02f) {
                            SamsungLeftEarWave(
                                pillHeight = animatedCompactHeight,
                                onClick = {
                                    onInteraction()
                                    arrowInteractionTick++
                                    performFeedback(IslandFeedbackEvent.EVENT_SWITCH)
                                    swipeDirection = -1
                                    onCycleActivity(1)
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = animatedHorizontalNudgeX.roundToInt() + asymmetricRightShiftPx,
                                    y = animatedVerticalRubberY.roundToInt()
                                )
                            }
                            .size(width = animatedCompactWidth, height = animatedCompactHeight)
                            .clip(pillShape)
                            .background(outerContainerColor)
                            .border(borderWidth, pillBorderColor, pillShape)
                            .then(gestureModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        chargingAccentArc?.let { charging ->
                            CompactChargingPerimeterArc(
                                percent = charging.batteryPercent,
                                alpha = 1f,
                                cornerRadius = compactCorner
                            )
                        }

                        CompactActivityRouter(
                            kind = activeKind,
                            activity = primary,
                            mediaArtwork = mediaArtwork,
                            cameraCutout = cameraCutout,
                            petExcited = starExcited,
                            isKeyguardLocked = uiState.isKeyguardLocked,
                            isIdleLogoHidden = uiState.isIdleLogoHidden,
                            slideDirection = swipeDirection,
                            fixedLeftSectionWidth = fixedLeftSectionDp
                        )
                    }

                    // Symmetric invisible right spacer so the pill stays dead-center in WRAP_CONTENT mode
                    Box(modifier = Modifier.size(width = earSlotWidth, height = animatedCompactHeight))
                }
            }

            // 2. Separate pop-down expanded card (pure GPU scale+fade on enter, instant close on exit)
            if (showExpandedCard) {
                AnimatedVisibility(
                    visible = isExpanded && canExpand,
                    enter = fadeIn(tween(160)) + scaleIn(
                        initialScale = 0.92f,
                        transformOrigin = TransformOrigin(0.5f, 0f),
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f)
                    ),
                    exit = ExitTransition.None
                ) {
                    val cardDropGap = if (!showCompactPill || isLandscape) 0.dp else 8.dp
                    Box(
                        modifier = Modifier
                            .padding(top = cardDropGap)
                            .offset {
                                IntOffset(
                                    x = (if (showCompactPill) with(density) { uiState.expandedOffset.xDp.dp.roundToPx() } else 0) +
                                        animatedHorizontalNudgeX.roundToInt(),
                                    y = animatedVerticalRubberY.roundToInt()
                                )
                            }
                            .size(width = expandedWidthDp.dp, height = singleCardHeight)
                            .clip(cardShape)
                            .background(outerContainerColor)
                            .border(1.dp, Color(0x22FFFFFF), cardShape)
                            .then(expandedSwipeModifier),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (primary == null) {
                            ExpandedShortcutsBody(
                                shortcutPackages = shortcuts,
                                topPadding = expandedContentTopPadding,
                                onLaunchShortcut = onLaunchShortcut,
                                onCollapse = onCollapse,
                                onOpenShortcutPicker = onOpenShortcutPicker
                            )
                        } else {
                            AnimatedContent(
                                targetState = primary,
                                contentKey = { it.id },
                                transitionSpec = {
                                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220))) togetherWith
                                        (fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160)))
                                },
                                label = "expandedEventSwitch"
                            ) { targetActivity ->
                                ExpandedSingleActivityRouter(
                                    activity = targetActivity,
                                    mediaArtwork = mediaArtwork,
                                    topPadding = expandedContentTopPadding,
                                    isStackedCard = false,
                                    onCollapse = onCollapse,
                                    onOpenApp = onOpenApp,
                                    onInteraction = onInteraction,
                                    onDismissActivity = onDismissActivity,
                                    onMediaPrev = onMediaPrev,
                                    onMediaPlayPause = onMediaPlayPause,
                                    onMediaNext = onMediaNext,
                                    onMediaSeek = onMediaSeek,
                                    onFlashlightToggle = onFlashlightToggle,
                                    onFlashlightBrightnessChange = onFlashlightBrightnessChange,
                                    onFlashlightTurnOff = onFlashlightTurnOff,
                                    onNotificationOpen = onNotificationOpen,
                                    onNotificationAction = onNotificationAction,
                                    onCopyOtp = onCopyOtp,
                                    onTextInputFocusChanged = onTextInputFocusChanged,
                                    onOpenBatterySettings = onOpenBatterySettings,
                                    onTodoToggle = { todoId, becameDone ->
                                        if (becameDone) {
                                            performFeedback(IslandFeedbackEvent.TODO_COMPLETE)
                                        } else {
                                            performFeedback(IslandFeedbackEvent.EVENT_SWITCH)
                                        }
                                        onTodoToggle(todoId)
                                    },
                                    onTodoQuickAdd = { title ->
                                        performFeedback(IslandFeedbackEvent.EVENT_SWITCH)
                                        onTodoQuickAdd(title)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isCalibratingExpandedPosition && !isExpanded) {
            val previewGuideTop = (compactTargetHeight + uiState.expandedOffset.yDp.dp).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = previewGuideTop)
                    .offset(x = uiState.expandedOffset.xDp.dp)
                    .size(width = expandedWidthDp.dp, height = singleCardHeight)
                    .clip(RoundedCornerShape(34.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(2.dp, Color.White, RoundedCornerShape(34.dp))
            )
        }

        if (showCompactPill && cameraCutout.enabled) {
            val cameraOffsetX = (cameraCutout.offsetXDp - uiState.offset.xDp).dp
            val cameraLocalCenterY = if (isLiveOverlay || fillContainer) {
                (cameraCutout.offsetYDp - uiState.offset.yDp).coerceAtLeast(0f).dp
            } else {
                (compactTargetHeight * 0.5f) - (cameraCutout.diameterDp.dp * 0.5f)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(
                        x = cameraOffsetX + animatedHorizontalNudgeX.roundToInt().dp,
                        y = cameraLocalCenterY + animatedVerticalRubberY.roundToInt().dp
                    )
                    .size(cameraCutout.diameterDp.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
            )
        }

        if (showCompactPill && cameraCutout.enabled && showCameraCalibrationRing) {
            val cameraOffsetX = (cameraCutout.offsetXDp - uiState.offset.xDp).dp
            val cameraLocalCenterY = if (isLiveOverlay || fillContainer) {
                (cameraCutout.offsetYDp - uiState.offset.yDp).coerceAtLeast(0f).dp
            } else {
                (compactTargetHeight * 0.5f) - (cameraCutout.diameterDp.dp * 0.5f)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(
                        x = cameraOffsetX + animatedHorizontalNudgeX.roundToInt().dp,
                        y = cameraLocalCenterY
                    )
                    .size(cameraCutout.diameterDp.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .border(2.dp, Color.White, CircleShape)
                    .padding(2.dp)
                    .border(1.5.dp, OrbitColors.Honey, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}

/**
 * Samsung-style curved bracket ear "(" hugging the left edge of the compact pill.
 * Tapping cycles forward through the active activity stack in a left-to-right motion.
 */
@Composable
private fun SamsungLeftEarWave(
    pillHeight: Dp,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val isDarkSystem = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val waveColor = if (isDarkSystem) Color(0xE6FFFFFF) else Color(0xE6000000)

    Box(
        modifier = Modifier
            .size(width = 10.dp, height = pillHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        Canvas(
            modifier = Modifier
                .padding(end = 0.8.dp)
                .size(width = 7.dp, height = (pillHeight * 0.68f).coerceIn(16.dp, 24.dp))
        ) {
            val strokePx = 1.6.dp.toPx()
            val arcRectWidth = size.width * 1.45f
            val arcRectLeft = strokePx * 0.5f
            drawArc(
                color = waveColor,
                startAngle = 130f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(arcRectLeft, strokePx * 0.5f),
                size = Size(arcRectWidth, size.height - strokePx),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}
