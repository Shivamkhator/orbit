package com.orbit.app.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.model.OverlayPermissionState

private data class PermissionOnboardingPage(
    val title: String,
    val subtitle: String,
    val ctaText: String,
    val buttonTag: String,
    val icon: ImageVector,
    val accentColor: Color,
    val granted: Boolean,
    val helperNote: String? = null,
    val onGrant: () -> Unit
)

/**
 * Non-swipeable permissions onboarding flow showing only pending permissions.
 * Automatically advances to the next pending permission when granted.
 */
@Composable
fun PermissionsScreen(
    permissions: OverlayPermissionState,
    onRequestAccessibilityOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestMediaAccess: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = if (isDark) Color(0xFF000000) else Color(0xFFF6F7F9)
    val cardBg = if (isDark) Color(0xFF101217) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color(0xFF1F232C) else Color(0xFFE6E9EF)
    val titleColor = if (isDark) Color.White else Color(0xFF111318)
    val subtitleColor = if (isDark) Color(0xFF9EA4B3) else Color(0xFF646C7C)

    val allPages = listOf(
        PermissionOnboardingPage(
            title = "Orbital Path",
            subtitle = "Anchor Orbit cleanly above your status bar.",
            ctaText = "Allow Accessibility",
            buttonTag = "grant_accessibility_button",
            icon = Icons.Rounded.AccessibilityNew,
            accentColor = Color(0xFF38BDF8),
            granted = permissions.accessibilityOverlayEnabled,
            onGrant = onRequestAccessibilityOverlay
        ),
        PermissionOnboardingPage(
            title = "Overlay Window",
            subtitle = "Float smoothly over apps and lock screen.",
            ctaText = "Allow Overlay",
            buttonTag = "grant_overlay_button",
            icon = Icons.Rounded.Layers,
            accentColor = OrbitColors.Honey,
            granted = permissions.canDrawOverlays,
            onGrant = onRequestOverlayPermission
        ),
        PermissionOnboardingPage(
            title = "Live Events",
            subtitle = "Show media, calls, timers, and messages.",
            ctaText = "Allow Notifications",
            buttonTag = "grant_media_button",
            icon = Icons.Rounded.NotificationsActive,
            accentColor = OrbitColors.Azure,
            granted = permissions.notificationListenerEnabled,
            onGrant = onRequestMediaAccess
        ),
        PermissionOnboardingPage(
            title = "Background Sync",
            subtitle = "Keep live events running without pauses.",
            ctaText = "Allow Unrestricted",
            buttonTag = "grant_battery_button",
            icon = Icons.Rounded.BatteryChargingFull,
            accentColor = OrbitColors.Mint,
            granted = permissions.batteryOptimizationIgnored,
            helperNote = oemSurvivalTip(),
            onGrant = onRequestBatteryOptimization
        )
    )

    val pendingPages = allPages.filter { !it.granted }
    val page = pendingPages.firstOrNull() ?: return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(32.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Step 1 of ${pendingPages.size}".uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = page.accentColor
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(CircleShape)
                            .background(page.accentColor.copy(alpha = if (isDark) 0.12f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(page.accentColor.copy(alpha = if (isDark) 0.22f else 0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = page.icon,
                                contentDescription = page.title,
                                tint = page.accentColor,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = page.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = subtitleColor,
                            textAlign = TextAlign.Center
                        )
                        if (page.helperNote != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDark) Color(0xFF171A22) else Color(0xFFF3F5F8),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                Text(
                                    text = page.helperNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subtitleColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = page.onGrant,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) Color.White else Color(0xFF181A20),
                        contentColor = if (isDark) Color(0xFF111318) else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag(page.buttonTag)
                ) {
                    Text(
                        text = page.ctaText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun oemSurvivalTip(): String {
    val manufacturer = Build.MANUFACTURER.orEmpty()
    val lower = manufacturer.lowercase()
    return when {
        lower.contains("xiaomi") || lower.contains("redmi") || lower.contains("poco") ->
            "Xiaomi / HyperOS: Enable Autostart in App Info and set Battery to No restrictions."
        lower.contains("samsung") ->
            "Samsung One UI: Set Battery to Unrestricted and exclude Orbit from Sleeping apps."
        lower.contains("oppo") || lower.contains("realme") || lower.contains("oneplus") ->
            "ColorOS / OxygenOS: Allow Background activity and Auto-launch in Battery settings."
        lower.contains("vivo") || lower.contains("iqoo") ->
            "FuntouchOS / OriginOS: Allow High background power usage and Autostart in iManager."
        else ->
            "Keep background use unrestricted so Android does not pause Orbital Path."
    }
}
