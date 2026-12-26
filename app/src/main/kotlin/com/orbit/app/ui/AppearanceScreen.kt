package com.orbit.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.designsystem.OrbitSpacing
import com.orbit.app.core.model.CameraCutoutConfig
import com.orbit.app.core.model.ChargingDisplayMode
import com.orbit.app.core.model.EventTogglesConfig
import com.orbit.app.core.model.GestureConfig
import com.orbit.app.core.model.IslandAppearanceConfig
import com.orbit.app.core.overlay.CachedShortcutApp
import kotlin.math.roundToInt

private enum class SettingsSection {
    CONFIGURATION,
    SIZE,
    VISIBILITY
}

@Composable
fun AppearanceScreen(
    state: HomeUiState,
    installedApps: List<CachedShortcutApp>,
    onHorizontalOffsetChange: (Float) -> Unit,
    onVerticalOffsetChange: (Float) -> Unit,
    onResetPosition: () -> Unit,
    onWidthPercentChange: (Int) -> Unit,
    onCompactHeightChange: (Int) -> Unit,
    onExpandedWidthDpChange: (Int) -> Unit,
    onExpandedHeightDpChange: (Int) -> Unit,
    onAutoCollapseChange: (Int) -> Unit,
    onLockToCameraOrientationChange: (Boolean) -> Unit,
    onCameraEnabledChange: (Boolean) -> Unit,
    onCameraDiameterChange: (Int) -> Unit,
    onCameraOffsetXChange: (Float) -> Unit,
    onCameraOffsetYChange: (Float) -> Unit,
    onResetCamera: () -> Unit,
    onGestureConfigChange: (GestureConfig) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit = {},
    onAutoHideOnLowBatteryChange: (Boolean) -> Unit = {},
    onChargingDisplayModeChange: (ChargingDisplayMode) -> Unit = {},
    onEventTogglesChange: (EventTogglesConfig) -> Unit = {},
    onExportSettings: suspend () -> String = { "" },
    onImportSettings: suspend (String) -> Boolean = { false },
    onResetAppearance: () -> Unit,
    modifier: Modifier = Modifier,
    onLandscapeHorizontalOffsetChange: (Float) -> Unit = {},
    onLandscapeVerticalOffsetChange: (Float) -> Unit = {},
    onExpandedHorizontalOffsetChange: (Float) -> Unit = {},
    onExpandedVerticalOffsetChange: (Float) -> Unit = {},
    onHideInFullscreenChange: (Boolean) -> Unit = {},
    onHideOnLockScreenChange: (Boolean) -> Unit = {},
    onAppearanceLockedChange: (Boolean) -> Unit = {},
    onToggleHiddenOverlayPackage: (String) -> Unit = {},
    onAutoDetectCamera: () -> Unit = {}
) {
    var showHiddenAppsDialog by remember { mutableStateOf(false) }

    // Accordion: only one drawer open at a time, all collapsed by default.
    var openSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var editingExpandedPos by rememberSaveable { mutableStateOf(false) }
    var editingLandscapePos by rememberSaveable { mutableStateOf(false) }

    val cfg = state.appearanceConfig
    val locked = cfg.isAppearanceLocked
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = onExportSettings()
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            Toast.makeText(
                context,
                if (ok) "Settings exported" else "Export failed",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                }
            }.getOrNull()
            val ok = !json.isNullOrBlank() && onImportSettings(json)
            Toast.makeText(
                context,
                if (ok) "Settings imported" else "Invalid backup file",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = if (isDark) Color.Black else Color(0xFFF6F7F9)
    val cardBg = if (isDark) Color(0xFF111318) else Color.White
    val cardBorder = if (isDark) Color(0xFF20242E) else Color(0xFFE6E9EF)
    val dividerColor = if (isDark) Color(0xFF1F232C) else Color(0xFFECEFF4)
    val chipBg = if (isDark) Color(0xFF14171F) else Color.White
    val chipBorder = if (isDark) Color(0xFF252A36) else Color(0xFFE2E6EE)
    val pillTrackBg = if (isDark) Color(0xFF171A21) else Color(0xFFF1F3F7)
    val titleColor = if (isDark) Color.White else Color(0xFF14161B)
    val mutedColor = if (isDark) OrbitColors.DarkOnSurfaceMuted else Color(0xFF646C7C)
    val activeOffset = if (editingLandscapePos) state.landscapeOffset else state.positionOffset

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OrbitSpacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header: Orbit wordmark + symbol-only Lock & Reset controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrbitWordmark(modifier = Modifier.testTag("appearance_title_text"))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .border(1.dp, chipBorder, CircleShape)
                        .clickable(role = Role.Button) { onDarkThemeChange(!cfg.darkThemeEnabled) }
                        .testTag("dark_theme_switch"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (cfg.darkThemeEnabled) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (cfg.darkThemeEnabled) "Switch to Light Theme" else "Switch to Dark Theme",
                        tint = OrbitColors.Azure,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .border(1.dp, chipBorder, CircleShape)
                        .clickable(enabled = !locked, role = Role.Button, onClick = onResetAppearance)
                        .testTag("reset_appearance_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset all appearance settings",
                        tint = if (!locked) OrbitColors.Honey else mutedColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // 1. Configuration (combined Position & Camera)
        val expandedPos = state.expandedOffset
        val posSummary = if (editingExpandedPos) {
            "${formatOffsetDp(expandedPos.xDp)}, ${formatOffsetDp(expandedPos.yDp)}"
        } else {
            "${formatOffsetDp(activeOffset.xDp)}, ${formatOffsetDp(activeOffset.yDp)}"
        }
        val camSummary = if (state.cameraCutout.enabled) "${state.cameraCutout.diameterDp} dp" else "Off"
        CollapsibleDrawerCard(
            title = "Position",
            summaryText = "",
            expanded = openSection == SettingsSection.CONFIGURATION,
            onToggle = {
                openSection = if (openSection == SettingsSection.CONFIGURATION) null else SettingsSection.CONFIGURATION
            },
            headerTag = "drawer_position",
            actionIcon = Icons.Rounded.RestartAlt,
            actionContentDescription = "Reset configuration",
            actionEnabled = !locked,
            onAction = {
                onResetPosition()
                onResetCamera()
            },
            usePencilIcon = true,
            leadingIcon = Icons.Rounded.OpenWith,
            iconTint = OrbitColors.Mint
        ) {
            // Single compact row combining Collapsed/Expanded + Portrait/Landscape toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(pillTrackBg)
                        .border(1.dp, chipBorder, RoundedCornerShape(percent = 50))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CenteredSymbolPill(
                        icon = Icons.Rounded.CloseFullscreen,
                        contentDescription = "Collapsed position",
                        selected = !editingExpandedPos,
                        tag = "pos_mode_collapsed"
                    ) { editingExpandedPos = false }
                    CenteredSymbolPill(
                        icon = Icons.Rounded.OpenInFull,
                        contentDescription = "Expanded position",
                        selected = editingExpandedPos,
                        tag = "pos_mode_expanded"
                    ) { editingExpandedPos = true }
                }

                if (!editingExpandedPos) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(pillTrackBg)
                            .border(1.dp, chipBorder, RoundedCornerShape(percent = 50))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CenteredSymbolPill(
                            icon = Icons.Rounded.StayCurrentPortrait,
                            contentDescription = "Portrait position",
                            selected = !editingLandscapePos,
                            tag = "pos_orient_portrait"
                        ) { editingLandscapePos = false }
                        CenteredSymbolPill(
                            icon = Icons.Rounded.StayCurrentLandscape,
                            contentDescription = "Landscape position",
                            selected = editingLandscapePos,
                            tag = "pos_orient_landscape"
                        ) { editingLandscapePos = true }
                    }
                }
            }

            if (!editingExpandedPos) {
                HorizontalDivider(color = dividerColor)
                WavySettingRow(
                    label = "Left / Right",
                    valueText = formatOffsetDp(activeOffset.xDp),
                    value = activeOffset.xDp,
                    valueRange = -120f..120f,
                    step = 1f,
                    activeColor = OrbitColors.Honey,
                    enabled = !locked,
                    onValueChange = {
                        if (editingLandscapePos) onLandscapeHorizontalOffsetChange(it) else onHorizontalOffsetChange(it)
                    },
                    onDecrement = {
                        val next = (activeOffset.xDp - 1f).coerceAtLeast(-120f)
                        if (editingLandscapePos) onLandscapeHorizontalOffsetChange(next) else onHorizontalOffsetChange(next)
                    },
                    onIncrement = {
                        val next = (activeOffset.xDp + 1f).coerceAtMost(120f)
                        if (editingLandscapePos) onLandscapeHorizontalOffsetChange(next) else onHorizontalOffsetChange(next)
                    },
                    sliderTag = "horizontal_position_slider"
                )
                HorizontalDivider(color = dividerColor)
                WavySettingRow(
                    label = "Top / Bottom",
                    valueText = formatOffsetDp(activeOffset.yDp),
                    value = activeOffset.yDp.coerceIn(-40f, 80f),
                    valueRange = -40f..80f,
                    step = 1f,
                    activeColor = OrbitColors.Azure,
                    enabled = !locked,
                    onValueChange = {
                        if (editingLandscapePos) onLandscapeVerticalOffsetChange(it) else onVerticalOffsetChange(it)
                    },
                    onDecrement = {
                        val next = (activeOffset.yDp - 1f).coerceAtLeast(-40f)
                        if (editingLandscapePos) onLandscapeVerticalOffsetChange(next) else onVerticalOffsetChange(next)
                    },
                    onIncrement = {
                        val next = (activeOffset.yDp + 1f).coerceAtMost(80f)
                        if (editingLandscapePos) onLandscapeVerticalOffsetChange(next) else onVerticalOffsetChange(next)
                    },
                    sliderTag = "vertical_position_slider"
                )
            } else {
                HorizontalDivider(color = dividerColor)
                WavySettingRow(
                    label = "Left / Right",
                    valueText = formatOffsetDp(expandedPos.xDp),
                    value = expandedPos.xDp,
                    valueRange = -120f..120f,
                    step = 1f,
                    activeColor = OrbitColors.Honey,
                    enabled = !locked,
                    onValueChange = onExpandedHorizontalOffsetChange,
                    onDecrement = { onExpandedHorizontalOffsetChange((expandedPos.xDp - 1f).coerceAtLeast(-120f)) },
                    onIncrement = { onExpandedHorizontalOffsetChange((expandedPos.xDp + 1f).coerceAtMost(120f)) },
                    sliderTag = "expanded_horizontal_position_slider"
                )
                HorizontalDivider(color = dividerColor)
                WavySettingRow(
                    label = "Below Pill Gap",
                    valueText = formatOffsetDp(expandedPos.yDp),
                    value = expandedPos.yDp.coerceIn(-40f, 120f),
                    valueRange = -40f..120f,
                    step = 1f,
                    activeColor = OrbitColors.Azure,
                    enabled = !locked,
                    onValueChange = onExpandedVerticalOffsetChange,
                    onDecrement = { onExpandedVerticalOffsetChange((expandedPos.yDp - 1f).coerceAtLeast(-40f)) },
                    onIncrement = { onExpandedVerticalOffsetChange((expandedPos.yDp + 1f).coerceAtMost(120f)) },
                    sliderTag = "expanded_vertical_position_slider"
                )
            }

            // Camera Cutout controls
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Avoid Front Camera",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = state.cameraCutout.enabled,
                    enabled = !locked,
                    onCheckedChange = onCameraEnabledChange
                )
            }

            if (state.cameraCutout.enabled) {
                HorizontalDivider(color = dividerColor)
                WavySettingRow(
                    label = "Camera Size",
                    valueText = "${state.cameraCutout.diameterDp} dp",
                    value = state.cameraCutout.diameterDp.toFloat(),
                    valueRange = CameraCutoutConfig.MIN_DIAMETER_DP.toFloat()..CameraCutoutConfig.MAX_DIAMETER_DP.toFloat(),
                    step = 1f,
                    activeColor = titleColor,
                    enabled = !locked,
                    onValueChange = { onCameraDiameterChange(it.roundToInt()) },
                    onDecrement = { onCameraDiameterChange((state.cameraCutout.diameterDp - 1).coerceAtLeast(CameraCutoutConfig.MIN_DIAMETER_DP)) },
                    onIncrement = { onCameraDiameterChange((state.cameraCutout.diameterDp + 1).coerceAtMost(CameraCutoutConfig.MAX_DIAMETER_DP)) },
                    sliderTag = "camera_diameter_slider"
                )
                HorizontalDivider(color = dividerColor)
                WavySettingRow(
                    label = "Camera Left / Right",
                    valueText = formatOffsetDp(state.cameraCutout.offsetXDp),
                    value = state.cameraCutout.offsetXDp,
                    valueRange = CameraCutoutConfig.MIN_OFFSET_X_DP..CameraCutoutConfig.MAX_OFFSET_X_DP,
                    step = 1f,
                    activeColor = OrbitColors.Honey,
                    enabled = !locked,
                    onValueChange = onCameraOffsetXChange,
                    onDecrement = { onCameraOffsetXChange((state.cameraCutout.offsetXDp - 1f).coerceAtLeast(CameraCutoutConfig.MIN_OFFSET_X_DP)) },
                    onIncrement = { onCameraOffsetXChange((state.cameraCutout.offsetXDp + 1f).coerceAtMost(CameraCutoutConfig.MAX_OFFSET_X_DP)) },
                    sliderTag = "camera_offset_x_slider"
                )
                HorizontalDivider(color = dividerColor)
                WavySettingRow(
                    label = "Camera Top / Bottom",
                    valueText = formatOffsetDp(state.cameraCutout.offsetYDp),
                    value = state.cameraCutout.offsetYDp,
                    valueRange = CameraCutoutConfig.MIN_OFFSET_Y_DP..CameraCutoutConfig.MAX_OFFSET_Y_DP,
                    step = 1f,
                    activeColor = OrbitColors.Azure,
                    enabled = !locked,
                    onValueChange = onCameraOffsetYChange,
                    onDecrement = { onCameraOffsetYChange((state.cameraCutout.offsetYDp - 1f).coerceAtLeast(CameraCutoutConfig.MIN_OFFSET_Y_DP)) },
                    onIncrement = { onCameraOffsetYChange((state.cameraCutout.offsetYDp + 1f).coerceAtMost(CameraCutoutConfig.MAX_OFFSET_Y_DP)) },
                    sliderTag = "camera_offset_y_slider"
                )
            }
        }

        // 2. Size
        CollapsibleDrawerCard(
            title = "Size",
            summaryText = "",
            expanded = openSection == SettingsSection.SIZE,
            onToggle = {
                openSection = if (openSection == SettingsSection.SIZE) null else SettingsSection.SIZE
            },
            headerTag = "drawer_size",
            usePencilIcon = true,
            leadingIcon = Icons.Rounded.AspectRatio,
            iconTint = OrbitColors.Honey
        ) {
            WavySettingRow(
                label = "Width",
                valueText = "${cfg.widthPercent}%",
                value = cfg.widthPercent.toFloat(),
                valueRange = IslandAppearanceConfig.MIN_WIDTH_PERCENT.toFloat()..IslandAppearanceConfig.MAX_WIDTH_PERCENT.toFloat(),
                step = 5f,
                activeColor = OrbitColors.Honey,
                enabled = !locked,
                onValueChange = { onWidthPercentChange(it.roundToInt()) },
                onDecrement = { onWidthPercentChange((cfg.widthPercent - 5).coerceAtLeast(IslandAppearanceConfig.MIN_WIDTH_PERCENT)) },
                onIncrement = { onWidthPercentChange((cfg.widthPercent + 5).coerceAtMost(IslandAppearanceConfig.MAX_WIDTH_PERCENT)) },
                sliderTag = "capsule_width_slider"
            )
            HorizontalDivider(color = dividerColor)
            WavySettingRow(
                label = "Height",
                valueText = "${cfg.compactHeightDp} dp",
                value = cfg.compactHeightDp.toFloat(),
                valueRange = IslandAppearanceConfig.MIN_COMPACT_HEIGHT_DP.toFloat()..IslandAppearanceConfig.MAX_COMPACT_HEIGHT_DP.toFloat(),
                step = 1f,
                activeColor = OrbitColors.Mint,
                enabled = !locked,
                onValueChange = { onCompactHeightChange(it.roundToInt()) },
                onDecrement = { onCompactHeightChange((cfg.compactHeightDp - 1).coerceAtLeast(IslandAppearanceConfig.MIN_COMPACT_HEIGHT_DP)) },
                onIncrement = { onCompactHeightChange((cfg.compactHeightDp + 1).coerceAtMost(IslandAppearanceConfig.MAX_COMPACT_HEIGHT_DP)) },
                sliderTag = "compact_height_slider"
            )
        }

        // 3. Visibility (including Auto-close, Hide while charging, Low battery alerts, Auto-hide on low battery)
        val t = state.eventToggles
        CollapsibleDrawerCard(
            title = "Visibility",
            summaryText = "",
            expanded = openSection == SettingsSection.VISIBILITY,
            onToggle = {
                openSection = if (openSection == SettingsSection.VISIBILITY) null else SettingsSection.VISIBILITY
            },
            headerTag = "drawer_visibility_rules",
            usePencilIcon = true,
            leadingIcon = Icons.Rounded.VisibilityOff,
            iconTint = OrbitColors.Coral
        ) {
            WavySettingRow(
                label = "Auto-Close After",
                valueText = if (cfg.autoCollapseSeconds == 0) "Off" else "${cfg.autoCollapseSeconds}s",
                value = cfg.autoCollapseSeconds.toFloat(),
                valueRange = 0f..IslandAppearanceConfig.MAX_AUTO_COLLAPSE_SECONDS.toFloat(),
                step = 1f,
                activeColor = OrbitColors.Honey,
                enabled = !locked,
                onValueChange = { onAutoCollapseChange(it.roundToInt()) },
                onDecrement = { onAutoCollapseChange((cfg.autoCollapseSeconds - 1).coerceAtLeast(0)) },
                onIncrement = { onAutoCollapseChange((cfg.autoCollapseSeconds + 1).coerceAtMost(IslandAppearanceConfig.MAX_AUTO_COLLAPSE_SECONDS)) },
                sliderTag = "auto_collapse_slider"
            )
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hide in Fullscreen",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = cfg.hideInFullscreen,
                    enabled = !locked,
                    onCheckedChange = onHideInFullscreenChange
                )
            }
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hide Open App's Activity",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = t.hideActiveAppActivity,
                    enabled = !locked,
                    onCheckedChange = { onEventTogglesChange(t.copy(hideActiveAppActivity = it)) }
                )
            }
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = OrbitColors.Mint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Hide While Charging",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = titleColor
                    )
                }
                Switch(
                    checked = cfg.chargingDisplayMode == ChargingDisplayMode.BRIEF_5S,
                    enabled = !locked,
                    onCheckedChange = { hideWhileCharging ->
                        onChargingDisplayModeChange(
                            if (hideWhileCharging) ChargingDisplayMode.BRIEF_5S else ChargingDisplayMode.ALWAYS_WHILE_CHARGING
                        )
                    }
                )
            }
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryAlert,
                        contentDescription = null,
                        tint = OrbitColors.Coral,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Low Battery Alerts",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = titleColor
                    )
                }
                Switch(
                    checked = t.lowBatteryEnabled,
                    enabled = !locked,
                    onCheckedChange = { onEventTogglesChange(t.copy(lowBatteryEnabled = it)) }
                )
            }
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Auto-Hide on Low Battery",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = cfg.autoHideOnLowBattery,
                    enabled = !locked,
                    onCheckedChange = onAutoHideOnLowBatteryChange
                )
            }
            HorizontalDivider(color = dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !locked, role = Role.Button) { showHiddenAppsDialog = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hide in Selected Apps",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = titleColor
                    )
                    val hiddenCount = t.hiddenOverlayPackages.size
                    Text(
                        text = if (hiddenCount == 0) "None" else "$hiddenCount selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = mutedColor
                )
            }
        }

        // 4. Backup & Restore (Export / Import all settings & data)
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(pillTrackBg)
                        .border(1.dp, chipBorder, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) {
                            exportLauncher.launch("orbit-settings.json")
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                        .testTag("export_settings_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = OrbitColors.Mint,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Export",
                        color = titleColor,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(pillTrackBg)
                        .border(1.dp, chipBorder, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) {
                            importLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                        .testTag("import_settings_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = null,
                        tint = OrbitColors.Honey,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Import",
                        color = titleColor,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/Shivamkhator/orbit/blob/main/README.md")
                        )
                        runCatching { context.startActivity(intent) }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("check_updates_button"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(OrbitColors.Mint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = OrbitColors.Mint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Check for Updates",
                        color = titleColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open README on GitHub",
                    tint = mutedColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(92.dp))
    }

    if (showHiddenAppsDialog) {
        AppFilterDialog(
            title = "Hide in Apps",
            installedApps = installedApps,
            selectedPackages = state.eventToggles.hiddenOverlayPackages,
            allowlistMode = null,
            onAllowlistModeChange = null,
            onTogglePackage = onToggleHiddenOverlayPackage,
            onDismiss = { showHiddenAppsDialog = false }
        )
    }
}

@Composable
private fun CenteredSymbolPill(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) OrbitColors.Honey else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) {
                OrbitColors.HoneyDarkText
            } else if (isDark) {
                Color.White.copy(alpha = 0.78f)
            } else {
                Color(0xFF646C7C)
            },
            modifier = Modifier.size(17.dp)
        )
    }
}

private fun formatOffsetDp(value: Float): String {
    val rounded = value.roundToInt()
    return when {
        rounded > 0 -> "+${rounded} dp"
        else -> "${rounded} dp"
    }
}
