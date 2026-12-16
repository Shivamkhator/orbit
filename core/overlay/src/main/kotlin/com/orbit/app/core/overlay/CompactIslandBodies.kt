package com.orbit.app.core.overlay

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.model.CallActivityPayload
import com.orbit.app.core.model.CameraCutoutConfig
import com.orbit.app.core.model.ChargingActivityPayload
import com.orbit.app.core.model.ClockActivityPayload
import com.orbit.app.core.model.FlashlightActivityPayload
import com.orbit.app.core.model.LiveActivity
import com.orbit.app.core.model.MediaActivityPayload
import com.orbit.app.core.model.NavigationActivityPayload
import com.orbit.app.core.model.NotificationActivityPayload
import com.orbit.app.core.model.ProgressActivityPayload
import com.orbit.app.core.model.ScreenRecordActivityPayload
import com.orbit.app.core.model.SystemAlertPayload
import com.orbit.app.core.model.SystemAlertType
import com.orbit.app.core.model.TodoActivityPayload
import kotlin.math.roundToInt

private val DELIVERY_TIME_REGEX = Regex(
    """\b(\d+\s?(?:hr|hrs|h|min|mins|m))\b""",
    RegexOption.IGNORE_CASE
)

private val MEDIA_APP_ICON_PACKAGES = setOf(
    "com.google.android.youtube",
    "com.google.android.apps.youtube.music",
    "com.spotify.music",
    "com.apple.android.music"
)

