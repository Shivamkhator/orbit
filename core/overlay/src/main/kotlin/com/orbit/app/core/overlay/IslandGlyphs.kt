package com.orbit.app.core.overlay

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbit.app.core.designsystem.OrbitColors
import com.orbit.app.core.model.ClockActivityPayload
import com.orbit.app.core.model.MediaActivityPayload
import com.orbit.app.core.model.NavigationManeuver
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val TealLogoBg = Color(0xFF78C6CE)
internal val IosMutedGray = Color(0xFF9CA3AF)
internal val WarmEqualizerOrange = Color(0xFFFF6B9E)
internal val MediaPink = Color(0xFFFFB6C1)
internal val CircularButtonSurface = Color(0xFF1C1C1E)

internal fun chargingAccentColor(percent: Int): Color = when {
    percent <= 20 -> OrbitColors.Coral
    percent >= 100 -> Color.White
    else -> OrbitColors.Mint
}

@Composable
internal fun rememberTickingClockText(clock: ClockActivityPayload): String =
    rememberElapsedText(
        baseElapsedRealtimeMs = clock.baseElapsedRealtimeMs,
        isCountDown = clock.isCountDown,
        isPaused = clock.isPaused
    )

@Composable
internal fun rememberElapsedText(
    baseElapsedRealtimeMs: Long,
    isCountDown: Boolean,
    isPaused: Boolean
): String {
    var nowMs by remember(baseElapsedRealtimeMs) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(baseElapsedRealtimeMs, isPaused) {
        if (!isPaused) {
            while (true) {
                nowMs = SystemClock.elapsedRealtime()
                delay(1000L)
            }
        }
    }
    val deltaMs = if (isCountDown) {
        (baseElapsedRealtimeMs - nowMs).coerceAtLeast(0L)
    } else {
        (nowMs - baseElapsedRealtimeMs).coerceAtLeast(0L)
    }
    val totalSec = (deltaMs / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        "${hrs.toString().padStart(2, '0')}:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    } else {
        "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    }
}

internal fun computeCurrentPositionMs(media: MediaActivityPayload): Long {
    if (!media.isPlaying || media.lastPositionUpdateElapsedMs <= 0L) return media.positionMs
    val deltaMs = (SystemClock.elapsedRealtime() - media.lastPositionUpdateElapsedMs).coerceAtLeast(0L)
    val advanced = media.positionMs + (deltaMs * media.playbackSpeed).toLong()
    return if (media.durationMs > 0L) advanced.coerceIn(0L, media.durationMs) else advanced
}

internal fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    return "${totalSeconds / 60L}:${(totalSeconds % 60L).toString().padStart(2, '0')}"
}

