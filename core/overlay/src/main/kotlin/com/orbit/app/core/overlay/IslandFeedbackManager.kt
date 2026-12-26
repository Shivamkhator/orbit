package com.orbit.app.core.overlay

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class IslandFeedbackEvent {
    EXPAND,
    COLLAPSE,
    EVENT_SWITCH,
    TODO_COMPLETE,
    NOT_ALLOWED,
    TAP_REJECTED_OR_TICK
}

/**
 * Provides distinct haptic waveforms and soft synthesized UI chimes for Dynamic Island
 * interactions without requiring bundled audio asset files.
 */
object IslandFeedbackManager {
    private const val SAMPLE_RATE = 44_100
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun trigger(
        context: Context,
        event: IslandFeedbackEvent,
        @Suppress("UNUSED_PARAMETER") hapticEnabled: Boolean = true,
        @Suppress("UNUSED_PARAMETER") soundEnabled: Boolean = true,
        composeHaptics: HapticFeedback? = null
    ) {
        playHaptic(context, event, composeHaptics)
        playChime(event)
    }

    private fun playHaptic(
        context: Context,
        event: IslandFeedbackEvent,
        composeHaptics: HapticFeedback?
    ) {
        val vibrator = resolveVibrator(context)
        if (vibrator == null || !vibrator.hasVibrator()) {
            val fallbackType = when (event) {
                IslandFeedbackEvent.EXPAND,
                IslandFeedbackEvent.TODO_COMPLETE -> HapticFeedbackType.LongPress
                else -> HapticFeedbackType.TextHandleMove
            }
            composeHaptics?.performHapticFeedback(fallbackType)
            return
        }

        runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = when (event) {
                IslandFeedbackEvent.EXPAND -> VibrationEffect.createWaveform(
                    longArrayOf(0, 22, 24, 28),
                    intArrayOf(0, 210, 0, 255),
                    -1
                )
                IslandFeedbackEvent.COLLAPSE -> VibrationEffect.createWaveform(
                    longArrayOf(0, 24),
                    intArrayOf(0, 195),
                    -1
                )
                IslandFeedbackEvent.EVENT_SWITCH -> VibrationEffect.createOneShot(
                    18L,
                    220
                )
                IslandFeedbackEvent.TODO_COMPLETE -> VibrationEffect.createWaveform(
                    longArrayOf(0, 22, 34, 30, 28, 22),
                    intArrayOf(0, 210, 0, 255, 0, 195),
                    -1
                )
                IslandFeedbackEvent.NOT_ALLOWED -> VibrationEffect.createWaveform(
                    longArrayOf(0, 14, 28, 18),
                    intArrayOf(0, 170, 0, 140),
                    -1
                )
                IslandFeedbackEvent.TAP_REJECTED_OR_TICK -> VibrationEffect.createOneShot(
                    12L,
                    150
                )
            }
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            val ms = when (event) {
                IslandFeedbackEvent.EXPAND -> 32L
                IslandFeedbackEvent.COLLAPSE -> 24L
                IslandFeedbackEvent.EVENT_SWITCH -> 18L
                IslandFeedbackEvent.TODO_COMPLETE -> 40L
                IslandFeedbackEvent.NOT_ALLOWED -> 30L
                IslandFeedbackEvent.TAP_REJECTED_OR_TICK -> 12L
            }
            @Suppress("DEPRECATION")
            vibrator.vibrate(ms)
        }
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun playChime(event: IslandFeedbackEvent) {
        audioScope.launch {
            runCatching {
                val pcm = when (event) {
                    IslandFeedbackEvent.EXPAND -> synthesizeChime(
                        notes = listOf(587.33 to 0, 880.00 to 34),
                        noteDurationMs = 78,
                        volume = 0.13
                    )
                    IslandFeedbackEvent.COLLAPSE -> synthesizeChime(
                        notes = listOf(783.99 to 0, 523.25 to 30),
                        noteDurationMs = 68,
                        volume = 0.11
                    )
                    IslandFeedbackEvent.EVENT_SWITCH -> synthesizeChime(
                        notes = listOf(987.77 to 0),
                        noteDurationMs = 42,
                        volume = 0.10
                    )
                    IslandFeedbackEvent.TODO_COMPLETE -> synthesizeChime(
                        notes = listOf(587.33 to 0, 739.99 to 38, 987.77 to 76),
                        noteDurationMs = 95,
                        volume = 0.14
                    )
                    IslandFeedbackEvent.NOT_ALLOWED -> synthesizeChime(
                        notes = listOf(220.00 to 0, 174.61 to 46),
                        noteDurationMs = 75,
                        volume = 0.12
                    )
                    IslandFeedbackEvent.TAP_REJECTED_OR_TICK -> synthesizeChime(
                        notes = listOf(620.0 to 0),
                        noteDurationMs = 28,
                        volume = 0.07
                    )
                }

                val byteCount = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L) / SAMPLE_RATE + 40L
                kotlinx.coroutines.delay(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesizeChime(
        notes: List<Pair<Double, Int>>,
        noteDurationMs: Int,
        volume: Double
    ): ShortArray {
        val lastStartMs = notes.maxOfOrNull { it.second } ?: 0
        val totalSamples = ((lastStartMs + noteDurationMs + 20) * SAMPLE_RATE) / 1000
        val buffer = DoubleArray(totalSamples)
        val noteSamples = (noteDurationMs * SAMPLE_RATE) / 1000
        val attackSamples = (0.006 * SAMPLE_RATE).toInt().coerceAtLeast(1)

        for ((freqHz, startMs) in notes) {
            val startIdx = (startMs * SAMPLE_RATE) / 1000
            for (i in 0 until noteSamples) {
                val idx = startIdx + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
                val decay = exp(-t * 32.0)
                val fundamental = sin(2.0 * PI * freqHz * t)
                val harmonic = 0.15 * sin(2.0 * PI * (freqHz * 2.0) * t)
                buffer[idx] += (fundamental + harmonic) * attack * decay * volume
            }
        }

        return ShortArray(totalSamples) { i ->
            (buffer[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