@Composable
internal fun CompactActivityRouter(
    kind: IslandVisualTarget,
    activity: LiveActivity?,
    mediaArtwork: Bitmap?,
    cameraCutout: CameraCutoutConfig,
    petExcited: Boolean,
    isKeyguardLocked: Boolean = false,
    isIdleLogoHidden: Boolean = false,
    slideDirection: Int = 1,
    fixedLeftSectionWidth: Dp = Dp.Unspecified
) {
    CompositionLocalProvider(LocalFixedLeftSectionWidth provides fixedLeftSectionWidth) {
    AnimatedContent(
        targetState = Triple(kind, activity, isIdleLogoHidden),
        contentKey = { Triple(it.first, it.second?.id, it.third) },
        transitionSpec = {
            val dir = if (slideDirection >= 0) 1 else -1
            val inAnim = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) { fullWidth -> dir * (fullWidth / 3) } +
                fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.92f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            val outAnim = slideOutHorizontally(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 440f)
            ) { fullWidth -> -dir * (fullWidth / 3) } +
                fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.92f, animationSpec = tween(160))
            inAnim togetherWith outAnim
        },
        label = "compactEventSwitch"
    ) { (targetKind, targetActivity, hideIdleLogo) ->
        when (targetKind) {
            IslandVisualTarget.IDLE -> CompactIdleBody(
                excited = petExcited,
                isKeyguardLocked = isKeyguardLocked,
                isIdleLogoHidden = hideIdleLogo,
                cameraCutout = cameraCutout
            )
            IslandVisualTarget.CALL -> targetActivity?.call?.let {
                CompactCallBody(call = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.NOTIFICATION -> targetActivity?.notification?.let {
                CompactNotificationBody(notif = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.SCREEN_RECORD -> targetActivity?.screenRecord?.let {
                CompactScreenRecordBody(record = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.MEDIA -> targetActivity?.media?.let {
                CompactMediaBody(media = it, artwork = mediaArtwork, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.NAVIGATION -> targetActivity?.navigation?.let {
                CompactNavigationBody(nav = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.CLOCK -> targetActivity?.clock?.let {
                CompactClockBody(clock = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.PROGRESS -> targetActivity?.progress?.let {
                CompactProgressBody(progress = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.FLASHLIGHT -> targetActivity?.flashlight?.let {
                CompactFlashlightBody(flashlight = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.CHARGING -> targetActivity?.charging?.let {
                CompactChargingBody(charging = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.TODO -> targetActivity?.todo?.let {
                CompactTodoBody(todo = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.SYSTEM_ALERT -> targetActivity?.systemAlert?.let {
                CompactSystemAlertBody(alert = it, cameraCutout = cameraCutout)
            }
        }
    }
    }
}

private val LocalFixedLeftSectionWidth = androidx.compose.runtime.compositionLocalOf { Dp.Unspecified }

/**
 * Subtle directional swipe chevron rendered beside the pill when multiple events can be swiped.
 */
@Composable
internal fun SwipeDirectionArrow(
    isLeft: Boolean,
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size((size * 0.72f).coerceIn(20.dp, 26.dp))
            .clip(CircleShape)
            .background(OrbitColors.IslandSurface.copy(alpha = 0.92f))
            .border(0.6.dp, Color(0x0FFFFFFF), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isLeft) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            contentDescription = if (isLeft) "Previous activity" else "Next activity",
            tint = Color.White.copy(alpha = 0.80f),
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun CompactSplitRow(
    cameraCutout: CameraCutoutConfig,
    horizontalPadding: Dp = 10.dp,
    leftContent: @Composable BoxScope.() -> Unit,
    rightContent: @Composable BoxScope.() -> Unit
) {
    val gapDp = if (cameraCutout.enabled) (cameraCutout.diameterDp + 6).dp else 4.dp
    val fixedLeft = LocalFixedLeftSectionWidth.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = horizontalPadding,
                end = (horizontalPadding - 2.dp).coerceAtLeast(4.dp)
            )
    ) {
        val leftModifier = if (fixedLeft != Dp.Unspecified) {
            Modifier.width((fixedLeft - horizontalPadding).coerceAtLeast(16.dp))
        } else {
            Modifier.weight(1f)
        }
        Box(modifier = leftModifier, contentAlignment = Alignment.CenterStart, content = leftContent)
        Spacer(modifier = Modifier.width(gapDp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd, content = rightContent)
    }
}

@Composable
private fun CompactIdleBody(
    excited: Boolean,
    isKeyguardLocked: Boolean,
    isIdleLogoHidden: Boolean,
    cameraCutout: CameraCutoutConfig
) {
    val idleGlyph: @Composable () -> Unit = {
        if (isKeyguardLocked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Locked",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
        } else if (!isIdleLogoHidden) {
            OrbitLogoGlyph(size = 15.dp)
        }
    }
    if (!cameraCutout.enabled) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            idleGlyph()
        }
    } else {
        CompactSplitRow(
            cameraCutout = cameraCutout,
            horizontalPadding = 12.dp,
            leftContent = { idleGlyph() },
            rightContent = {}
        )
    }
}

@Composable
fun OrbitLogoGlyph(
    size: Dp,
    ringColor: Color = Color.White,
    dotColor: Color = OrbitColors.Mint
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        drawCircle(
            color = ringColor,
            radius = w * 0.21f,
            center = Offset(cx, cy)
        )
        val ringRadius = w * 0.41f
        drawArc(
            color = ringColor,
            startAngle = -112f,
            sweepAngle = 310f,
            useCenter = false,
            topLeft = Offset(cx - ringRadius, cy - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = dotColor,
            radius = w * 0.105f,
            center = Offset(w * 0.21f, h * 0.21f)
        )
    }
}

@Composable
private fun CompactCallBody(call: CallActivityPayload, cameraCutout: CameraCutoutConfig) {
    val accent = if (call.isIncoming && !call.isOngoing) OrbitColors.Mint else Color(0xFF34D399)
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { CallPhoneGlyph(color = accent, size = 16.dp) },
        rightContent = {
            if (call.startElapsedRealtimeMs > 0L) {
                val timerText = rememberElapsedText(
                    baseElapsedRealtimeMs = call.startElapsedRealtimeMs,
                    isCountDown = false,
                    isPaused = false
                )
                Text(
                    text = timerText,
                    color = accent,
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                )
            } else {
                ExpandingCallDot(color = accent)
            }
        }
    )
}

@Composable
private fun ExpandingCallDot(color: Color) {
    val pulseTransition = rememberInfiniteTransition(label = "callDot")
    val scale by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "callDotScale"
    )
    Box(
        modifier = Modifier.size(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size((10f * scale).dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.28f))
        )
        Box(
            modifier = Modifier
                .size((6f * scale).dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
private fun CompactNotificationBody(notif: NotificationActivityPayload, cameraCutout: CameraCutoutConfig) {
    val accent = if (notif.otpCode != null) OrbitColors.Honey else OrbitColors.Azure
    val context = LocalContext.current
    val appIcon = remember(notif.packageName) {
        if (notif.packageName.isNotBlank()) {
            AppShortcutIconCache.getCachedIcon(context, notif.packageName)
        } else null
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { NotificationBubbleGlyph(color = accent, size = 15.dp) },
        rightContent = {
            if (notif.otpCode != null) {
                Text(
                    text = notif.otpCode!!,
                    color = accent,
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = notif.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                )
            } else {
                Text(
                    text = notif.appName,
                    color = accent,
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

@Composable
private fun CompactScreenRecordBody(record: ScreenRecordActivityPayload, cameraCutout: CameraCutoutConfig) {
    val pulseTransition = rememberInfiniteTransition(label = "recPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "recAlpha"
    )
    val accent = if (record.isCast) OrbitColors.Azure else OrbitColors.Coral
    val elapsed = rememberElapsedText(
        baseElapsedRealtimeMs = record.startElapsedRealtimeMs,
        isCountDown = false,
        isPaused = false
    )
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            if (record.isMicRecording) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Recording",
                    tint = accent.copy(alpha = dotAlpha),
                    modifier = Modifier.size(16.dp)
                )
            } else {
                ScreenRecordGlyph(color = accent.copy(alpha = dotAlpha), size = 15.dp, isCast = record.isCast)
            }
        },
        rightContent = {
            Text(
                text = if (record.isCast) "Cast" else elapsed,
                color = accent,
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactMediaBody(
    media: MediaActivityPayload,
    artwork: Bitmap?,
    cameraCutout: CameraCutoutConfig
) {
    val context = LocalContext.current
    val mediaAppIcon = remember(media.packageName) {
        val pkg = media.packageName
        if (!pkg.isNullOrBlank() && pkg in MEDIA_APP_ICON_PACKAGES) {
            AppShortcutIconCache.getCachedIcon(context, pkg)
        } else null
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            if (mediaAppIcon != null) {
                Image(
                    bitmap = mediaAppIcon,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                )
            } else {
                MusicNoteGlyph(color = WarmEqualizerOrange, size = 17.dp)
            }
        },
        rightContent = { MediaWaveform(isPlaying = media.isPlaying, color = WarmEqualizerOrange) }
    )
}

@Composable
private fun CompactNavigationBody(nav: NavigationActivityPayload, cameraCutout: CameraCutoutConfig) {
    val stepRightLabel = remember(nav.distanceText, nav.etaText, nav.instruction) {
        nav.distanceText.ifBlank {
            nav.etaText.substringBefore("•").substringBefore("·").trim()
        }.ifBlank {
            nav.instruction.split(' ').take(2).joinToString(" ").ifBlank { "Go" }
        }
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            NavigationManeuverGlyph(maneuver = nav.maneuver, color = OrbitColors.Mint, size = 16.dp)
        },
        rightContent = {
            CompactNoEllipsisText(
                text = stepRightLabel,
                color = Color.White,
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactNoEllipsisText(
    text: String,
    color: Color,
    style: TextStyle
) {
    var overflows by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        color = if (overflows) Color.Transparent else color,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            overflows = result.hasVisualOverflow
        }
    )
}

@Composable
private fun CompactClockBody(clock: ClockActivityPayload, cameraCutout: CameraCutoutConfig) {
    val clockText = rememberTickingClockText(clock)
    val isFocus = clock.label.equals("Focus", ignoreCase = true)
    val isBreak = clock.label.equals("Break", ignoreCase = true)
    val isPomodoro = isFocus || isBreak
    val accent = when {
        isFocus -> Color(0xFFFF453A)
        isBreak -> OrbitColors.Mint
        else -> OrbitColors.Honey
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            if (isPomodoro) {
                Icon(
                    imageVector = Icons.Rounded.HourglassTop,
                    contentDescription = clock.label,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
                }
            }
        },
        rightContent = {
            Text(
                text = clockText,
                color = accent,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactProgressBody(progress: ProgressActivityPayload, cameraCutout: CameraCutoutConfig) {
    val context = LocalContext.current
    val appIcon = remember(progress.packageName) {
        if (progress.packageName.isNotBlank()) {
            AppShortcutIconCache.getCachedIcon(context, progress.packageName)
        } else null
    }
    val isIndeterminate = progress.indeterminate || progress.maxProgress <= 0
    val pct = if (progress.maxProgress > 0) {
        ((progress.progress * 100f) / progress.maxProgress).roundToInt().coerceIn(0, 100)
    } else 0
    val pulseTransition = rememberInfiniteTransition(label = "indetPie")
    val pulseFrac by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "indetFrac"
    )
    val fraction = if (!isIndeterminate) (pct / 100f) else pulseFrac
    val isDelivery = remember(progress.packageName, progress.title, progress.subtitle) {
        DELIVERY_TIME_REGEX.containsMatchIn(progress.title) ||
            DELIVERY_TIME_REGEX.containsMatchIn(progress.subtitle)
    }

    val isUpload = remember(progress.title, progress.subtitle) {
        val lower = "${progress.title} ${progress.subtitle}".lowercase()
        lower.contains("upload") || lower.contains("sending") || lower.contains("backing up")
    }
    val arrowIcon = if (isUpload) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward

    if (isDelivery) {
        val timeText = remember(progress.title, progress.subtitle, pct, isIndeterminate) {
            DELIVERY_TIME_REGEX.find(progress.title)?.value
                ?: DELIVERY_TIME_REGEX.find(progress.subtitle)?.value
                ?: "$pct%"
        }
        CompactSplitRow(
            cameraCutout = cameraCutout,
            horizontalPadding = 12.dp,
            leftContent = {
                Text(
                    text = timeText,
                    color = WarmEqualizerOrange,
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            rightContent = {
                Icon(
                    imageVector = Icons.Rounded.LocalShipping,
                    contentDescription = "Delivery",
                    tint = WarmEqualizerOrange,
                    modifier = Modifier.size(16.dp)
                )
            }
        )
    } else {
        CompactSplitRow(
            cameraCutout = cameraCutout,
            horizontalPadding = 12.dp,
            leftContent = {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = progress.appName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(17.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = arrowIcon,
                        contentDescription = progress.appName,
                        tint = OrbitColors.Mint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            },
            rightContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (!isIndeterminate) "$pct%" else "...",
                        color = OrbitColors.Mint,
                        style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                    Icon(
                        imageVector = arrowIcon,
                        contentDescription = if (isUpload) "Uploading" else "Downloading",
                        tint = OrbitColors.Mint,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        )
    }
}

@Composable
private fun CompactFlashlightBody(flashlight: FlashlightActivityPayload, cameraCutout: CameraCutoutConfig) {
    val glyphColor = if (flashlight.isOn) OrbitColors.Honey else IosMutedGray
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { FlashlightGlyph(color = glyphColor, size = 16.dp, isOn = flashlight.isOn) },
        rightContent = {
            Text(
                text = when {
                    !flashlight.isOn -> "Off"
                    flashlight.supportsBrightness && flashlight.brightnessPercent >= 100 -> "Full"
                    flashlight.supportsBrightness -> "${flashlight.brightnessPercent}%"
                    else -> "On"
                },
                color = glyphColor,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactChargingBody(charging: ChargingActivityPayload, cameraCutout: CameraCutoutConfig) {
    val accent = chargingAccentColor(charging.batteryPercent)
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { ChargingBoltGlyph(color = accent, size = 15.dp) },
        rightContent = {
            Text(
                text = if (charging.batteryPercent >= 100) "full" else "${charging.batteryPercent}%",
                color = if (charging.batteryPercent >= 100) Color.White else accent,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
internal fun CompactChargingPerimeterArc(
    percent: Int,
    alpha: Float,
    cornerRadius: Dp
) {
    val fraction by animateFloatAsState(
        targetValue = (percent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "chargingPerimeter"
    )
    val arcColor = chargingAccentColor(percent)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = 2.dp.toPx()
        val inset = strokePx * 0.5f
        val left = inset
        val top = inset
        val right = size.width - inset
        val bottom = size.height - inset
        val r = cornerRadius.toPx().coerceAtMost((bottom - top) * 0.5f)
        val cy = (top + bottom) * 0.5f
        // Start explicitly at left-center and trace clockwise around the pill
        val fullPath = Path().apply {
            moveTo(left, cy)
            lineTo(left, top + r)
            arcTo(Rect(left, top, left + 2f * r, top + 2f * r), 180f, 90f, false)
            lineTo(right - r, top)
            arcTo(Rect(right - 2f * r, top, right, top + 2f * r), 270f, 90f, false)
            lineTo(right, bottom - r)
            arcTo(Rect(right - 2f * r, bottom - 2f * r, right, bottom), 0f, 90f, false)
            lineTo(left + r, bottom)
            arcTo(Rect(left, bottom - 2f * r, left + 2f * r, bottom), 90f, 90f, false)
            lineTo(left, cy)
            close()
        }
        val measure = PathMeasure()
        measure.setPath(fullPath, true)
        val segment = Path()
        val segLen = measure.length * fraction
        measure.getSegment(0f, segLen.coerceAtMost(measure.length), segment, true)
        drawPath(
            path = segment,
            color = arcColor.copy(alpha = alpha),
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun CompactSystemAlertBody(alert: SystemAlertPayload, cameraCutout: CameraCutoutConfig) {
    val accent = when {
        alert.eventType == SystemAlertType.LOW_BATTERY -> OrbitColors.Coral
        alert.isPositive -> OrbitColors.Mint
        else -> OrbitColors.Coral
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            SystemEventIcon(
                type = alert.eventType,
                color = accent,
                size = 16.dp,
                isPositive = alert.isPositive,
                stateHint = alert.title
            )
        },
        rightContent = {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    )
}

@Composable
private fun CompactTodoBody(todo: TodoActivityPayload, cameraCutout: CameraCutoutConfig) {
    val accent = if (todo.pendingCount == 0 && todo.totalCount > 0) OrbitColors.Mint else OrbitColors.Honey
    val badgeText = if (todo.pendingCount > 0) "${todo.pendingCount}" else "✓"
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Tasks",
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        },
        rightContent = {
            Text(
                text = badgeText,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    )
}
