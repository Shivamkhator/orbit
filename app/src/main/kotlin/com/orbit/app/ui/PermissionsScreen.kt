package com.orbit.app.ui

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.model.OverlayPermissionState
import com.orbit.app.core.overlay.OrbitLogoGlyph
import kotlinx.coroutines.launch

private data class OnboardingStepSpec(
    val title: String,
    val subtitle: String,
    val ctaText: String,
    val buttonTag: String,
    val icon: ImageVector,
    val accentColor: Color,
    val helperNote: String? = null,
    val onPrimary: () -> Unit
)

/**
 * 7-step guided onboarding flow (Step 1 is app install, so UI starts at Step 2 of 7):
 * 2. Welcome -> 3. Overlay -> 4. Accessibility -> 5. Notifications -> 6. Battery -> 7. Import Settings
 */
@Composable
fun PermissionsScreen(
    permissions: OverlayPermissionState,
    onRequestAccessibilityOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestMediaAccess: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onImportSettings: suspend (String) -> Boolean,
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = if (isDark) Color(0xFF000000) else Color(0xFFF6F7F9)
    val cardBg = if (isDark) Color(0xFF101217) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color(0xFF1F232C) else Color(0xFFE6E9EF)
    val titleColor = if (isDark) Color.White else Color(0xFF111318)
    val subtitleColor = if (isDark) Color(0xFF9EA4B3) else Color(0xFF646C7C)

    var stepIndex by rememberSaveable { mutableIntStateOf(0) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val ok = !json.isNullOrBlank() && onImportSettings(json)
            Toast.makeText(
                context,
                if (ok) "Settings imported" else "Invalid settings file",
                Toast.LENGTH_SHORT
            ).show()
            if (ok) {
                onFinishOnboarding()
            }
        }
    }

    // Auto-advance permission steps (UI steps 3..6, zero-indexed 1..4) as soon as granted
    LaunchedEffect(
        stepIndex,
        permissions.canDrawOverlays,
        permissions.accessibilityOverlayEnabled,
        permissions.notificationListenerEnabled,
        permissions.batteryOptimizationIgnored
    ) {
        when (stepIndex) {
            1 -> if (permissions.canDrawOverlays) stepIndex = 2
            2 -> if (permissions.accessibilityOverlayEnabled) stepIndex = 3
            3 -> if (permissions.notificationListenerEnabled) stepIndex = 4
            4 -> if (permissions.batteryOptimizationIgnored) stepIndex = 5
        }
    }

    val steps = listOf(
        OnboardingStepSpec(
            title = "Welcome to Orbit",
            subtitle = "Your Dynamic Island on Android, private and on-device.",
            ctaText = "Get Started",
            buttonTag = "onboarding_start_button",
            icon = Icons.Rounded.AutoAwesome,
            accentColor = OrbitColors.Mint,
            onPrimary = { stepIndex = 1 }
        ),
        OnboardingStepSpec(
            title = "Overlay Window",
            subtitle = "Float smoothly over apps and lock screen.",
            ctaText = if (permissions.canDrawOverlays) "Continue" else "Allow Overlay",
            buttonTag = "grant_overlay_button",
            icon = Icons.Rounded.Layers,
            accentColor = OrbitColors.Honey,
            onPrimary = {
                if (permissions.canDrawOverlays) stepIndex = 2 else onRequestOverlayPermission()
            }
        ),
        OnboardingStepSpec(
            title = "Orbital Path",
            subtitle = "Anchor Orbit cleanly above your status bar.",
            ctaText = if (permissions.accessibilityOverlayEnabled) "Continue" else "Allow Accessibility",
            buttonTag = "grant_accessibility_button",
            icon = Icons.Rounded.AccessibilityNew,
            accentColor = Color(0xFF38BDF8),
            onPrimary = {
                if (permissions.accessibilityOverlayEnabled) stepIndex = 3 else onRequestAccessibilityOverlay()
            }
        ),
        OnboardingStepSpec(
            title = "Live Events",
            subtitle = "Show media, calls, timers, and messages.",
            ctaText = if (permissions.notificationListenerEnabled) "Continue" else "Allow Notifications",
            buttonTag = "grant_media_button",
            icon = Icons.Rounded.NotificationsActive,
            accentColor = OrbitColors.Azure,
            onPrimary = {
                if (permissions.notificationListenerEnabled) stepIndex = 4 else onRequestMediaAccess()
            }
        ),
        OnboardingStepSpec(
            title = "Background Sync",
            subtitle = "Keep live events running without pauses.",
            ctaText = if (permissions.batteryOptimizationIgnored) "Continue" else "Allow Unrestricted",
            buttonTag = "grant_battery_button",
            icon = Icons.Rounded.BatteryChargingFull,
            accentColor = OrbitColors.Mint,
            helperNote = oemSurvivalTip(),
            onPrimary = {
                if (permissions.batteryOptimizationIgnored) stepIndex = 5 else onRequestBatteryOptimization()
            }
        ),
        OnboardingStepSpec(
            title = "Import Settings",
            subtitle = "Have an Orbit backup file? Restore it now or start fresh.",
            ctaText = "Import Settings",
            buttonTag = "onboarding_import_button",
            icon = Icons.Rounded.FileUpload,
            accentColor = OrbitColors.Mint,
            onPrimary = { importLauncher.launch(arrayOf("application/json", "*/*")) }
        )
    )

    val currentStep = steps[stepIndex.coerceIn(0, steps.lastIndex)]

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
                    text = "Step ${stepIndex + 2} of 7".uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = currentStep.accentColor
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(CircleShape)
                            .background(currentStep.accentColor.copy(alpha = if (isDark) 0.12f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(currentStep.accentColor.copy(alpha = if (isDark) 0.22f else 0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (stepIndex == 0) {
                                OrbitLogoGlyph(
                                    size = 46.dp,
                                    ringColor = if (isDark) Color.White else Color(0xFF14161B),
                                    dotColor = OrbitColors.Mint
                                )
                            } else {
                                Icon(
                                    imageVector = currentStep.icon,
                                    contentDescription = currentStep.title,
                                    tint = currentStep.accentColor,
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = currentStep.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = currentStep.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = subtitleColor,
                            textAlign = TextAlign.Center
                        )
                        if (currentStep.helperNote != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDark) Color(0xFF171A22) else Color(0xFFF3F5F8),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                Text(
                                    text = currentStep.helperNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subtitleColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = currentStep.onPrimary,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Color.White else Color(0xFF181A20),
                            contentColor = if (isDark) Color(0xFF111318) else Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag(currentStep.buttonTag)
                    ) {
                        Text(
                            text = currentStep.ctaText,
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

                    if (stepIndex == 5) {
                        TextButton(onClick = onFinishOnboarding) {
                            Text(
                                text = "Skip & Finish",
                                color = subtitleColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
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
