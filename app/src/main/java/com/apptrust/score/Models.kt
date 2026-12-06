package com.apptrust.score

data class PermissionAccess(
    val op: String,
    val eventCount30d: Int,
    val backgroundCount30d: Int,
    val lastAccessMs: Long?
)

data class AppBehavior(
    val packageName: String,
    val appLabel: String,
    val grantedSensitivePermissions: Set<String>,
    val access: Map<String, PermissionAccess>,
    val sessions30d: Int,
    val foregroundTimeMs: Long,
    val lastOpenMs: Long?,
    val opsAvailable: Boolean,
    val appSizeBytes: Long = 0,
    val hourHistogram: IntArray = IntArray(24)
)

enum class Verdict { WORST_OFFENDER, OVERCHARGING, FAIR, GOOD_DEAL }

data class ScoreBreakdown(
    val score: Int,
    val exposure: Double,
    val valueGap: Double,
    val backgroundShare: Double,
    val verdict: Verdict
)