@Composable
internal fun MusicNoteGlyph(color: Color, size: Dp = 18.dp) {
    Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = "Music",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun MediaWaveform(
    isPlaying: Boolean,
    color: Color,
    barCount: Int = 5,
    secondaryColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val phase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "waveform")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
        value
    } else 0f

    Canvas(modifier = modifier.size(width = if (barCount > 5) 22.dp else 19.dp, height = 14.dp)) {
        val barWidth = size.width / (barCount * 2f - 1f)
        val gap = barWidth
        val offsets = floatArrayOf(0.0f, 1.1f, 2.2f, 3.1f, 0.6f, 1.8f)
        val envelopes = floatArrayOf(0.58f, 0.92f, 1.0f, 0.88f, 0.72f, 0.54f)
        for (i in 0 until barCount) {
            val idx = i % offsets.size
            val fraction = if (isPlaying) {
                (0.26f + 0.74f * ((sin(phase + offsets[idx]) + 1f) * 0.5f)) * envelopes[idx]
            } else 0.24f
            val barHeight = (size.height * fraction).coerceAtLeast(2.5.dp.toPx())
            val top = (size.height - barHeight) * 0.5f
            val left = i * (barWidth + gap)
            val barColor = if (secondaryColor != null && i % 2 == 1) secondaryColor else color
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
internal fun NavigationManeuverGlyph(maneuver: NavigationManeuver, color: Color, size: Dp) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val stroke = remember(density) {
        Stroke(width = with(density) { 2.2.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val mainPath = remember { Path() }
    val headPath = remember { Path() }
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        when (maneuver) {
            NavigationManeuver.RIGHT, NavigationManeuver.SLIGHT_RIGHT -> {
                mainPath.reset()
                mainPath.moveTo(w * 0.30f, h * 0.84f); mainPath.lineTo(w * 0.30f, h * 0.38f); mainPath.lineTo(w * 0.76f, h * 0.38f)
                drawPath(mainPath, color = color, style = stroke)
                headPath.reset()
                headPath.moveTo(w * 0.60f, h * 0.22f); headPath.lineTo(w * 0.80f, h * 0.38f); headPath.lineTo(w * 0.60f, h * 0.54f)
                drawPath(headPath, color = color, style = stroke)
            }
            NavigationManeuver.LEFT, NavigationManeuver.SLIGHT_LEFT -> {
                mainPath.reset()
                mainPath.moveTo(w * 0.70f, h * 0.84f); mainPath.lineTo(w * 0.70f, h * 0.38f); mainPath.lineTo(w * 0.24f, h * 0.38f)
                drawPath(mainPath, color = color, style = stroke)
                headPath.reset()
                headPath.moveTo(w * 0.40f, h * 0.22f); headPath.lineTo(w * 0.20f, h * 0.38f); headPath.lineTo(w * 0.40f, h * 0.54f)
                drawPath(headPath, color = color, style = stroke)
            }
            NavigationManeuver.UTURN -> {
                mainPath.reset()
                mainPath.moveTo(w * 0.70f, h * 0.84f); mainPath.lineTo(w * 0.70f, h * 0.36f)
                mainPath.cubicTo(w * 0.70f, h * 0.14f, w * 0.30f, h * 0.14f, w * 0.30f, h * 0.36f)
                mainPath.lineTo(w * 0.30f, h * 0.72f)
                drawPath(mainPath, color = color, style = stroke)
                headPath.reset()
                headPath.moveTo(w * 0.16f, h * 0.56f); headPath.lineTo(w * 0.30f, h * 0.74f); headPath.lineTo(w * 0.44f, h * 0.56f)
                drawPath(headPath, color = color, style = stroke)
            }
            NavigationManeuver.ROUNDABOUT -> {
                drawCircle(color = color, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.45f), style = stroke)
                drawLine(color, Offset(w * 0.5f, h * 0.67f), Offset(w * 0.5f, h * 0.88f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.5f, h * 0.23f), Offset(w * 0.5f, h * 0.12f), stroke.width, StrokeCap.Round)
            }
            NavigationManeuver.ARRIVED -> {
                drawCircle(color = color, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.42f), style = stroke)
                drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.42f))
                drawLine(color, Offset(w * 0.5f, h * 0.64f), Offset(w * 0.5f, h * 0.88f), stroke.width, StrokeCap.Round)
            }
            NavigationManeuver.STRAIGHT -> {
                drawLine(color, Offset(w * 0.5f, h * 0.86f), Offset(w * 0.5f, h * 0.18f), stroke.width, StrokeCap.Round)
                headPath.reset()
                headPath.moveTo(w * 0.30f, h * 0.38f); headPath.lineTo(w * 0.50f, h * 0.16f); headPath.lineTo(w * 0.70f, h * 0.38f)
                drawPath(headPath, color = color, style = stroke)
            }
        }
    }
}

@Composable
internal fun PowerWaveGlyph(color: Color, size: Dp) {
    Icon(
        imageVector = Icons.Rounded.ElectricBolt,
        contentDescription = "Power",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun ThermometerGlyph(color: Color, size: Dp) {
    Icon(
        imageVector = Icons.Rounded.Thermostat,
        contentDescription = "Temperature",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun ChevronNextSmallGlyph(color: Color) {
    Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Battery Settings",
        tint = color,
        modifier = Modifier.size(16.dp)
    )
}

@Composable
internal fun MediaIconButton(
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.28f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
internal fun PlayIcon(color: Color, size: Dp = 22.dp) {
    Icon(
        imageVector = Icons.Rounded.PlayArrow,
        contentDescription = "Play",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun PauseIcon(color: Color, size: Dp = 22.dp) {
    Icon(
        imageVector = Icons.Rounded.Pause,
        contentDescription = "Pause",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun PreviousIcon(color: Color) {
    Icon(
        imageVector = Icons.Rounded.SkipPrevious,
        contentDescription = "Previous",
        tint = color,
        modifier = Modifier.size(24.dp)
    )
}

@Composable
internal fun NextIcon(color: Color) {
    Icon(
        imageVector = Icons.Rounded.SkipNext,
        contentDescription = "Next",
        tint = color,
        modifier = Modifier.size(24.dp)
    )
}

@Composable
internal fun CallPhoneGlyph(color: Color, size: Dp = 16.dp) {
    Icon(
        imageVector = Icons.Rounded.Call,
        contentDescription = "Call",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun ScreenRecordGlyph(color: Color, size: Dp = 16.dp, isCast: Boolean = false) {
    Icon(
        imageVector = if (isCast) Icons.Rounded.Cast else Icons.Rounded.FiberManualRecord,
        contentDescription = if (isCast) "Cast" else "Screen Recording",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun NotificationBubbleGlyph(color: Color, size: Dp = 16.dp) {
    Icon(
        imageVector = Icons.Rounded.Notifications,
        contentDescription = "Notification",
        tint = color,
        modifier = Modifier.size(size)
    )
}
