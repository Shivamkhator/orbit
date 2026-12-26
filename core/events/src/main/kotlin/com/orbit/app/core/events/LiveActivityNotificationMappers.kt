package com.orbit.app.core.events

import com.orbit.app.core.model.CallActivityPayload
import com.orbit.app.core.model.ClockActivityPayload
import com.orbit.app.core.model.NotificationActionSpec
import com.orbit.app.core.model.NotificationActivityPayload
import com.orbit.app.core.model.ProgressActivityPayload
import com.orbit.app.core.model.ScreenRecordActivityPayload
import java.util.Locale

internal data class RawNotificationSnapshot(
    val key: String,
    val packageName: String,
    val appName: String = "",
    val category: String?,
    val isOngoing: Boolean,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val infoText: String?,
    val progress: Int = 0,
    val progressMax: Int = 0,
    val progressIndeterminate: Boolean = false,
    val usesChronometer: Boolean = false,
    val chronometerCountDown: Boolean = false,
    val whenEpochMs: Long = 0L,
    val nowEpochMs: Long = 0L,
    val nowElapsedRealtimeMs: Long = 0L,
    val actions: List<NotificationActionSpec> = emptyList(),
    val isGroupSummary: Boolean = false
)

/**
 * Pure-Kotlin extractors for ongoing Delivery/Download Progress (Zomato, Swiggy, etc.),
 * Clock/Timer/Stopwatch, Calls, Screen Recording/Cast, and Rich Notification previews + OTPs.
 */
object LiveActivityNotificationMappers {

    private val PROGRESS_APP_NAMES = mapOf(
        "com.application.zomato" to "Zomato",
        "in.swiggy.android" to "Swiggy",
        "com.grofers.customerapp" to "Blinkit",
        "com.zeptonow.app" to "Zepto",
        "com.ubercab.eats" to "Uber Eats",
        "com.ubercab" to "Uber",
        "com.olacabs.customer" to "Ola",
        "com.android.providers.downloads" to "Download"
    )

    private val CLOCK_PACKAGES = setOf(
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.android.deskclock",
        "com.coloros.alarmclock",
        "com.miui.clock"
    )

    private val CALL_PACKAGES = setOf(
        "com.google.android.dialer",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.android.incallui",
        "com.whatsapp",
        "org.telegram.messenger",
        "com.google.android.apps.tachyon",
        "com.discord"
    )

