package com.orbit.app.ui

import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Shortcut
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.orbit.app.R
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.designsystem.OrbitSpacing
import com.orbit.app.core.designsystem.OrbitTheme
import com.orbit.app.core.designsystem.RulerTickSlider
import com.orbit.app.core.designsystem.WavySlider
import com.orbit.app.core.model.ActivityId
import com.orbit.app.core.model.ActivityPriority
import com.orbit.app.core.model.ActivitySource
import com.orbit.app.core.model.CallActivityPayload
import com.orbit.app.core.model.ChargingActivityPayload
import com.orbit.app.core.model.ChargingDisplayMode
import com.orbit.app.core.model.EventTogglesConfig
import com.orbit.app.core.model.IslandAppearanceConfig
import com.orbit.app.core.model.IslandPresentationMode
import com.orbit.app.core.model.IslandUiState
import com.orbit.app.core.model.LiveActivity
import com.orbit.app.core.model.MediaActivityPayload
import com.orbit.app.core.model.NavigationActivityPayload
import com.orbit.app.core.model.NavigationManeuver
import com.orbit.app.core.model.NotificationActionSpec
import com.orbit.app.core.model.OrbitQuickAction
import com.orbit.app.core.model.OverlayServiceStatus
import com.orbit.app.core.model.SystemAlertType
import com.orbit.app.core.overlay.CachedShortcutApp
import com.orbit.app.core.overlay.ChargingBoltGlyph
import com.orbit.app.core.overlay.FlashlightGlyph
import com.orbit.app.core.overlay.IslandOverlayContent
import com.orbit.app.core.overlay.SystemEventIcon
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class PreviewCategory(val label: String) {
    DEFAULT("Night Sky"),
    MEDIA("Media"),
    MAPS("Navigation"),
    CHARGING("Battery")
}

