package com.orbit.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.designsystem.OrbitTheme
import com.orbit.app.ui.AppearanceScreen
import com.orbit.app.ui.EventsScreen
import com.orbit.app.ui.MainViewModel
import com.orbit.app.ui.PermissionsScreen
import dagger.hilt.android.AndroidEntryPoint

private enum class AppTab(val label: String, val tag: String) {
    EVENTS("Orbit", "tab_events"),
    APPEARANCE("Style", "tab_appearance")
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val openShortcutPickerSignal = mutableIntStateOf(0)
    private val openShortcutsDrawerSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)
        consumeLaunchIntent(intent)
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val isDark = uiState.appearanceConfig.darkThemeEnabled

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.BLACK)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.BLACK)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            val allPermissionsComplete = uiState.permissions.isEssentialReady &&
                uiState.permissions.batteryOptimizationIgnored
            var onboardingDone by rememberSaveable { mutableStateOf(allPermissionsComplete) }
            val tabs = AppTab.entries
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })

            val shortcutSignal = openShortcutPickerSignal.intValue
            val shortcutsDrawerSignal = openShortcutsDrawerSignal.intValue
            LaunchedEffect(shortcutSignal, shortcutsDrawerSignal, allPermissionsComplete) {
                if ((shortcutSignal > 0 || shortcutsDrawerSignal > 0) &&
                    allPermissionsComplete &&
                    pagerState.currentPage != 0
                ) {
                    pagerState.animateScrollToPage(0)
                }
            }

            BackHandler(enabled = allPermissionsComplete && pagerState.currentPage != 0) {
                scope.launch { pagerState.animateScrollToPage(0) }
            }

            val selectedTab = tabs.getOrElse(pagerState.currentPage) { AppTab.EVENTS }

            OrbitTheme(darkTheme = isDark) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isDark) Color.Black else Color(0xFFF6F7F9))
                        .statusBarsPadding()
                ) {
                    if (!allPermissionsComplete || !onboardingDone) {
                        PermissionsScreen(
                            permissions = uiState.permissions,
                            onRequestAccessibilityOverlay = ::openAccessibilitySettings,
                            onRequestOverlayPermission = ::openOverlaySettings,
                            onRequestMediaAccess = ::openNotificationListenerSettings,
                            onRequestBatteryOptimization = ::openBatteryOptimizationSettings,
                            onImportSettings = viewModel::importSettingsJson,
                            onFinishOnboarding = { onboardingDone = true }
                        )
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { pageIndex ->
                            when (tabs[pageIndex]) {
                                AppTab.EVENTS -> EventsScreen(
                                    state = uiState,
                                    installedApps = installedApps,
                                    openShortcutPickerSignal = shortcutSignal,
                                    openShortcutsDrawerSignal = shortcutsDrawerSignal,
                                    onToggleOverlay = viewModel::setOverlayEnabled,
                                    onToggleFlashlight = viewModel::toggleFlashlight,
                                    onFlashlightBrightnessChange = viewModel::setFlashlightBrightness,
                                    onChargingDisplayModeChange = viewModel::updateChargingDisplayMode,
                                    onEventTogglesChange = viewModel::updateEventToggles,
                                    onMovePriority = viewModel::movePriorityItem,
                                    onResetPriority = viewModel::resetPriorityOrder,
                                    onNotificationAllowlistModeChange = viewModel::setNotificationAllowlistMode,
                                    onToggleFilteredNotificationPackage = viewModel::toggleFilteredNotificationPackage,
                                    onTogglePetShortcut = viewModel::togglePetShortcut,
                                    onClearPetShortcuts = viewModel::clearPetShortcuts
                                )
                                AppTab.APPEARANCE -> AppearanceScreen(
                                    state = uiState,
                                    installedApps = installedApps,
                                    onHorizontalOffsetChange = viewModel::updateHorizontalOffset,
                                    onVerticalOffsetChange = viewModel::updateVerticalOffset,
                                    onLandscapeHorizontalOffsetChange = viewModel::updateLandscapeHorizontalOffset,
                                    onLandscapeVerticalOffsetChange = viewModel::updateLandscapeVerticalOffset,
                                    onExpandedHorizontalOffsetChange = viewModel::updateExpandedHorizontalOffset,
                                    onExpandedVerticalOffsetChange = viewModel::updateExpandedVerticalOffset,
                                    onResetPosition = viewModel::resetPositionOffset,
                                    onWidthPercentChange = viewModel::updateWidthPercent,
                                    onCompactHeightChange = viewModel::updateCompactHeightDp,
                                    onExpandedWidthDpChange = viewModel::updateExpandedWidthDp,
                                    onExpandedHeightDpChange = viewModel::updateExpandedHeightDp,
                                    onAutoCollapseChange = viewModel::updateAutoCollapseSeconds,
                                    onLockToCameraOrientationChange = viewModel::updateLockToCameraOrientation,
                                    onHideInFullscreenChange = viewModel::updateHideInFullscreen,
                                    onHideOnLockScreenChange = viewModel::updateHideOnLockScreen,
                                    onAppearanceLockedChange = viewModel::updateAppearanceLocked,
                                    onToggleHiddenOverlayPackage = viewModel::toggleHiddenOverlayPackage,
                                    onCameraEnabledChange = viewModel::updateCameraEnabled,
                                    onCameraDiameterChange = viewModel::updateCameraDiameterDp,
                                    onCameraOffsetXChange = viewModel::updateCameraOffsetXDp,
                                    onCameraOffsetYChange = viewModel::updateCameraOffsetYDp,
                                    onAutoDetectCamera = viewModel::autoDetectCameraCutout,
                                    onResetCamera = viewModel::resetCameraCutout,
                                    onGestureConfigChange = viewModel::updateGestureConfig,
                                    onDarkThemeChange = viewModel::updateDarkThemeEnabled,
                                    onAutoHideOnLowBatteryChange = viewModel::updateAutoHideOnLowBattery,
                                    onChargingDisplayModeChange = viewModel::updateChargingDisplayMode,
                                    onEventTogglesChange = viewModel::updateEventToggles,
                                    onExportSettings = viewModel::exportSettingsJson,
                                    onImportSettings = viewModel::importSettingsJson,
                                    onResetAppearance = viewModel::resetAppearanceConfig
                                )
                            }
                        }

                        OrbitFloatingPillBar(
                            selected = selectedTab,
                            tabs = tabs,
                            isAppearanceLocked = uiState.appearanceConfig.isAppearanceLocked,
                            onSelect = { tab ->
                                val idx = tabs.indexOf(tab)
                                if (idx >= 0) {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                            },
                            onToggleAppearanceLock = {
                                val nextLocked = !uiState.appearanceConfig.isAppearanceLocked
                                viewModel.updateAppearanceLocked(nextLocked)
                                Toast.makeText(
                                    this@MainActivity,
                                    if (nextLocked) "Settings locked" else "Settings unlocked",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 14.dp)
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeLaunchIntent(intent)
    }

    private fun consumeLaunchIntent(launchIntent: Intent?) {
        if (launchIntent?.getBooleanExtra(EXTRA_OPEN_SHORTCUT_PICKER, false) == true) {
            openShortcutPickerSignal.intValue += 1
            launchIntent.removeExtra(EXTRA_OPEN_SHORTCUT_PICKER)
        }
        if (launchIntent?.getBooleanExtra(EXTRA_OPEN_SHORTCUTS_DRAWER, false) == true) {
            openShortcutsDrawerSignal.intValue += 1
            launchIntent.removeExtra(EXTRA_OPEN_SHORTCUTS_DRAWER)
        }
    }

    companion object {
        const val EXTRA_OPEN_SHORTCUT_PICKER = "extra_open_shortcut_picker"
        const val EXTRA_OPEN_SHORTCUTS_DRAWER = "extra_open_shortcuts_drawer"
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
        viewModel.refreshHomeWidgetState()
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun openNotificationListenerSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun openBatteryOptimizationSettings() {
        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

@Composable
private fun OrbitFloatingPillBar(
    selected: AppTab,
    tabs: List<AppTab>,
    isAppearanceLocked: Boolean,
    onSelect: (AppTab) -> Unit,
    onToggleAppearanceLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .shadow(18.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
            .clip(CircleShape)
            .background(Color(0xFF1C1E24))
            .border(1.dp, Color(0x1EFFFFFF), CircleShape)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                val icon = when (tab) {
                    AppTab.EVENTS -> Icons.Rounded.Home
                    AppTab.APPEARANCE -> Icons.Rounded.Settings
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else Color.Transparent)
                        .semantics { contentDescription = tab.label }
                        .pointerInput(tab, isSelected) {
                            detectTapGestures(
                                onTap = { onSelect(tab) },
                                onDoubleTap = {
                                    if (tab == AppTab.APPEARANCE && isSelected) {
                                        onToggleAppearanceLock()
                                    } else {
                                        onSelect(tab)
                                    }
                                },
                                onLongPress = {
                                    if (tab == AppTab.APPEARANCE && isSelected) {
                                        onToggleAppearanceLock()
                                    }
                                }
                            )
                        }
                        .testTag(tab.tag),
                    contentAlignment = Alignment.Center
                ) {
                    val iconTint = when {
                        tab == AppTab.APPEARANCE && isAppearanceLocked -> Color(0xFF6B7280)
                        isSelected -> Color(0xFF14161B)
                        else -> Color(0xFF9EA4B3)
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