    private val TRANSFER_KEYWORD_REGEX = Regex(
        """\b(?:sending|uploading|sharing|transferring|downloading|backing up|preparing|compressing|receiving)\b""",
        RegexOption.IGNORE_CASE
    )
    private val PERCENT_TEXT_REGEX = Regex("""\b(\d{1,3})\s*%""")
    private val OTP_KEYWORD_REGEX = Regex(
        """\b(?:otp|one[- ]?time\s+(?:password|pin|passcode|code|key|token)|pass[- ]?code|security\s*code|login\s*code|sign[- ]?in\s*code|log[- ]?in\s*code|access\s*code|reset\s*code|confirm(?:ation)?\s*code|verification(?:\s*code)?|verify|m[- ]?pin|t[- ]?pin|pin|auth(?:entication)?|2fa|mfa|2[- ]?step|two[- ]?factor|totp|code|secret|token|do\s+not\s+share|never\s+share)\b""",
        RegexOption.IGNORE_CASE
    )
    private val OTP_GOOGLE_REGEX = Regex("""(?<![\dA-Za-z])G-(\d{6})(?![\dA-Za-z])""")
    private val OTP_GROUPED_6_REGEX = Regex("""(?<![\dA-Za-z*#:/\-])(?<!\d\.)(\d{3})[- ](\d{3})(?![\dA-Za-z*#:/\-])(?!\.\d)""")
    private val OTP_DIGITS_REGEX = Regex("""(?<![\dA-Za-z*#:/\-])(?<!\d\.)(\d{4,8})(?![\dA-Za-z*#:/\-])(?!\.\d)""")
    private val OTP_EXCLUDED_PREFIX_REGEX = Regex(
        """(?:card|ending(?:\s+(?:in|with))?|last\s+4\s+digits|a/c|acct|account|no\.?|ref|txn|trx|utr|rrn|order(?:\s*id)?|booking(?:\s*id)?|pnr|rs\.?|inr|usd|eur|gbp|amt|amount|bal(?:ance)?|avl|credited|debited|spent|paid|helpline|toll[- ]?free|call|[*xX]{2,}|[₹$€£])\s*[:#-]?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val OTP_EXCLUDED_SUFFIX_REGEX = Regex(
        """^\s*(?:mins?|minutes?|secs?|seconds?|hrs?|hours?|days?|am|pm|/-|,\s*\d{4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val OTP_YEAR_PREFIX_REGEX = Regex(
        """(?:©|\(c\)|copyright|year|date|valid\s+(?:till|until|thru)|expires?|exp\.?|,\s*|Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val OTP_DIRECT_PHRASE_PREFIX_REGEX = Regex(
        """(?:otp|code|pin|passcode|password|token|use|enter)\s*(?:is|:|=|-)?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val OTP_DIRECT_PHRASE_SUFFIX_REGEX = Regex(
        """^\s*(?:is\s+(?:your|the)\s+(?:otp|code|pin|passcode|verification|login|security)|to\s+(?:verify|login|sign\s+in|confirm))""",
        RegexOption.IGNORE_CASE
    )

    private val UNINSTALL_PACKAGES = setOf(
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.oplus.packageinstaller"
    )
    private val UNINSTALL_KEYWORD_REGEX = Regex(
        """\b(?:uninstall|uninstalling|deleting|removing)\b""",
        RegexOption.IGNORE_CASE
    )

    internal fun parseProgress(raw: RawNotificationSnapshot): ProgressActivityPayload? {
        if (raw.category == "navigation" || raw.category == "transport" || raw.category == "call") return null
        if (raw.packageName in UNINSTALL_PACKAGES) return null

        val title = raw.title?.trim().orEmpty()
        val body = raw.bigText?.trim()?.takeIf { it.isNotEmpty() }
            ?: raw.text?.trim().orEmpty()
        val sub = raw.subText?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return null

        val combined = "$title $body $sub"
        if (UNINSTALL_KEYWORD_REGEX.containsMatchIn(combined)) return null
        val knownApp = PROGRESS_APP_NAMES[raw.packageName]
        val hasProgressBar = raw.progressMax > 0 || raw.progressIndeterminate
        val isCategoryProgress = raw.category == "progress"
        val looksLikeTransfer = TRANSFER_KEYWORD_REGEX.containsMatchIn(combined)
        val isWhatsApp = raw.packageName == "com.whatsapp" || raw.packageName == "com.whatsapp.w4b"
        val parsedPercent = PERCENT_TEXT_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.toIntOrNull()?.coerceIn(0, 100)

        if (raw.isGroupSummary && !hasProgressBar && !looksLikeTransfer) return null

        val accepted = when {
            isCategoryProgress -> true
            hasProgressBar && (raw.isOngoing || raw.progress < raw.progressMax || raw.progressIndeterminate) -> true
            raw.isOngoing && knownApp != null -> true
            (raw.isOngoing || isWhatsApp) && looksLikeTransfer -> true
            else -> false
        }
        if (!accepted) return null

        val resolvedMax = when {
            raw.progressMax > 0 -> raw.progressMax
            parsedPercent != null -> 100
            else -> 0
        }
        val resolvedProgress = when {
            raw.progressMax > 0 -> raw.progress.coerceAtLeast(0)
            parsedPercent != null -> parsedPercent
            else -> 0
        }
        val resolvedIndeterminate = raw.progressIndeterminate || (resolvedMax == 0 && looksLikeTransfer)

        val appLabel = knownApp ?: raw.appName.ifBlank {
            raw.packageName
                .substringAfterLast('.')
                .replaceFirstChar { it.titlecase(Locale.ROOT) }
                .ifBlank { "Progress" }
        }

        return ProgressActivityPayload(
            appName = appLabel,
            title = title.ifBlank { appLabel },
            subtitle = body.ifBlank { sub },
            progress = resolvedProgress,
            maxProgress = resolvedMax,
            indeterminate = resolvedIndeterminate,
            packageName = raw.packageName,
            notificationKey = raw.key
        )
    }

    internal fun parseClock(raw: RawNotificationSnapshot): ClockActivityPayload? {
        if (!raw.isOngoing) return null
        val isClockPkg = raw.packageName in CLOCK_PACKAGES
        if (!isClockPkg && !raw.usesChronometer) return null
        if (raw.category == "call" || raw.category == "navigation") return null
        if (parseScreenRecord(raw) != null) return null

        val title = raw.title?.trim().orEmpty()
        val body = raw.text?.trim().orEmpty()
        val label = when {
            title.isNotBlank() -> title
            body.isNotBlank() -> body
            raw.chronometerCountDown -> "Timer"
            else -> "Stopwatch"
        }

        val deltaFromNowMs = if (raw.whenEpochMs > 0L && raw.nowEpochMs > 0L) {
            raw.whenEpochMs - raw.nowEpochMs
        } else {
            0L
        }
        val baseElapsedMs = raw.nowElapsedRealtimeMs + deltaFromNowMs

        val combined = "$title $body".lowercase(Locale.ROOT)
        val isPaused = combined.contains("paused")

        return ClockActivityPayload(
            label = label,
            baseElapsedRealtimeMs = baseElapsedMs,
            isCountDown = raw.chronometerCountDown || combined.contains("timer"),
            isPaused = isPaused,
            packageName = raw.packageName,
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun parseCall(raw: RawNotificationSnapshot): CallActivityPayload? {
        val isCallCategory = raw.category == "call"
        val combinedLower = "${raw.title.orEmpty()} ${raw.text.orEmpty()}".lowercase(Locale.ROOT)
        val hasCallActions = raw.actions.any {
            val t = it.title.lowercase(Locale.ROOT)
            t.contains("answer") || t.contains("decline") || t.contains("hang up") || t.contains("end call")
        }
        val looksLikeCall = isCallCategory ||
            (raw.isOngoing && raw.packageName in CALL_PACKAGES &&
                (hasCallActions || combinedLower.contains("ongoing call") ||
                    combinedLower.contains("incoming call") || combinedLower.contains("calling")))
        if (!looksLikeCall) return null

        val callerName = raw.title?.trim()?.takeIf { it.isNotBlank() }
            ?: raw.appName.ifBlank { "Call" }
        val statusText = raw.text?.trim()?.takeIf { it.isNotBlank() }
            ?: if (hasCallActions && !raw.usesChronometer) "Incoming call" else "Ongoing call"

        val isIncoming = combinedLower.contains("incoming") ||
            raw.actions.any { it.title.lowercase(Locale.ROOT).contains("answer") }
        val isDialingOrRinging = isIncoming ||
            combinedLower.contains("dialing") ||
            combinedLower.contains("dialling") ||
            combinedLower.contains("ringing") ||
            combinedLower.contains("calling") ||
            combinedLower.contains("connecting")
        val isOngoing = !isDialingOrRinging && (
            raw.usesChronometer ||
                combinedLower.contains("ongoing") ||
                combinedLower.contains("active")
            )

        val deltaFromNowMs = if (raw.whenEpochMs > 0L && raw.nowEpochMs > 0L) {
            raw.whenEpochMs - raw.nowEpochMs
        } else {
            0L
        }
        val startElapsedMs = if (raw.usesChronometer && isOngoing) {
            raw.nowElapsedRealtimeMs + deltaFromNowMs
        } else {
            0L
        }

        return CallActivityPayload(
            callerName = callerName,
            statusText = statusText,
            isIncoming = isIncoming,
            isOngoing = isOngoing,
            startElapsedRealtimeMs = startElapsedMs,
            packageName = raw.packageName,
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun parseScreenRecord(raw: RawNotificationSnapshot): ScreenRecordActivityPayload? {
        if (!raw.isOngoing) return null
        if (raw.packageName != "com.android.systemui" &&
            !raw.packageName.contains("screenrecorder", ignoreCase = true) &&
            !raw.packageName.contains("cast", ignoreCase = true)
        ) {
            return null
        }
        val combined = "${raw.title.orEmpty()} ${raw.text.orEmpty()}".lowercase(Locale.ROOT)
        val isRecording = combined.contains("screen record") ||
            combined.contains("recording screen") ||
            (combined.contains("recording") && !combined.contains("voice"))
        val isCast = combined.contains("casting") ||
            combined.contains("cast screen") ||
            combined.contains("screen mirror")
        if (!isRecording && !isCast) return null

        val deltaFromNowMs = if (raw.whenEpochMs > 0L && raw.nowEpochMs > 0L) {
            raw.whenEpochMs - raw.nowEpochMs
        } else {
            0L
        }
        return ScreenRecordActivityPayload(
            label = raw.title?.trim()?.takeIf { it.isNotBlank() }
                ?: if (isCast) "Casting screen" else "Screen recording",
            isCast = isCast,
            startElapsedRealtimeMs = if (raw.usesChronometer) {
                raw.nowElapsedRealtimeMs + deltaFromNowMs
            } else {
                raw.nowElapsedRealtimeMs
            },
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun parseVoiceRecord(raw: RawNotificationSnapshot): ScreenRecordActivityPayload? {
        if (!raw.isOngoing) return null
        val pkgLower = raw.packageName.lowercase(Locale.ROOT)
        val combined = "${raw.title.orEmpty()} ${raw.text.orEmpty()}".lowercase(Locale.ROOT)
        val looksLikeVoiceRecorderPkg = pkgLower.contains("recorder") ||
            pkgLower.contains("voicenote") ||
            pkgLower.contains("soundrecorder") ||
            pkgLower.contains("dictaphone")
        val looksLikeVoiceRecordingText = combined.contains("voice record") ||
            combined.contains("audio record") ||
            combined.contains("recording voice") ||
            (combined.contains("recording") && (looksLikeVoiceRecorderPkg || combined.contains("mic")))
        if (!looksLikeVoiceRecorderPkg && !looksLikeVoiceRecordingText) return null
        if (combined.contains("screen record") || combined.contains("casting")) return null

        val deltaFromNowMs = if (raw.whenEpochMs > 0L && raw.nowEpochMs > 0L) {
            raw.whenEpochMs - raw.nowEpochMs
        } else {
            0L
        }
        val startElapsedMs = if (raw.usesChronometer) {
            raw.nowElapsedRealtimeMs + deltaFromNowMs
        } else {
            raw.nowElapsedRealtimeMs
        }
        val label = raw.title?.trim()?.takeIf { it.isNotBlank() } ?: "Voice recording"
        return ScreenRecordActivityPayload(
            label = label,
            isCast = false,
            isMicRecording = true,
            startElapsedRealtimeMs = startElapsedMs,
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun parseRichNotification(raw: RawNotificationSnapshot): NotificationActivityPayload? {
        if (raw.isGroupSummary || raw.isOngoing) return null
        if (raw.category == "transport" ||
            raw.category == "call" ||
            raw.category == "navigation" ||
            raw.category == "sys" ||
            raw.category == "service"
        ) {
            return null
        }
        if (raw.packageName == "android" || raw.packageName == "com.android.systemui") return null

        val title = raw.title?.trim().orEmpty()
        val body = raw.bigText?.trim()?.takeIf { it.isNotBlank() }
            ?: raw.text?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return null

        val appLabel = raw.appName.ifBlank {
            raw.packageName
                .substringAfterLast('.')
                .replaceFirstChar { it.titlecase(Locale.ROOT) }
                .ifBlank { "Notification" }
        }
        val combinedExtra = listOfNotNull(
            raw.text?.trim()?.takeIf { it.isNotEmpty() && !it.equals(body, ignoreCase = true) },
            raw.subText?.trim()?.takeIf { it.isNotEmpty() },
            raw.infoText?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString(" ")
        val otp = extractOtpCode(title = title, body = "$body $combinedExtra".trim())

        return NotificationActivityPayload(
            appName = appLabel,
            packageName = raw.packageName,
            title = title.ifBlank { appLabel },
            text = body.ifBlank { raw.subText?.trim().orEmpty() },
            senderName = title.takeIf { it.isNotBlank() && body.isNotBlank() },
            otpCode = otp,
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun extractOtpCode(title: String, body: String): String? {
        val combined = "$title $body".trim()
        if (combined.isBlank() || !combined.any(Char::isDigit)) return null

        val keywordMatches = OTP_KEYWORD_REGEX.findAll(combined).toList()
        if (keywordMatches.isEmpty()) return null

        data class OtpCandidate(val digits: String, val start: Int, val end: Int, val baseBoost: Int)

        val rawCandidates = buildList {
            OTP_GOOGLE_REGEX.findAll(combined).forEach { m ->
                m.groupValues.getOrNull(1)?.let { add(OtpCandidate(it, m.range.first, m.range.last + 1, 140)) }
            }
            OTP_GROUPED_6_REGEX.findAll(combined).forEach { m ->
                val d1 = m.groupValues.getOrNull(1)
                val d2 = m.groupValues.getOrNull(2)
                if (d1 != null && d2 != null) {
                    add(OtpCandidate(d1 + d2, m.range.first, m.range.last + 1, 80))
                }
            }
            OTP_DIGITS_REGEX.findAll(combined).forEach { m ->
                m.groupValues.getOrNull(1)?.let { add(OtpCandidate(it, m.range.first, m.range.last + 1, 0)) }
            }
        }

        val scored = rawCandidates.mapNotNull { cand ->
            val prefixStart = (cand.start - 28).coerceAtLeast(0)
            val prefix = combined.substring(prefixStart, cand.start)
            if (OTP_EXCLUDED_PREFIX_REGEX.containsMatchIn(prefix)) return@mapNotNull null

            val suffixEnd = (cand.end + 32).coerceAtMost(combined.length)
            val suffix = combined.substring(cand.end, suffixEnd)
            if (OTP_EXCLUDED_SUFFIX_REGEX.containsMatchIn(suffix)) return@mapNotNull null

            val numeric = cand.digits.toIntOrNull()
            val looksLikeYear = cand.digits.length == 4 && numeric != null && numeric in 2020..2035
            val yearContext = looksLikeYear && OTP_YEAR_PREFIX_REGEX.containsMatchIn(prefix)
            if (yearContext && (prefix.contains("©") || prefix.contains("(c)", ignoreCase = true))) {
                return@mapNotNull null
            }

            val minDist = keywordMatches.minOf { kw ->
                when {
                    cand.start >= kw.range.last -> cand.start - kw.range.last
                    kw.range.first >= cand.end -> kw.range.first - cand.end
                    else -> 0
                }
            }

            var score = cand.baseBoost
            score += when (cand.digits.length) {
                6 -> 35
                4 -> 20
                else -> 10
            }
            score += (45 - (minDist / 3)).coerceAtLeast(0)
            if (OTP_DIRECT_PHRASE_PREFIX_REGEX.containsMatchIn(prefix)) score += 90
            if (OTP_DIRECT_PHRASE_SUFFIX_REGEX.containsMatchIn(suffix)) score += 90
            if (yearContext) score -= 140 else if (looksLikeYear) score -= 95

            cand.digits to score
        }

        return scored.maxByOrNull { it.second }?.first
    }
}
