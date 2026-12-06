package com.apptrust.score

import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Deterministic Data Rent Score: 0-100, higher = better deal for the user.
 *
 *   score = 1 - 0.40*exposure - 0.35*valueGap - 0.25*backgroundShare
 *
 * exposure        how much sensitive data the app actually took
 * valueGap        how little the app was used in return
 * backgroundShare share of access events that happened while the app was closed
 */
object ScoreEngine {

    private val sensitivity = mapOf(
        "READ_CONTACTS" to 1.0,
        "RECORD_AUDIO" to 1.0,
        "READ_CALL_LOG" to 0.95,
        "READ_SMS" to 0.95,
        "ACCESS_FINE_LOCATION" to 0.9,
        "CAMERA" to 0.85,
        "READ_PHONE_STATE" to 0.6,
        "ACCESS_COARSE_LOCATION" to 0.5,
        "READ_EXTERNAL_STORAGE" to 0.5,
        "READ_MEDIA_IMAGES" to 0.5,
        "READ_MEDIA_VIDEO" to 0.5
    )

    fun score(app: AppBehavior): ScoreBreakdown {
        val exposure = exposure(app)
        val valueGap = 1.0 - value(app)
        val backgroundShare = backgroundShare(app)

        val raw = 1.0 - 0.40 * exposure - 0.35 * valueGap - 0.25 * backgroundShare
        val score = (raw.coerceIn(0.0, 1.0) * 100).roundToInt()

        val verdict = when {
            score >= 75 -> Verdict.GOOD_DEAL
            score >= 50 -> Verdict.FAIR
            score >= 25 -> Verdict.OVERCHARGING
            else -> Verdict.WORST_OFFENDER
        }
        return ScoreBreakdown(score, exposure, valueGap, backgroundShare, verdict)
    }

    private fun exposure(app: AppBehavior): Double {
        var total = 0.0
        for ((permission, weight) in sensitivity) {
            if (permission !in app.grantedSensitivePermissions) continue
            val observed = app.access.entries
                .filter { opToPermission(it.key) == permission }
                .sumOf { it.value.eventCount30d.toDouble() }
            // Granted-but-never-observed still counts a little (latent risk),
            // observed access scales with log(1 + events).
            val latent = if (observed == 0.0) 0.05 else 0.0
            total += weight * min(1.0, latent + ln1p(observed) / 6.0)
        }
        return min(1.0, total)
    }

    private fun value(app: AppBehavior): Double {
        val sessionScore = min(1.0, app.sessions30d / 30.0)
        val timeScore = min(1.0, app.foregroundTimeMs / (30.0 * 60_000))
        val recency = app.lastOpenMs?.let {
            val days = (System.currentTimeMillis() - it) / (24.0 * 60 * 60 * 1000)
            if (days <= 7) 1.0 else max(0.0, 1.0 - (days - 7) / 30.0)
        } ?: 0.0
        return min(1.0, 0.5 * sessionScore + 0.3 * timeScore + 0.2 * recency)
    }

    private fun backgroundShare(app: AppBehavior): Double {
        val withOps = app.access.values.filter { it.eventCount30d > 0 }
        if (withOps.isEmpty()) return 0.0
        val total = withOps.sumOf { it.eventCount30d }
        val bg = withOps.sumOf { it.backgroundCount30d }
        return if (total == 0) 0.0 else bg.toDouble() / total
    }

    fun opToPermission(op: String): String = when {
        op.endsWith("FINE_LOCATION") -> "ACCESS_FINE_LOCATION"
        op.endsWith("COARSE_LOCATION") -> "ACCESS_COARSE_LOCATION"
        else -> op.uppercase()
    }
}
