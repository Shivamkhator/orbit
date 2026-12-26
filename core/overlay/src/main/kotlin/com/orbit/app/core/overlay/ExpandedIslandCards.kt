package com.orbit.app.core.overlay

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.designsystem.RulerTickSlider
import com.orbit.app.core.designsystem.WavySlider
import com.orbit.app.core.model.ActivityId
import com.orbit.app.core.model.CallActivityPayload
import com.orbit.app.core.model.ChargingActivityPayload
import com.orbit.app.core.model.ClockActivityPayload
import com.orbit.app.core.model.FlashlightActivityPayload
import com.orbit.app.core.model.IslandAppearanceConfig
import com.orbit.app.core.model.LiveActivity
import com.orbit.app.core.model.MediaActivityPayload
import com.orbit.app.core.model.NavigationActivityPayload
import com.orbit.app.core.model.NotificationActivityPayload
import com.orbit.app.core.model.OrbitQuickAction
import com.orbit.app.core.model.ProgressActivityPayload
import com.orbit.app.core.model.ScreenRecordActivityPayload
import com.orbit.app.core.model.SystemAlertPayload
import com.orbit.app.core.model.SystemAlertType
import com.orbit.app.core.model.TodoActivityPayload
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun ExpandedSingleActivityRouter(
    activity: LiveActivity,
    mediaArtwork: Bitmap?,
    topPadding: Dp,
    isStackedCard: Boolean,
    onCollapse: () -> Unit,
    onOpenApp: () -> Unit,
    onInteraction: () -> Unit,
    onDismissActivity: (ActivityId) -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onFlashlightToggle: () -> Unit,
    onFlashlightBrightnessChange: (Int) -> Unit,
    onFlashlightTurnOff: () -> Unit,
    onNotificationOpen: (String) -> Unit,
    onNotificationAction: (String, String, String?) -> Unit,
    onCopyOtp: (String) -> Unit,
    onTextInputFocusChanged: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val cardModifier = if (isStackedCard) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
    when (classifyActivity(activity)) {
        IslandVisualTarget.CALL -> activity.call?.let {
            ExpandedCallBody(
                call = it,
                topPadding = topPadding,
                onOpen = {
                    if (it.notificationKey.isNotBlank()) onNotificationOpen(it.notificationKey)
                    else onOpenApp()
                },
                onAction = { actionId ->
                    onInteraction()
                    onNotificationAction(it.notificationKey, actionId, null)
                },
                onCollapse = onCollapse,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.NOTIFICATION -> Unit
        IslandVisualTarget.SCREEN_RECORD -> activity.screenRecord?.let {
            ExpandedScreenRecordBody(
                record = it,
                topPadding = topPadding,
                onAction = { actionId ->
                    onInteraction()
                    onNotificationAction(it.notificationKey, actionId, null)
                },
                onDiscard = {
                    onInteraction()
                    val discardAction = it.actions.firstOrNull { act ->
                        act.title.contains("discard", ignoreCase = true) ||
                            act.title.contains("delete", ignoreCase = true) ||
                            act.title.contains("cancel", ignoreCase = true)
                    }
                    if (discardAction != null && it.notificationKey.isNotBlank()) {
                        onNotificationAction(it.notificationKey, discardAction.id, null)
                    }
                    onDismissActivity(activity.id)
                    onCollapse()
                },
                onSave = {
                    onInteraction()
                    val saveAction = it.actions.firstOrNull { act ->
                        act.title.contains("save", ignoreCase = true) ||
                            act.title.contains("stop", ignoreCase = true) ||
                            act.title.contains("done", ignoreCase = true) ||
                            act.title.contains("finish", ignoreCase = true)
                    }
                    if (saveAction != null && it.notificationKey.isNotBlank()) {
                        onNotificationAction(it.notificationKey, saveAction.id, null)
                    }
                    onDismissActivity(activity.id)
                    onCollapse()
                },
                onCollapse = onCollapse,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.MEDIA -> activity.media?.let {
            ExpandedMediaBody(
                media = it,
                artwork = mediaArtwork,
                topPadding = topPadding,
                onHeaderTap = onCollapse,
                onHeaderHold = onOpenApp,
                onInteraction = onInteraction,
                onMediaPrev = { onInteraction(); onMediaPrev() },
                onMediaPlayPause = { onInteraction(); onMediaPlayPause() },
                onMediaNext = { onInteraction(); onMediaNext() },
                onMediaSeek = { pos -> onInteraction(); onMediaSeek(pos) },
                onCollapse = onCollapse,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.NAVIGATION -> activity.navigation?.let {
            ExpandedNavigationBody(
                nav = it,
                topPadding = topPadding,
                onHeaderTap = onCollapse,
                onHeaderHold = {
                    if (it.notificationKey.isNotBlank()) onNotificationOpen(it.notificationKey)
                    else onOpenApp()
                },
                onCollapse = onCollapse,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.CLOCK -> activity.clock?.let {
            ExpandedClockBody(
                clock = it,
                topPadding = topPadding,
                onAction = { actionId ->
                    onInteraction()
                    onNotificationAction(it.notificationKey, actionId, null)
                },
                onCollapse = onCollapse,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.PROGRESS -> activity.progress?.let {
            ExpandedProgressBody(
                progress = it,
                topPadding = topPadding,
                onOpen = {
                    if (it.notificationKey.isNotBlank()) onNotificationOpen(it.notificationKey)
                    else onOpenApp()
                },
                onCollapse = onCollapse,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.FLASHLIGHT -> activity.flashlight?.let {
            ExpandedFlashlightBody(
                flashlight = it,
                topPadding = topPadding,
                onHeaderTap = onCollapse,
                onTogglePower = { onInteraction(); onFlashlightToggle() },
                onBrightnessChange = { v -> onInteraction(); onFlashlightBrightnessChange(v) },
                onTurnOff = { onInteraction(); onFlashlightTurnOff() },
                modifier = cardModifier
            )
        }
        IslandVisualTarget.CHARGING -> activity.charging?.let {
            ExpandedChargingBody(
                charging = it,
                topPadding = topPadding,
                onOpenBatterySettings = onOpenBatterySettings,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.SYSTEM_ALERT -> activity.systemAlert?.let {
            ExpandedSystemAlertBody(
                alert = it,
                topPadding = topPadding,
                onInteraction = onInteraction,
                onCollapse = onCollapse,
                modifier = cardModifier
            )
        }
        IslandVisualTarget.TODO -> Unit
        IslandVisualTarget.IDLE -> Unit
    }
}

@Composable
internal fun ExpandedShortcutsBody(
    shortcutPackages: List<String>,
    topPadding: Dp,
    onLaunchShortcut: (String) -> Unit,
    onCollapse: () -> Unit,
    onOpenShortcutPicker: () -> Unit = {}
) {
    val context = LocalContext.current
    val cachedIcons = remember(shortcutPackages) {
        shortcutPackages.take(IslandAppearanceConfig.MAX_PET_SHORTCUTS).map { pkg ->
            pkg to AppShortcutIconCache.getCachedIcon(context, pkg)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (cachedIcons.isEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) {
                            onOpenShortcutPicker()
                            onCollapse()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pick Shortcuts",
                        color = IosMutedGray,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                @Composable
                fun renderShortcutTile(pkg: String, iconBitmap: androidx.compose.ui.graphics.ImageBitmap?) {
                    val quickAction = OrbitQuickAction.fromShortcutKey(pkg)
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (quickAction != null) Color(0xFF1A1E28) else Color.Transparent)
                            .clickable(role = Role.Button) { onLaunchShortcut(pkg) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (quickAction != null) {
                            val (qIcon, qTint) = when (quickAction) {
                                OrbitQuickAction.QR_SCANNER -> Icons.Rounded.QrCodeScanner to Color.White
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
                            Icon(
                                imageVector = qIcon,
                                contentDescription = quickAction.label,
                                tint = qTint,
                                modifier = Modifier.size(28.dp)
                            )
                        } else if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = pkg,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            Text(
                                text = pkg.substringAfterLast('.').take(1).uppercase(),
                                color = TealLogoBg,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                cachedIcons.forEach { (pkg, iconBitmap) -> renderShortcutTile(pkg, iconBitmap) }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun ExpandedCallBody(
    call: CallActivityPayload,
    topPadding: Dp,
    onOpen: () -> Unit,
    onAction: (String) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val elapsed = if (call.startElapsedRealtimeMs > 0L) {
        rememberElapsedText(call.startElapsedRealtimeMs, isCountDown = false, isPaused = false)
    } else {
        call.statusText
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpen
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF103025)),
                    contentAlignment = Alignment.Center
                ) {
                    CallPhoneGlyph(color = OrbitColors.Mint, size = 22.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = call.callerName,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (call.startElapsedRealtimeMs <= 0L) {
                        Text(
                            text = elapsed,
                            color = OrbitColors.Mint,
                            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
            if (call.startElapsedRealtimeMs > 0L) {
                StackedTimeDigits(
                    timeText = elapsed,
                    color = OrbitColors.Mint,
                    fontSize = 15.sp
                )
            }
        }

        val context = LocalContext.current
        val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
        var micMuted by remember { mutableStateOf(audioManager?.isMicrophoneMute == true) }
        var speakerOn by remember { mutableStateOf(isSpeakerActive(audioManager)) }
        DisposableEffect(context, audioManager) {
            val muteReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    micMuted = audioManager?.isMicrophoneMute == true
                    speakerOn = isSpeakerActive(audioManager)
                }
            }
            context.registerReceiver(
                muteReceiver,
                IntentFilter(AudioManager.ACTION_MICROPHONE_MUTE_CHANGED),
                Context.RECEIVER_EXPORTED
            )
            val commListener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && audioManager != null) {
                AudioManager.OnCommunicationDeviceChangedListener {
                    speakerOn = isSpeakerActive(audioManager)
                }.also { listener ->
                    runCatching {
                        audioManager.addOnCommunicationDeviceChangedListener(context.mainExecutor, listener)
                    }
                }
            } else null
            onDispose {
                runCatching { context.unregisterReceiver(muteReceiver) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && commListener != null) {
                    runCatching { audioManager?.removeOnCommunicationDeviceChangedListener(commListener) }
                }
            }
        }
        val hasBuiltInMuteAction = call.actions.any {
            val l = it.title.lowercase(Locale.ROOT)
            l.contains("mute") || l.contains("unmute")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!hasBuiltInMuteAction) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (micMuted) Color.White else CircularButtonSurface)
                        .clickable(role = Role.Button) {
                            val next = !micMuted
                            runCatching { audioManager?.isMicrophoneMute = next }
                            micMuted = audioManager?.isMicrophoneMute ?: next
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (micMuted) "Unmute" else "Mute",
                        tint = if (micMuted) Color.Black else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            call.actions.take(if (hasBuiltInMuteAction) 3 else 2).forEach { action ->
                val lower = action.title.lowercase(Locale.ROOT)
                val isNegative = lower.contains("decline") || lower.contains("end") ||
                    lower.contains("hang") || lower.contains("reject")
                val isPositiveCall = lower.contains("answer") || lower.contains("accept")
                val isSpeakerAction = lower.contains("speaker")
                val isMuteAction = lower.contains("mute")
                val actionIcon = when {
                    isNegative -> Icons.Rounded.CallEnd
                    isPositiveCall -> Icons.Rounded.Call
                    isSpeakerAction -> Icons.AutoMirrored.Rounded.VolumeUp
                    isMuteAction -> if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic
                    else -> Icons.Rounded.Call
                }
                val isActiveToggle = (isSpeakerAction && speakerOn) || (isMuteAction && micMuted)
                val bg = when {
                    isNegative -> Color(0xFF451216)
                    isActiveToggle -> Color.White
                    else -> Color(0xFF103025)
                }
                val fg = when {
                    isNegative -> OrbitColors.Coral
                    isActiveToggle -> Color.Black
                    else -> OrbitColors.Mint
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(bg)
                        .clickable(role = Role.Button) { onAction(action.id) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = action.title,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedScreenRecordBody(
    record: ScreenRecordActivityPayload,
    topPadding: Dp,
    onAction: (String) -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (record.isCast) OrbitColors.Azure else OrbitColors.Coral
    val elapsed = rememberElapsedText(record.startElapsedRealtimeMs, isCountDown = false, isPaused = false)
    val waveTransition = rememberInfiniteTransition(label = "micWave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "micPhase"
    )
    Column(
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = topPadding, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (record.isMicRecording) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Recording",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        ScreenRecordGlyph(color = accent, size = 20.dp)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = record.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    if (record.isCast) {
                        Text(
                            text = "Screen active",
                            color = accent,
                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
            if (!record.isCast) {
                StackedTimeDigits(
                    timeText = elapsed,
                    color = accent,
                    fontSize = 15.sp
                )
            }
        }
        if (record.isMicRecording) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            ) {
                val barCount = 28
                val gap = size.width / barCount
                val barWidth = (gap * 0.45f).coerceAtLeast(2.dp.toPx())
                val centerY = size.height * 0.5f
                for (i in 0 until barCount) {
                    val norm = sin(wavePhase + i * 0.55f) * 0.5f + 0.5f
                    val amp = (0.22f + 0.78f * norm) * size.height * 0.85f
                    val x = i * gap + gap * 0.5f
                    drawLine(
                        color = if (i % 3 == 0) accent else Color.White.copy(alpha = 0.78f),
                        start = Offset(x, centerY - amp * 0.5f),
                        end = Offset(x, centerY + amp * 0.5f),
                        strokeWidth = barWidth,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionChipButton(
                    label = "Discard",
                    bg = OrbitColors.Coral.copy(alpha = 0.18f),
                    fg = OrbitColors.Coral,
                    modifier = Modifier.weight(1f),
                    onClick = onDiscard
                )
                ActionChipButton(
                    label = "Save",
                    bg = OrbitColors.Mint.copy(alpha = 0.20f),
                    fg = OrbitColors.Mint,
                    modifier = Modifier.weight(1f),
                    onClick = onSave
                )
            }
        } else if (record.actions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                record.actions.take(2).forEach { action ->
                    ActionChipButton(
                        label = action.title,
                        bg = accent.copy(alpha = 0.18f),
                        fg = accent
                    ) { onAction(action.id) }
                }
            }
        }
    }
}

@Composable
private fun ExpandedMediaBody(
    media: MediaActivityPayload,
    artwork: Bitmap?,
    topPadding: Dp,
    onHeaderTap: () -> Unit,
    onHeaderHold: () -> Unit,
    onInteraction: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val durationMs = media.durationMs
    var livePositionMs by remember(
        media.title,
        media.positionMs,
        media.isPlaying,
        media.lastPositionUpdateElapsedMs
    ) {
        mutableLongStateOf(computeCurrentPositionMs(media))
    }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableStateOf(0f) }

    LaunchedEffect(
        media.title,
        media.isPlaying,
        media.positionMs,
        media.lastPositionUpdateElapsedMs,
        durationMs
    ) {
        livePositionMs = computeCurrentPositionMs(media)
        if (media.isPlaying && durationMs > 0L) {
            while (true) {
                delay(1000L)
                if (!isScrubbing) livePositionMs = computeCurrentPositionMs(media)
            }
        }
    }

    val displayedPositionMs = if (isScrubbing && durationMs > 0L) {
        (scrubFraction * durationMs).toLong()
    } else livePositionMs
    val progressFraction = if (durationMs > 0L) {
        (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onHeaderTap,
                    onLongClick = onHeaderHold
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val context = LocalContext.current
                val mediaAppIcon = remember(media.packageName) {
                    val pkg = media.packageName
                    if (!pkg.isNullOrBlank()) {
                        AppShortcutIconCache.getCachedIcon(context, pkg)
                    } else null
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A1D24)),
                    contentAlignment = Alignment.Center
                ) {
                    if (mediaAppIcon != null) {
                        Image(
                            bitmap = mediaAppIcon,
                            contentDescription = media.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        MusicNoteGlyph(color = WarmEqualizerOrange, size = 22.dp)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = media.title,
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    val primaryArtist = media.artist?.takeIf { it.isNotBlank() }?.let { raw ->
                        raw.split(",", "&", " and ", ignoreCase = true)
                            .firstOrNull()
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?: raw
                    }
                    val meta = listOfNotNull(
                        primaryArtist,
                        media.audioOutputLabel?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    val displayMeta = if (!media.isPlaying && meta.isNotBlank()) "Paused • $meta" else meta
                    if (displayMeta.isNotBlank()) {
                        Text(
                            text = displayMeta,
                            color = IosMutedGray,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            WavySlider(
                value = if (isScrubbing) scrubFraction else progressFraction,
                onValueChange = { frac ->
                    onInteraction()
                    isScrubbing = true
                    scrubFraction = frac
                },
                onValueChangeFinished = {
                    if (durationMs > 0L) {
                        val target = (scrubFraction * durationMs).toLong()
                        livePositionMs = target
                        onMediaSeek(target)
                    }
                    isScrubbing = false
                },
                valueRange = 0f..1f,
                step = 0f,
                enabled = media.canSeek && durationMs > 0L,
                wavyOnDrag = true,
                animateWave = media.isPlaying,
                activeColor = Color.White,
                inactiveColor = Color(0xFF38383A),
                height = 22.dp,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTimeMs(displayedPositionMs),
                    color = IosMutedGray,
                    style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum")
                )
                Text(
                    text = if (durationMs > 0L) formatTimeMs(durationMs) else "--:--",
                    color = IosMutedGray,
                    style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum")
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaIconButton(enabled = media.canSkipPrevious, onClick = onMediaPrev) {
                    PreviousIcon(color = Color.White)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x1FFFFFFF))
                        .clickable(role = Role.Button, onClick = onMediaPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    if (media.isPlaying) PauseIcon(color = Color.White, size = 20.dp)
                    else PlayIcon(color = Color.White, size = 20.dp)
                }
                MediaIconButton(enabled = media.canSkipNext, onClick = onMediaNext) {
                    NextIcon(color = Color.White)
                }
            }
        }

    }
}

@Composable
private fun ExpandedNavigationBody(
    nav: NavigationActivityPayload,
    topPadding: Dp,
    onHeaderTap: () -> Unit,
    onHeaderHold: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onHeaderTap,
                    onLongClick = onHeaderHold
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF103025)),
                contentAlignment = Alignment.Center
            ) {
                NavigationManeuverGlyph(maneuver = nav.maneuver, color = OrbitColors.Mint, size = 24.dp)
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (nav.distanceText.isNotBlank()) {
                    Text(text = nav.distanceText, color = OrbitColors.Mint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = nav.instruction,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        nav.progressFraction?.let { frac ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color(0xFF27272A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(OrbitColors.Mint)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = nav.destinationText.ifBlank { "Active route" },
                color = IosMutedGray,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (nav.etaText.isNotBlank()) {
                Text(
                    text = nav.etaText,
                    color = Color.White,
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                )
            }
        }

    }
}

@Composable
private fun ExpandedClockBody(
    clock: ClockActivityPayload,
    topPadding: Dp,
    onAction: (String) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clockText = rememberTickingClockText(clock)
    Column(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapse
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StackedTimeDigits(
                timeText = clockText,
                color = Color.White,
                fontSize = 24.sp
            )
            Text(
                text = clock.label,
                color = IosMutedGray,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (clock.actions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                clock.actions.take(3).forEach { action ->
                    ActionChipButton(
                        label = action.title,
                        bg = Color(0xFF2B210B),
                        fg = OrbitColors.Honey
                    ) { onAction(action.id) }
                }
            }
        }
    }
}

@Composable
private fun ExpandedProgressBody(
    progress: ProgressActivityPayload,
    topPadding: Dp,
    onOpen: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = if (progress.maxProgress > 0) {
        ((progress.progress * 100f) / progress.maxProgress).roundToInt().coerceIn(0, 100)
    } else 0
    val animatedFill by animateFloatAsState(
        targetValue = if (progress.maxProgress > 0) (pct / 100f) else 0.5f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "deliveryProgress"
    )

    Column(
        modifier = modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapse,
                onLongClick = onOpen
            )
            .padding(start = 20.dp, end = 20.dp, top = topPadding, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = progress.appName,
                    color = WarmEqualizerOrange,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = progress.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (progress.subtitle.isNotBlank()) {
                    Text(
                        text = progress.subtitle,
                        color = IosMutedGray,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (progress.maxProgress > 0) {
                Text(
                    text = "$pct%",
                    color = Color.White,
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(Color(0xFF27272A))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .height(7.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(WarmEqualizerOrange)
            )
        }

    }
}

@Composable
private fun ExpandedFlashlightBody(
    flashlight: FlashlightActivityPayload,
    topPadding: Dp,
    onHeaderTap: () -> Unit,
    onTogglePower: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (flashlight.supportsBrightness) {
            RulerTickSlider(
                value = if (flashlight.isOn) flashlight.brightnessPercent.toFloat() else 0f,
                onValueChange = { onBrightnessChange(it.roundToInt()) },
                valueRange = 0f..100f,
                step = 1f,
                tickCount = 41,
                height = 54.dp,
                activeColor = WarmEqualizerOrange,
                inactiveColor = Color(0xFF3A3A3D),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Spacer(modifier = Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(if (flashlight.isOn) Color(0xFF452809) else Color(0xFF1F232D))
                    .clickable(role = Role.Button) {
                        if (flashlight.isOn) onTurnOff() else onTogglePower()
                    }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (flashlight.isOn) "Turn Off" else "Turn On",
                    color = if (flashlight.isOn) WarmEqualizerOrange else Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = when {
                    !flashlight.isOn -> "Off"
                    flashlight.supportsBrightness && flashlight.brightnessPercent >= 100 -> "Full"
                    flashlight.supportsBrightness -> "${flashlight.brightnessPercent}"
                    else -> "On"
                },
                color = if (flashlight.isOn) WarmEqualizerOrange else IosMutedGray,
                style = TextStyle(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onHeaderTap
                )
            )
        }

    }
}

@Composable
private fun ExpandedChargingBody(
    charging: ChargingActivityPayload,
    topPadding: Dp,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val waveTransition = rememberInfiniteTransition(label = "liquidWave")
    val phase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquidPhase"
    )
    val pct = charging.batteryPercent.coerceIn(0, 100)
    val isFull = pct >= 100
    val wavePrimary = when {
        pct <= 20 -> Color(0xFFE53935)
        isFull -> Color(0xFFE5E7EB)
        else -> Color(0xFF10B981)
    }
    val waveSecondary = when {
        pct <= 20 -> Color(0xFFFF7043)
        isFull -> Color(0xFFFFFFFF)
        else -> Color(0xFF34D399)
    }
    val cardTextColor = if (isFull) Color(0xFF111318) else Color.White

    val voltsText = charging.voltageVolts?.let { String.format(Locale.US, "%.1f V", it) } ?: "-- V"
    val wattsText = charging.watts?.let { String.format(Locale.US, "%.1f W", it) } ?: "-- W"
    val tempText = charging.temperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--°C"

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val baseWaterY = h * 0.42f
            val amp = 8.dp.toPx()

            fun buildWavePath(offsetPhase: Float, yShift: Float): Path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, baseWaterY + yShift)
                var x = 0f
                val step = 6.dp.toPx()
                while (x <= w + step) {
                    val norm = x / w.coerceAtLeast(1f)
                    val y = baseWaterY + yShift + sin(norm * 2.2f * PI.toFloat() + offsetPhase) * amp
                    lineTo(x, y)
                    x += step
                }
                lineTo(w, h)
                close()
            }

            val fillSecondaryAlpha = if (isFull) 0.22f else 0.44f
            val fillPrimaryAlpha = if (isFull) 0.42f else 0.78f
            val fillBottomAlpha = if (isFull) 0.62f else 0.96f
            drawPath(
                path = buildWavePath(phase + 1.4f, (-2).dp.toPx()),
                brush = Brush.verticalGradient(
                    colors = listOf(waveSecondary.copy(alpha = fillSecondaryAlpha), wavePrimary.copy(alpha = fillPrimaryAlpha)),
                    startY = baseWaterY - amp,
                    endY = h
                )
            )
            drawPath(
                path = buildWavePath(phase, 2.dp.toPx()),
                brush = Brush.verticalGradient(
                    colors = listOf(wavePrimary.copy(alpha = fillPrimaryAlpha), wavePrimary.copy(alpha = fillBottomAlpha)),
                    startY = baseWaterY,
                    endY = h
                )
            )

            val bubblePositions = listOf(0.18f to 0.56f, 0.36f to 0.50f, 0.56f to 0.60f, 0.74f to 0.54f)
            bubblePositions.forEachIndexed { idx, (bxFrac, byFrac) ->
                val drift = ((phase / (2f * PI.toFloat())) + idx * 0.25f) % 1f
                val by = h - drift * (h * 0.46f)
                drawCircle(
                    color = Color.White.copy(alpha = if (isFull) 0.16f else 0.24f),
                    radius = (2.2f + (idx % 2) * 1.4f).dp.toPx(),
                    center = Offset(w * bxFrac, minOf(by, h * byFrac))
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1.05f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isFull) "Charged" else "Charging",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$pct",
                        color = Color.White,
                        style = TextStyle(
                            fontSize = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Text(
                        text = charging.sourceLabel,
                        color = cardTextColor.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(Color(0x28FFFFFF))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChargingMetricLine(value = voltsText) { ChargingBoltGlyph(color = Color.White, size = 16.dp) }
                    ChargingMetricLine(value = wattsText) { PowerWaveGlyph(color = Color.White, size = 16.dp) }
                    ChargingMetricLine(value = tempText) { ThermometerGlyph(color = Color.White, size = 16.dp) }
                }

                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0x2AFFFFFF))
                        .clickable(role = Role.Button, onClick = onOpenBatterySettings),
                    contentAlignment = Alignment.Center
                ) {
                    ChevronNextSmallGlyph(color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ChargingMetricLine(value: String, icon: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        icon()
        Text(
            text = value,
            color = Color.White,
            style = TextStyle(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun ExpandedSystemAlertBody(
    alert: SystemAlertPayload,
    topPadding: Dp,
    onInteraction: () -> Unit = {},
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        alert.eventType == SystemAlertType.LOW_BATTERY -> OrbitColors.Coral
        alert.isPositive -> OrbitColors.Mint
        else -> OrbitColors.Coral
    }
    val isRingerMode = alert.eventType == SystemAlertType.RINGER_MODE
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    var ringerMode by remember { mutableStateOf(audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL) }
    val streamType = VolumeStreamMemory.lastStreamType
    var lastHapticStep by remember(streamType) {
        mutableIntStateOf(audioManager?.getStreamVolume(streamType) ?: 0)
    }
    var sliderVolPct by remember(alert.volumePercent, streamType) {
        val initial = alert.volumePercent ?: run {
            val maxVol = (audioManager?.getStreamMaxVolume(streamType) ?: 15).coerceAtLeast(1)
            val cur = audioManager?.getStreamVolume(streamType) ?: 0
            ((cur * 100f) / maxVol).toInt().coerceIn(0, 100)
        }
        mutableStateOf(initial)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapse
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (!isRingerMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SystemEventIcon(
                            type = alert.eventType,
                            color = accent,
                            size = 20.dp,
                            isPositive = alert.isPositive,
                            stateHint = alert.title
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = alert.title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (alert.subtitle.isNotBlank()) {
                            Text(text = alert.subtitle, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        if (isRingerMode) {
            DisposableEffect(context, audioManager) {
                val ringerReceiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        ringerMode = audioManager?.ringerMode ?: ringerMode
                    }
                }
                val filter = IntentFilter().apply {
                    addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                    addAction("android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION")
                }
                context.registerReceiver(ringerReceiver, filter, Context.RECEIVER_EXPORTED)
                onDispose { runCatching { context.unregisterReceiver(ringerReceiver) } }
            }
            RulerTickSlider(
                value = sliderVolPct.toFloat(),
                onValueChange = { nextPct ->
                    onInteraction()
                    val clamped = nextPct.roundToInt().coerceIn(0, 100)
                    sliderVolPct = clamped
                    val maxVol = (audioManager?.getStreamMaxVolume(streamType) ?: 15).coerceAtLeast(1)
                    val targetStep = ((clamped / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
                    if (targetStep != lastHapticStep) {
                        lastHapticStep = targetStep
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    runCatching { audioManager?.setStreamVolume(streamType, targetStep, 0) }
                },
                valueRange = 0f..100f,
                step = 1f,
                tickCount = 31,
                height = 50.dp,
                activeColor = accent,
                inactiveColor = Color(0xFF3A3A3D),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SoundModePill(
                    label = "Ring",
                    icon = Icons.Rounded.NotificationsActive,
                    selected = ringerMode == AudioManager.RINGER_MODE_NORMAL,
                    modifier = Modifier.weight(1f)
                ) {
                    runCatching { audioManager?.ringerMode = AudioManager.RINGER_MODE_NORMAL }
                    ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
                }
                SoundModePill(
                    label = "Vibrate",
                    icon = Icons.Rounded.Vibration,
                    selected = ringerMode == AudioManager.RINGER_MODE_VIBRATE,
                    modifier = Modifier.weight(1f)
                ) {
                    runCatching { audioManager?.ringerMode = AudioManager.RINGER_MODE_VIBRATE }
                    ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_VIBRATE
                }
                SoundModePill(
                    label = "Silent",
                    icon = Icons.Rounded.NotificationsOff,
                    selected = ringerMode == AudioManager.RINGER_MODE_SILENT,
                    modifier = Modifier.weight(1f)
                ) {
                    val ok = runCatching {
                        audioManager?.ringerMode = AudioManager.RINGER_MODE_SILENT
                        true
                    }.getOrDefault(false)
                    if (!ok) {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                    ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_SILENT
                }
            }
        }
    }
}

@Composable
private fun SoundModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color.White else CircularButtonSurface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color.Black else Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun StackedTimeDigits(
    timeText: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit
) {
    val parts = timeText.trim().split(":")
    val (topMins, bottomSecs) = when (parts.size) {
        3 -> {
            val hrs = parts[0].toIntOrNull() ?: 0
            val mins = (parts[1].toIntOrNull() ?: 0) + hrs * 60
            mins.toString().padStart(2, '0') to parts[2].padStart(2, '0')
        }
        2 -> parts[0].padStart(2, '0') to parts[1].padStart(2, '0')
        else -> "00" to timeText.padStart(2, '0')
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((-2).dp)
    ) {
        Text(
            text = topMins,
            color = color,
            style = TextStyle(
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                lineHeight = fontSize,
                fontFeatureSettings = "tnum"
            )
        )
        Text(
            text = bottomSecs,
            color = color.copy(alpha = 0.85f),
            style = TextStyle(
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                lineHeight = fontSize,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun ActionChipButton(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val lower = label.lowercase(Locale.ROOT)
    val icon = when {
        lower.contains("discard") || lower.contains("delete") -> Icons.Rounded.DeleteOutline
        lower.contains("stop") -> Icons.Rounded.Stop
        lower.contains("pause") -> Icons.Rounded.Pause
        lower.contains("resume") || lower.contains("play") || lower.contains("start") -> Icons.Rounded.PlayArrow
        lower.contains("save") || lower.contains("done") || lower.contains("finish") || lower.contains("mark") -> Icons.Rounded.Check
        lower.contains("cancel") || lower.contains("dismiss") || lower.contains("close") -> Icons.Rounded.Close
        lower.contains("reply") -> Icons.AutoMirrored.Rounded.Reply
        lower.contains("copy") -> Icons.Rounded.ContentCopy
        lower.contains("open") -> Icons.AutoMirrored.Rounded.OpenInNew
        lower.contains("mute") -> Icons.Rounded.MicOff
        lower.contains("speaker") -> Icons.AutoMirrored.Rounded.VolumeUp
        else -> Icons.Rounded.Bolt
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(19.dp)
        )
    }
}

private fun isSpeakerActive(audioManager: AudioManager?): Boolean {
    if (audioManager == null) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val commDevice = runCatching { audioManager.communicationDevice }.getOrNull()
        if (commDevice != null) {
            return commDevice.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        }
    }
    @Suppress("DEPRECATION")
    return audioManager.isSpeakerphoneOn
}