@Composable
fun EventsScreen(
    state: HomeUiState,
    installedApps: List<CachedShortcutApp> = emptyList(),
    openShortcutPickerSignal: Int = 0,
    openShortcutsDrawerSignal: Int = 0,
    onToggleOverlay: (Boolean) -> Unit,
    onToggleFlashlight: () -> Unit,
    onFlashlightBrightnessChange: (Int) -> Unit,
    onChargingDisplayModeChange: (ChargingDisplayMode) -> Unit = {},
    onEventTogglesChange: (EventTogglesConfig) -> Unit,
    onMovePriority: (ActivitySource, Int) -> Unit = { _, _ -> },
    onResetPriority: () -> Unit = {},
    onNotificationAllowlistModeChange: (Boolean) -> Unit = {},
    onToggleFilteredNotificationPackage: (String) -> Unit = {},
    onTogglePetShortcut: (String) -> Unit = {},
    onClearPetShortcuts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val canEnableOverlay = state.permissions.isCoreReady
    val isOverlayOn = state.islandState.serviceStatus == OverlayServiceStatus.RUNNING
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = if (isDark) Color.Black else Color(0xFFF6F7F9)
    val cardBg = if (isDark) Color(0xFF0E1015) else Color.White
    val nestedCardBg = if (isDark) Color(0xFF0B0D11) else Color(0xFFF8F9FB)
    val cardBorder = if (isDark) Color(0xFF20242E) else Color(0xFFE6E9EF)
    val dividerColor = if (isDark) Color(0xFF171A21) else Color(0xFFECEFF4)
    val subDividerColor = if (isDark) Color(0xFF1C2029) else Color(0xFFECEFF4)
    val chipBg = if (isDark) Color(0xFF171A21) else Color(0xFFF1F3F7)
    val chipBorder = if (isDark) Color(0xFF262A36) else Color(0xFFE2E6EE)
    val titleColor = if (isDark) Color.White else Color(0xFF14161B)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)

    var selectedPreview by rememberSaveable { mutableStateOf(PreviewCategory.DEFAULT) }
    var previewExpanded by rememberSaveable { mutableStateOf(false) }

    // Accordion drawers: all collapsed by default, opening one collapses siblings.
    var openHomeSection by rememberSaveable { mutableStateOf<String?>(null) }
    var openActivitySection by rememberSaveable { mutableStateOf<String?>(null) }
    var showNotifAppFilterDialog by remember { mutableStateOf(false) }
    var showShortcutPickerDialog by remember { mutableStateOf(false) }
    var showQuickActionsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openShortcutPickerSignal) {
        if (openShortcutPickerSignal > 0) {
            openHomeSection = "shortcuts"
            showShortcutPickerDialog = true
        }
    }
    LaunchedEffect(openShortcutsDrawerSignal) {
        if (openShortcutsDrawerSignal > 0) {
            openHomeSection = "shortcuts"
        }
    }

    val t = state.eventToggles
    val canPreviewExpand = true
    val previewUiState = remember(selectedPreview, previewExpanded, state) {
        buildPreviewState(
            category = selectedPreview,
            expanded = previewExpanded,
            baseState = state
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OrbitSpacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: Pro Orbit wordmark + inline Green/Red power toggle on right
        val powerAccent = if (isOverlayOn && canEnableOverlay) OrbitColors.Mint else Color(0xFFEF4444)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrbitWordmark(modifier = Modifier.testTag("home_title_text"))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isOverlayOn && canEnableOverlay) {
                            if (isDark) Color(0xFF0B2218) else Color(0xFFE4FBF0)
                        } else {
                            if (isDark) Color(0xFF230E11) else Color(0xFFFEE8EA)
                        }
                    )
                    .border(
                        width = 1.6.dp,
                        color = if (canEnableOverlay) powerAccent else powerAccent.copy(alpha = 0.42f),
                        shape = CircleShape
                    )
                    .clickable(
                        enabled = canEnableOverlay,
                        role = Role.Switch
                    ) { onToggleOverlay(!isOverlayOn) }
                    .testTag("overlay_toggle_switch"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = when {
                        !canEnableOverlay -> "Setup required"
                        isOverlayOn -> "Turn off Orbit"
                        else -> "Turn on Orbit"
                    },
                    tint = if (canEnableOverlay) powerAccent else powerAccent.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Simple high-contrast Preview Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedColor,
                        fontWeight = FontWeight.SemiBold
                    )

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (previewExpanded) OrbitColors.Honey.copy(alpha = 0.16f) else chipBg)
                            .border(
                                1.dp,
                                if (previewExpanded) OrbitColors.Honey.copy(alpha = 0.45f) else chipBorder,
                                CircleShape
                            )
                            .clickable(role = Role.Button) { previewExpanded = !previewExpanded }
                            .testTag("preview_expand_toggle_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (previewExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                            contentDescription = if (previewExpanded) "Collapse preview" else "Expand preview",
                            tint = if (previewExpanded) OrbitColors.Honey else titleColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                val density = LocalDensity.current.density
                val context = LocalContext.current
                val fallbackScreenDp = LocalConfiguration.current.screenWidthDp
                val capturedExpandedWidthPx = remember(context, density, fallbackScreenDp) {
                    val wm = context.getSystemService(WindowManager::class.java)
                    val px = wm?.maximumWindowMetrics?.bounds?.width()
                        ?: (fallbackScreenDp * density).roundToInt()
                    minOf(px, 1024).coerceAtLeast((IslandAppearanceConfig.MIN_EXPANDED_WIDTH_DP * density).roundToInt())
                }
                val isPreviewExpanded = previewExpanded && canPreviewExpand
                OrbitTheme(darkTheme = true) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(tween(durationMillis = 240, easing = FastOutSlowInEasing))
                            .padding(vertical = 4.dp),
                        contentAlignment = if (isPreviewExpanded) Alignment.TopCenter else Alignment.Center
                    ) {
                        val stageMaxWidthDp = (constraints.maxWidth / density).roundToInt().coerceAtLeast(220)
                        val capturedExpandedDp = (capturedExpandedWidthPx / density).roundToInt()
                        val previewExpandedWidthDp = capturedExpandedDp.coerceIn(220, stageMaxWidthDp)
                        IslandOverlayContent(
                            uiState = previewUiState,
                            mediaArtwork = null,
                            expandedWidthDp = previewExpandedWidthDp,
                            maxCompactWidthDp = (stageMaxWidthDp - 16).coerceAtLeast(160),
                            onExpand = { if (canPreviewExpand) previewExpanded = true },
                            onCollapse = { previewExpanded = false },
                            onCycleActivity = {},
                            onGestureAction = { _, _ -> },
                            onInteraction = {},
                            onOpenApp = {},
                            onLaunchShortcut = { previewExpanded = false },
                            onMediaPrev = {},
                            onMediaPlayPause = {},
                            onMediaNext = {},
                            onMediaSeek = {},
                            onFlashlightToggle = {},
                            onFlashlightBrightnessChange = {},
                            onFlashlightTurnOff = { previewExpanded = false },
                            fillContainer = false,
                            isLiveOverlay = false,
                            showCameraCalibrationRing = false
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreviewCategory.entries.forEach { cat ->
                            val selected = selectedPreview == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(
                                        when {
                                            selected && !isDark -> Color(0xFF181A20)
                                            selected -> OrbitColors.Honey
                                            else -> chipBg
                                        }
                                    )
                                    .clickable { selectedPreview = cat }
                                    .padding(horizontal = 13.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = cat.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        selected && !isDark -> Color.White
                                        selected -> OrbitColors.HoneyDarkText
                                        else -> titleColor.copy(alpha = 0.82f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Shortcuts (Apps & System)
        CollapsibleDrawerCard(
            title = "Shortcuts",
            summaryText = if (state.petShortcuts.isEmpty()) "" else "${state.petShortcuts.size}/${IslandAppearanceConfig.MAX_PET_SHORTCUTS}",
            expanded = openHomeSection == "shortcuts",
            onToggle = {
                openHomeSection = if (openHomeSection == "shortcuts") null else "shortcuts"
            },
            headerTag = "drawer_app_shortcuts",
            actionIcon = if (state.petShortcuts.isNotEmpty()) Icons.Rounded.DeleteOutline else null,
            actionContentDescription = "Clear shortcuts",
            onAction = onClearPetShortcuts,
            usePencilIcon = true,
            showPencilWhenCollapsed = state.petShortcuts.isEmpty(),
            expandedTrailingIcon = Icons.Rounded.Extension,
            leadingIcon = Icons.AutoMirrored.Rounded.Shortcut,
            iconTint = OrbitColors.Azure
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.petShortcuts.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.petShortcuts.forEach { entry ->
                            val quickAction = OrbitQuickAction.fromShortcutKey(entry)
                            if (quickAction != null) {
                                val (qIcon, qTint) = quickActionIconAndTint(quickAction)
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(chipBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = qIcon,
                                        contentDescription = quickAction.label,
                                        tint = qTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                val app = installedApps.firstOrNull { it.packageName == entry }
                                val iconBitmap = app?.icon
                                if (iconBitmap != null) {
                                    Image(
                                        bitmap = iconBitmap,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(chipBg)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(chipBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = (app?.label ?: entry.substringAfterLast('.')).take(1).uppercase(),
                                            color = titleColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chipBg)
                            .border(1.dp, chipBorder, RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { showShortcutPickerDialog = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("home_add_shortcut_button"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = OrbitColors.Azure,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "App",
                            color = titleColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chipBg)
                            .border(1.dp, chipBorder, RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { showQuickActionsDialog = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("home_add_quick_action_button"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = OrbitColors.Honey,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "System",
                            color = titleColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Level-1 Drawer: Activities
        val enabledTotal = countEnabledActivities(t) + countEnabledSystem(t)
        CollapsibleDrawerCard(
            title = "Activities",
            summaryText = "$enabledTotal/22",
            expanded = openHomeSection == "activities",
            onToggle = {
                openHomeSection = if (openHomeSection == "activities") null else "activities"
            },
            headerTag = "drawer_configuration",
            leadingIcon = Icons.Rounded.Apps,
            iconTint = OrbitColors.Honey
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Level-2 Drawer 1: Events (priority list + event toggles)
                CollapsibleDrawerCard(
                    title = "Events",
                    summaryText = "${countEnabledActivities(t)}/9",
                    expanded = openActivitySection == "events",
                    onToggle = {
                        openActivitySection = if (openActivitySection == "events") null else "events"
                    },
                    headerTag = "drawer_live_activities",
                    leadingIcon = Icons.Rounded.Bolt,
                    iconTint = OrbitColors.Mint,
                    actionIcon = Icons.Rounded.RestartAlt,
                    actionContentDescription = "Reset order",
                    onAction = onResetPriority,
                    containerColor = nestedCardBg
                ) {
                    state.priorityOrder.forEachIndexed { index, source ->
                        if (index > 0) {
                            HorizontalDivider(color = subDividerColor)
                        }
                        when (source) {
                            ActivitySource.CALL -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Calls",
                                checked = t.callsEnabled,
                                accent = OrbitColors.Mint,
                                vector = Icons.Rounded.Call,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(callsEnabled = it)) }
                            )
                            ActivitySource.TIMER -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Timers",
                                checked = t.timerEnabled,
                                accent = OrbitColors.Honey,
                                vector = Icons.Rounded.Timer,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(timerEnabled = it)) }
                            )
                            ActivitySource.NAVIGATION -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Maps",
                                checked = t.navigationEnabled,
                                accent = OrbitColors.Azure,
                                vector = Icons.Rounded.Navigation,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(navigationEnabled = it)) }
                            )
                            ActivitySource.DOWNLOAD -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Deliveries",
                                checked = t.progressEnabled,
                                accent = Color(0xFFF97316),
                                vector = Icons.Rounded.LocalShipping,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(progressEnabled = it)) }
                            )
                            ActivitySource.NOTIFICATION -> PriorityCustomToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Messages",
                                checked = t.notificationsEnabled,
                                accent = OrbitColors.Azure,
                                icon = { c ->
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = "Messages",
                                        tint = c,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                extraChipIcon = if (t.notificationsEnabled) Icons.Rounded.FilterList else null,
                                extraChipCount = if (t.notificationsEnabled && t.filteredNotificationPackages.isNotEmpty()) {
                                    t.filteredNotificationPackages.size
                                } else null,
                                onExtraChipClick = if (t.notificationsEnabled) {
                                    { showNotifAppFilterDialog = true }
                                } else null,
                                extraChipContentDescription = "Filter apps",
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(notificationsEnabled = it)) }
                            )
                            ActivitySource.MEDIA -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Media",
                                checked = t.mediaEnabled,
                                accent = Color(0xFF4ADE80),
                                vector = Icons.Rounded.MusicNote,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(mediaEnabled = it)) }
                            )
                            ActivitySource.CHARGING -> PriorityCustomToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Battery",
                                checked = t.chargingEnabled,
                                accent = OrbitColors.Mint,
                                icon = { c -> ChargingBoltGlyph(color = c, size = 16.dp) },
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(chargingEnabled = it)) }
                            )
                            ActivitySource.TODO -> PriorityCustomToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Goals in Orbital Path",
                                checked = t.todoEnabled,
                                accent = OrbitColors.Honey,
                                icon = { c ->
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = c,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(todoEnabled = it)) }
                            )
                            ActivitySource.SYSTEM, ActivitySource.PLUGIN -> Column(modifier = Modifier.fillMaxWidth()) {
                                PriorityCustomToggleRow(
                                    rank = index + 1,
                                    total = state.priorityOrder.size,
                                    title = "Flashlight",
                                    checked = t.flashlightEnabled,
                                    accent = OrbitColors.Honey,
                                    icon = { c ->
                                        FlashlightGlyph(
                                            color = c,
                                            size = 16.dp,
                                            isOn = state.flashlight.isOn
                                        )
                                    },
                                    extraChipIcon = if (t.flashlightEnabled && state.flashlight.isAvailable) {
                                        Icons.Rounded.PowerSettingsNew
                                    } else null,
                                    onExtraChipClick = if (t.flashlightEnabled && state.flashlight.isAvailable) {
                                        onToggleFlashlight
                                    } else null,
                                    extraChipContentDescription = if (state.flashlight.isOn) "Turn off flashlight" else "Turn on flashlight",
                                    extraChipTag = "home_flashlight_toggle",
                                    extraChipActive = state.flashlight.isOn,
                                    onMoveUp = { onMovePriority(source, -1) },
                                    onMoveDown = { onMovePriority(source, 1) },
                                    onCheckedChange = { onEventTogglesChange(t.copy(flashlightEnabled = it)) }
                                )
                                if (t.flashlightEnabled && state.flashlight.isOn && state.flashlight.supportsBrightness) {
                                    RulerTickSlider(
                                        value = state.flashlight.brightnessPercent.toFloat(),
                                        onValueChange = { onFlashlightBrightnessChange(it.roundToInt()) },
                                        valueRange = 0f..100f,
                                        step = 1f,
                                        tickCount = 41,
                                        height = 50.dp,
                                        activeColor = Color(0xFFFF9F0A),
                                        inactiveColor = Color(0xFF333640),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                            .testTag("home_flashlight_slider")
                                    )
                                }
                                HorizontalDivider(color = dividerColor)
                                VectorEventToggleRow(
                                    title = "Screen recording",
                                    checked = t.screenRecordingEnabled,
                                    accent = OrbitColors.Coral,
                                    vector = Icons.Rounded.FiberManualRecord,
                                    leadingIndent = true
                                ) {
                                    onEventTogglesChange(t.copy(screenRecordingEnabled = it))
                                }
                                HorizontalDivider(color = dividerColor)
                                VectorEventToggleRow(
                                    title = "Voice recordings",
                                    checked = t.voiceRecordingEnabled,
                                    accent = OrbitColors.Coral,
                                    vector = Icons.Rounded.Mic,
                                    leadingIndent = true
                                ) {
                                    onEventTogglesChange(t.copy(voiceRecordingEnabled = it))
                                }
                            }
                        }
                    }
                }

                // Level-2 Drawer 2: System (combined Connectivity + Device & Sound)
                CollapsibleDrawerCard(
                    title = "System",
                    summaryText = "${countEnabledSystem(t)}/13",
                    expanded = openActivitySection == "system",
                    onToggle = {
                        openActivitySection = if (openActivitySection == "system") null else "system"
                    },
                    headerTag = "drawer_system",
                    leadingIcon = Icons.Rounded.Smartphone,
                    iconTint = OrbitColors.Azure,
                    containerColor = nestedCardBg
                ) {
                    SystemIconToggleRow("Wi-Fi", SystemAlertType.WIFI, Color(0xFF38BDF8), t.wifiAlertsEnabled, tag = "event_wifi_switch") {
                        onEventTogglesChange(t.copy(wifiAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Mobile data", SystemAlertType.MOBILE_DATA, OrbitColors.Mint, t.mobileDataAlertsEnabled, tag = "event_mobile_data_switch") {
                        onEventTogglesChange(t.copy(mobileDataAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Bluetooth", SystemAlertType.BLUETOOTH, Color(0xFF60A5FA), t.bluetoothAlertsEnabled) {
                        onEventTogglesChange(t.copy(bluetoothAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Hotspot", SystemAlertType.HOTSPOT, Color(0xFFFB923C), t.hotspotAlertsEnabled) {
                        onEventTogglesChange(t.copy(hotspotAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Airplane mode", SystemAlertType.AIRPLANE_MODE, OrbitColors.Honey, t.airplaneAlertsEnabled) {
                        onEventTogglesChange(t.copy(airplaneAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("VPN", SystemAlertType.VPN, Color(0xFFA78BFA), t.vpnAlertsEnabled) {
                        onEventTogglesChange(t.copy(vpnAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Headphones", SystemAlertType.HEADPHONES, OrbitColors.Mint, t.headphoneAlertsEnabled) {
                        onEventTogglesChange(t.copy(headphoneAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Sound mode", SystemAlertType.RINGER_MODE, OrbitColors.Honey, t.ringerModeAlertsEnabled, stateHint = "Vibrate", tag = "event_ringer_switch") {
                        onEventTogglesChange(t.copy(ringerModeAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Do Not Disturb", SystemAlertType.DO_NOT_DISTURB, Color(0xFFC084FC), t.dndAlertsEnabled) {
                        onEventTogglesChange(t.copy(dndAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Auto brightness", SystemAlertType.ADAPTIVE_BRIGHTNESS, OrbitColors.Honey, t.adaptiveBrightnessAlertsEnabled) {
                        onEventTogglesChange(t.copy(adaptiveBrightnessAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Dark theme", SystemAlertType.DARK_MODE, if (isDark) Color(0xFFE2E8F0) else Color(0xFF475569), t.darkModeAlertsEnabled) {
                        onEventTogglesChange(t.copy(darkModeAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("Auto-rotate", SystemAlertType.AUTO_ROTATE, OrbitColors.Azure, t.autoRotateAlertsEnabled) {
                        onEventTogglesChange(t.copy(autoRotateAlertsEnabled = it))
                    }
                    HorizontalDivider(color = subDividerColor)
                    SystemIconToggleRow("USB device", SystemAlertType.USB_DEVICE, Color(0xFF34D399), t.usbAlertsEnabled, tag = "event_usb_switch") {
                        onEventTogglesChange(t.copy(usbAlertsEnabled = it))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(92.dp))
    }

    if (showShortcutPickerDialog) {
        AppFilterDialog(
            title = "Select Apps",
            installedApps = installedApps,
            selectedPackages = state.petShortcuts.toSet(),
            allowlistMode = null,
            onAllowlistModeChange = null,
            onTogglePackage = onTogglePetShortcut,
            onDismiss = { showShortcutPickerDialog = false }
        )
    }

    if (showQuickActionsDialog) {
        val dialogBg = if (isDark) Color(0xFF111318) else Color.White
        val dialogTitleColor = if (isDark) Color.White else Color(0xFF14161B)
        val selectedRowBg = if (isDark) Color(0xFF1D222D) else Color(0xFFEAF6F4)
        val trackColor = if (isDark) Color(0xFF232732) else Color(0xFFE4E7EE)
        val thumbColor = OrbitColors.Honey.copy(alpha = 0.85f)
        val sortedQuickActions = remember { OrbitQuickAction.entries.sortedBy { it.label } }
        val scrollState = rememberScrollState()
        AlertDialog(
            onDismissRequest = { showQuickActionsDialog = false },
            containerColor = dialogBg,
            titleContentColor = dialogTitleColor,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Shortcuts",
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { showQuickActionsDialog = false }) {
                        Text(text = "Done", color = OrbitColors.Honey, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 10.dp)
                            .verticalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sortedQuickActions.forEach { action ->
                            val selected = action.shortcutKey in state.petShortcuts
                            val (qIcon, qTint) = quickActionIconAndTint(action)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) selectedRowBg else Color.Transparent)
                                    .clickable { onTogglePetShortcut(action.shortcutKey) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = qIcon,
                                    contentDescription = action.label,
                                    tint = qTint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = action.label,
                                    color = dialogTitleColor,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Text(
                                        text = "Selected",
                                        color = OrbitColors.Honey,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    if (scrollState.maxValue > 0) {
                        Canvas(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(4.dp)
                                .height(300.dp)
                        ) {
                            drawRoundRect(
                                color = trackColor,
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            val totalH = size.height
                            val thumbH = (totalH * 0.35f).coerceAtLeast(24f)
                            val fraction = scrollState.value.toFloat() / scrollState.maxValue.toFloat()
                            val thumbY = (totalH - thumbH) * fraction
                            drawRoundRect(
                                color = thumbColor,
                                topLeft = Offset(0f, thumbY),
                                size = Size(size.width, thumbH),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showNotifAppFilterDialog) {
        AppFilterDialog(
            title = "Message apps",
            installedApps = installedApps,
            selectedPackages = state.eventToggles.filteredNotificationPackages,
            allowlistMode = state.eventToggles.notificationAllowlistMode,
            onAllowlistModeChange = onNotificationAllowlistModeChange,
            onTogglePackage = onToggleFilteredNotificationPackage,
            onDismiss = { showNotifAppFilterDialog = false }
        )
    }
}

@Composable
internal fun OrbitWordmark(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fg = if (isDark) Color.White else Color(0xFF14161B)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((-2).dp)
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            // Central solid circle (scaled to match cap height of RBIT)
            drawCircle(
                color = fg,
                radius = w * 0.19f,
                center = Offset(cx, cy)
            )
            // Broken circular orbit ring with top-left gap
            val ringRadius = w * 0.39f
            drawArc(
                color = fg,
                startAngle = -112f,
                sweepAngle = 310f,
                useCenter = false,
                topLeft = Offset(cx - ringRadius, cy - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
            )
            // Top-left orbiting moon dot (green)
            drawCircle(
                color = OrbitColors.Mint,
                radius = w * 0.095f,
                center = Offset(w * 0.21f, h * 0.21f)
            )
        }
        Text(
            text = "RBIT",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            color = fg,
            letterSpacing = 0.8.sp,
            fontSize = 24.sp,
            lineHeight = 28.sp
        )
    }
}

private fun quickActionIconAndTint(action: OrbitQuickAction): Pair<ImageVector, Color> = when (action) {
    OrbitQuickAction.QR_SCANNER -> Icons.Rounded.QrCodeScanner to OrbitColors.Azure
    OrbitQuickAction.SCREENSHOT -> Icons.Rounded.Screenshot to OrbitColors.Azure
    OrbitQuickAction.LOCK_SCREEN -> Icons.Rounded.Lock to OrbitColors.Coral
    OrbitQuickAction.AUTO_BRIGHTNESS -> Icons.Rounded.BrightnessAuto to OrbitColors.Honey
    OrbitQuickAction.DARK_MODE -> Icons.Rounded.DarkMode to Color(0xFFC084FC)
    OrbitQuickAction.MOBILE_DATA -> Icons.Rounded.SignalCellularAlt to OrbitColors.Mint
    OrbitQuickAction.WIFI -> Icons.Rounded.Wifi to Color(0xFF38BDF8)
    OrbitQuickAction.BLUETOOTH -> Icons.Rounded.Bluetooth to Color(0xFF60A5FA)
    OrbitQuickAction.FLASHLIGHT -> Icons.Rounded.FlashlightOn to OrbitColors.Honey
    OrbitQuickAction.SOUND_MODE -> Icons.AutoMirrored.Rounded.VolumeUp to OrbitColors.Mint
    OrbitQuickAction.DND -> Icons.Rounded.DoNotDisturbOn to Color(0xFFC084FC)
    OrbitQuickAction.HOTSPOT -> Icons.Rounded.WifiTethering to Color(0xFFFB923C)
}

@Composable
internal fun AppFilterDialog(
    title: String,
    installedApps: List<CachedShortcutApp>,
    selectedPackages: Set<String>,
    allowlistMode: Boolean?,
    onAllowlistModeChange: ((Boolean) -> Unit)?,
    onTogglePackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogBg = if (isDark) Color(0xFF111318) else Color.White
    val titleColor = if (isDark) Color.White else Color(0xFF14161B)
    val chipBg = if (isDark) Color(0xFF1B1E26) else Color(0xFFF1F3F7)
    val selectedRowBg = if (isDark) Color(0xFF1D222D) else Color(0xFFEAF6F4)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)
    val trackColor = if (isDark) Color(0xFF232732) else Color(0xFFE4E7EE)
    val sortedApps = remember(installedApps) { installedApps.sortedBy { it.label.lowercase() } }
    val listState = rememberLazyListState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogBg,
        titleContentColor = titleColor,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onDismiss) {
                    Text(text = "Done", color = OrbitColors.Honey, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (allowlistMode != null && onAllowlistModeChange != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val blockSelected = !allowlistMode
                        val allowSelected = allowlistMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (blockSelected) OrbitColors.Honey else chipBg)
                                .clickable { onAllowlistModeChange(false) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Block selected",
                                color = if (blockSelected) OrbitColors.HoneyDarkText else titleColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (allowSelected) OrbitColors.Honey else chipBg)
                                .clickable { onAllowlistModeChange(true) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Only selected",
                                color = if (allowSelected) OrbitColors.HoneyDarkText else titleColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (sortedApps.isEmpty()) {
                    Text(
                        text = "No apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(sortedApps, key = { it.packageName }) { app ->
                                val selected = app.packageName in selectedPackages
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) selectedRowBg else Color.Transparent)
                                        .clickable { onTogglePackage(app.packageName) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val iconBitmap = app.icon
                                    if (iconBitmap != null) {
                                        Image(
                                            bitmap = iconBitmap,
                                            contentDescription = app.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(chipBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = app.label.take(1).uppercase(),
                                                color = titleColor,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = app.label,
                                        color = titleColor,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (selected) "Selected" else "",
                                        color = OrbitColors.Honey,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        val totalCount = sortedApps.size
                        val visibleCount = listState.layoutInfo.visibleItemsInfo.size
                        if (totalCount > visibleCount && visibleCount > 0) {
                            Canvas(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(4.dp)
                                    .height(320.dp)
                            ) {
                                drawRoundRect(
                                    color = trackColor,
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                val totalH = size.height
                                val thumbH = (totalH * (visibleCount.toFloat() / totalCount.toFloat())).coerceAtLeast(24f)
                                val maxFirst = (totalCount - visibleCount).coerceAtLeast(1)
                                val fraction = (listState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
                                val thumbY = (totalH - thumbH) * fraction
                                drawRoundRect(
                                    color = OrbitColors.Honey.copy(alpha = 0.85f),
                                    topLeft = Offset(0f, thumbY),
                                    size = Size(size.width, thumbH),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
internal fun CollapsibleDrawerCard(
    title: String,
    summaryText: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerTag: String? = null,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    actionContentDescription: String? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
    usePencilIcon: Boolean = false,
    showPencilWhenCollapsed: Boolean = true,
    expandedTrailingIcon: ImageVector? = null,
    leadingIcon: ImageVector? = null,
    iconTint: Color = OrbitColors.Honey,
    containerColor: Color? = null,
    content: @Composable () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val resolvedContainer = containerColor ?: if (isDark) Color(0xFF111318) else Color.White
    val borderColor = if (isDark) Color(0xFF20242E) else Color(0xFFE6E9EF)
    val dividerColor = if (isDark) Color(0xFF1F232C) else Color(0xFFECEFF4)
    val titleColor = if (isDark) Color.White else Color(0xFF14161B)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)
    val actionChipBg = if (isDark) Color(0xFF1A1D26) else Color(0xFFF1F3F7)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "drawerChevron"
    )
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = resolvedContainer),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .then(if (headerTag != null) Modifier.testTag(headerTag) else Modifier),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (leadingIcon != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(iconTint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (expanded && summaryText.isNotBlank()) {
                        Text(
                            text = summaryText,
                            color = mutedColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (expanded && actionIcon != null && onAction != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(actionChipBg)
                                .clickable(enabled = actionEnabled, role = Role.Button, onClick = onAction),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = actionIcon,
                                contentDescription = actionContentDescription ?: actionLabel,
                                tint = if (actionEnabled) OrbitColors.Honey else mutedColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else if (expanded && actionLabel != null && onAction != null) {
                        Text(
                            text = actionLabel,
                            color = if (actionEnabled) OrbitColors.Honey else mutedColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = actionEnabled, role = Role.Button, onClick = onAction)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (usePencilIcon) {
                        if (expanded || showPencilWhenCollapsed) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (expanded) OrbitColors.Honey.copy(alpha = 0.16f)
                                        else actionChipBg
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (expanded && expandedTrailingIcon != null) expandedTrailingIcon else Icons.Rounded.Edit,
                                    contentDescription = "Edit $title",
                                    tint = if (expanded) OrbitColors.Honey else titleColor.copy(alpha = 0.78f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = titleColor.copy(alpha = 0.75f),
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(240)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(220)) + fadeOut(tween(140))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = dividerColor)
                    content()
                }
            }
        }
    }
}

@Composable
internal fun WavySettingRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    activeColor: Color,
    onValueChange: (Float) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    sliderTag: String,
    enabled: Boolean = true
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val titleColor = if (isDark) Color.White else Color(0xFF14161B)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)
    val valueChipBg = if (isDark) Color(0xFF1E222B) else Color(0xFFF1F3F7)
    val inactiveTrackColor = if (isDark) Color(0xFF2E323D) else Color(0xFFDDE1EA)
    var stepPulseToken by remember { mutableIntStateOf(0) }
    var stepWaveActive by remember { mutableStateOf(false) }
    LaunchedEffect(stepPulseToken) {
        if (stepPulseToken > 0) {
            stepWaveActive = true
            delay(380L)
            stepWaveActive = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) titleColor else mutedColor,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallStepCircle("−", enabled = enabled) {
                    stepPulseToken++
                    onDecrement()
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(valueChipBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = valueText,
                        color = if (enabled) titleColor else mutedColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                SmallStepCircle("+", enabled = enabled) {
                    stepPulseToken++
                    onIncrement()
                }
            }
        }

        WavySlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            step = step,
            enabled = enabled,
            animateWave = stepWaveActive,
            wavyOnDrag = true,
            activeColor = activeColor,
            inactiveColor = inactiveTrackColor,
            height = 30.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag)
        )
    }
}

@Composable
private fun VectorEventToggleRow(
    title: String,
    checked: Boolean,
    accent: Color,
    vector: ImageVector,
    leadingIndent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    IconEventToggleRow(
        title = title,
        checked = checked,
        accent = accent,
        icon = { c -> Icon(imageVector = vector, contentDescription = title, tint = c, modifier = Modifier.size(16.dp)) },
        leadingIndent = leadingIndent,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun SystemIconToggleRow(
    title: String,
    type: SystemAlertType,
    accent: Color,
    checked: Boolean,
    stateHint: String = "",
    tag: String? = null,
    leadingIndent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    IconEventToggleRow(
        title = title,
        checked = checked,
        accent = accent,
        icon = { c -> SystemEventIcon(type = type, color = c, size = 16.dp, isPositive = true, stateHint = stateHint) },
        tag = tag,
        leadingIndent = leadingIndent,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun IconEventToggleRow(
    title: String,
    checked: Boolean,
    accent: Color,
    icon: @Composable (Color) -> Unit,
    tag: String? = null,
    leadingIndent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val titleColor = if (isDark) Color.White else Color(0xFF14161B)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (leadingIndent) 14.dp else 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (leadingIndent) 8.dp else 12.dp)
        ) {
            if (leadingIndent) {
                // Keep nested row icon badges aligned vertically with the ranked priority rows above.
                Box(modifier = Modifier.width(18.dp))
            }
            SourceBadgeIcon(color = if (checked) accent else mutedColor) {
                icon(if (checked) accent else mutedColor)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
private fun SourceBadgeIcon(color: Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun SmallStepCircle(symbol: String, enabled: Boolean = true, onClick: () -> Unit) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = if (isDark) Color(0xFF1B1E26) else Color(0xFFF1F3F7)
    val textColor = if (isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF14161B)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (enabled) textColor else mutedColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun countEnabledActivities(t: EventTogglesConfig): Int =
    listOf(
        t.callsEnabled,
        t.notificationsEnabled,
        t.mediaEnabled,
        t.navigationEnabled,
        t.progressEnabled,
        t.timerEnabled,
        t.screenRecordingEnabled,
        t.chargingEnabled,
        t.flashlightEnabled
    ).count { it }

private fun countEnabledSystem(t: EventTogglesConfig): Int =
    listOf(
        t.wifiAlertsEnabled,
        t.mobileDataAlertsEnabled,
        t.bluetoothAlertsEnabled,
        t.hotspotAlertsEnabled,
        t.airplaneAlertsEnabled,
        t.vpnAlertsEnabled,
        t.headphoneAlertsEnabled,
        t.ringerModeAlertsEnabled,
        t.dndAlertsEnabled,
        t.adaptiveBrightnessAlertsEnabled,
        t.darkModeAlertsEnabled,
        t.autoRotateAlertsEnabled,
        t.usbAlertsEnabled
    ).count { it }

@Composable
private fun PriorityVectorToggleRow(
    rank: Int,
    total: Int,
    title: String,
    checked: Boolean,
    accent: Color,
    vector: ImageVector,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    PriorityCustomToggleRow(
        rank = rank,
        total = total,
        title = title,
        checked = checked,
        accent = accent,
        icon = { c ->
            Icon(
                imageVector = vector,
                contentDescription = title,
                tint = c,
                modifier = Modifier.size(16.dp)
            )
        },
        onMoveUp = onMoveUp,
        onMoveDown = onMoveDown,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun PriorityCustomToggleRow(
    rank: Int,
    total: Int,
    title: String,
    checked: Boolean,
    accent: Color,
    icon: @Composable (Color) -> Unit,
    extraChipIcon: ImageVector? = null,
    extraChipCount: Int? = null,
    onExtraChipClick: (() -> Unit)? = null,
    extraChipContentDescription: String? = null,
    extraChipTag: String? = null,
    extraChipActive: Boolean = false,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val titleColor = if (isDark) Color.White else Color(0xFF14161B)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)
    val chipBg = if (isDark) Color(0xFF1A1D26) else Color(0xFFF1F3F7)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.width(18.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "$rank",
                    color = if (rank == 1) OrbitColors.Honey else mutedColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            SourceBadgeIcon(color = if (checked) accent else mutedColor) {
                icon(if (checked) accent else mutedColor)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (extraChipIcon != null && onExtraChipClick != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (extraChipActive) OrbitColors.Honey else chipBg)
                        .clickable(role = Role.Button, onClick = onExtraChipClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .then(if (extraChipTag != null) Modifier.testTag(extraChipTag) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = extraChipIcon,
                        contentDescription = extraChipContentDescription,
                        tint = if (extraChipActive) OrbitColors.HoneyDarkText else OrbitColors.Azure,
                        modifier = Modifier.size(14.dp)
                    )
                    if (extraChipCount != null && extraChipCount > 0) {
                        Text(
                            text = "$extraChipCount",
                            fontSize = 10.5.sp,
                            color = if (extraChipActive) OrbitColors.HoneyDarkText else OrbitColors.Azure,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(chipBg)
                    .clickable(enabled = rank > 1, role = Role.Button, onClick = onMoveUp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Higher priority",
                    tint = if (rank > 1) titleColor else mutedColor.copy(alpha = 0.3f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(chipBg)
                    .clickable(enabled = rank < total, role = Role.Button, onClick = onMoveDown),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Lower priority",
                    tint = if (rank < total) titleColor else mutedColor.copy(alpha = 0.3f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

private fun buildPreviewState(
    category: PreviewCategory,
    expanded: Boolean,
    baseState: HomeUiState
): IslandUiState {
    val activity = when (category) {
        PreviewCategory.DEFAULT -> null
        PreviewCategory.MEDIA -> LiveActivity(
            id = ActivityId("preview:media"),
            source = ActivitySource.MEDIA,
            priority = ActivityPriority.NORMAL,
            title = "All These Things That I've Done",
            subtitle = "The Killers",
            media = MediaActivityPayload(
                title = "All These Things That I've Done",
                artist = "The Killers",
                isPlaying = true,
                durationMs = 301_000L,
                positionMs = 162_000L,
                playbackSpeed = 0f,
                lastPositionUpdateElapsedMs = 0L,
                audioOutputLabel = "Pixel Buds Pro"
            ),
            updatedAtEpochMs = 1L
        )
        PreviewCategory.MAPS -> LiveActivity(
            id = ActivityId("preview:maps"),
            source = ActivitySource.NAVIGATION,
            priority = ActivityPriority.HIGH,
            title = "Connaught Place",
            subtitle = "14 min • 4.2 km",
            navigation = NavigationActivityPayload(
                instruction = "Head north",
                distanceText = "250 m",
                etaText = "14 min • 4.2 km",
                destinationText = "Connaught Place",
                maneuver = NavigationManeuver.RIGHT,
                appName = "Google Maps",
                progressFraction = 0.62f
            ),
            updatedAtEpochMs = 1L
        )
        PreviewCategory.CHARGING -> LiveActivity(
            id = ActivityId("preview:charging"),
            source = ActivitySource.CHARGING,
            priority = ActivityPriority.HIGH,
            title = "Charging",
            subtitle = "78%",
            charging = ChargingActivityPayload(
                batteryPercent = 78,
                isCharging = true,
                sourceLabel = "Charging",
                voltageVolts = 4.2f,
                watts = 18.4f,
                temperatureCelsius = 34.0f
            ),
            updatedAtEpochMs = 1L
        )
    }

    val mode = when {
        expanded -> IslandPresentationMode.EXPANDED
        activity != null -> IslandPresentationMode.COMPACT
        else -> IslandPresentationMode.IDLE
    }

    return IslandUiState(
        serviceStatus = OverlayServiceStatus.RUNNING,
        presentationMode = mode,
        primaryActivity = activity,
        activeActivities = listOfNotNull(activity),
        offset = baseState.positionOffset,
        landscapeOffset = baseState.landscapeOffset,
        expandedOffset = baseState.expandedOffset,
        appearanceConfig = baseState.appearanceConfig,
        cameraCutout = baseState.cameraCutout,
        gestures = baseState.gestures,
        eventToggles = baseState.eventToggles,
        petShortcuts = baseState.petShortcuts,
        batteryPercent = 78
    )
}
