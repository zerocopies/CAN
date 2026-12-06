package com.apptrust.scan

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.apptrust.score.AppBehavior
import com.apptrust.score.PermissionAccess
import java.util.Calendar
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object UsageAccessCheck {
    fun isGranted(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }
}

class AppScanner(private val context: Context) {

    data class ScanResult(
        val apps: List<AppBehavior>,
        val opsAvailable: Boolean
    )

    companion object {
        private const val TAG = "AppTrust"
    }

    private class UsageInfo {
        var foregroundMs: Long = 0
        var lastOpen: Long = 0
        var sessions: Int = 0
    }

    private class OpRecord {
        var count = 0
        var background = 0
        var last = 0L
    }

    fun scan(windowDays: Int = 30): ScanResult {
        val now = System.currentTimeMillis()
        val from = now - windowDays * 24L * 60 * 60 * 1000

        val usage = collectUsage(from, now)
        val (ops, hourHistogram, opsAvailable) = collectOps(from, now)

        val pm = context.packageManager
        val packages = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)

        val self = context.packageName
        val apps = packages.asSequence()
            .filter { it.packageName != self }
            .mapNotNull { info ->
                buildBehavior(
                    info,
                    usage,
                    ops,
                    hourHistogram,
                    opsAvailable,
                    appSize(info.packageName)
                )
            }
            .filter { it.grantedSensitivePermissions.isNotEmpty() || it.sessions30d > 0 }
            .toList()

        return ScanResult(apps, opsAvailable).also {
            val totalEvents = it.apps.sumOf { a -> a.access.values.sumOf { p -> p.eventCount30d } }
            Log.i(
                TAG,
                "scan done: apps=${it.apps.size} opsAvailable=${it.opsAvailable} " +
                    "totalAccessEvents=$totalEvents"
            )
            if (!it.opsAvailable) {
                Log.w(TAG, "AppOps history path UNAVAILABLE — scores degrade to permissions+usage (\"may have\" mode)")
            }
        }
    }

    private fun buildBehavior(
        info: android.content.pm.PackageInfo,
        usage: Map<String, UsageInfo>,
        ops: Map<String, Map<String, OpRecord>>,
        hourHistogram: Map<String, IntArray>,
        opsAvailable: Boolean,
        sizeBytes: Long
    ): AppBehavior? {
        val requested = info.requestedPermissions ?: return null
        val flags = info.requestedPermissionsFlags ?: return null
        val granted = requested.indices
            .filter { flags[it] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 }
            .map { requested[it] }
            .filter { stripGroup(it) in sensitivityNames }
            .toSet()

        val u = usage[info.packageName] ?: UsageInfo()
        val pkgOps = ops[info.packageName] ?: emptyMap()
        val access = pkgOps.mapValues { (op, rec) ->
            PermissionAccess(
                op = op,
                eventCount30d = rec.count,
                backgroundCount30d = rec.background,
                lastAccessMs = if (rec.last > 0) rec.last else null
            )
        }

        val label = try {
            info.applicationInfo?.loadLabel(context.packageManager)?.toString() ?: info.packageName
        } catch (_: Exception) {
            info.packageName
        }

        return AppBehavior(
            packageName = info.packageName,
            appLabel = label,
            grantedSensitivePermissions = granted,
            access = access,
            sessions30d = u.sessions,
            foregroundTimeMs = u.foregroundMs,
            lastOpenMs = if (u.lastOpen > 0) u.lastOpen else null,
            opsAvailable = opsAvailable,
            appSizeBytes = sizeBytes,
            hourHistogram = hourHistogram[info.packageName] ?: IntArray(24)
        )
    }

    private fun appSize(packageName: String): Long = try {
        val uuid = Class.forName("android.os.StorageManager")
            .getField("UUID_DEFAULT").get(null) as java.util.UUID
        val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        val stats = ssm.queryStatsForPackage(uuid, packageName, android.os.Process.myUserHandle())
        stats.appBytes + stats.cacheBytes
    } catch (_: Throwable) {
        0L
    }

    private fun stripGroup(permission: String): String =
        permission.substringAfterLast('.', permission).uppercase()

    private val sensitivityNames = setOf(
        "READ_CONTACTS", "RECORD_AUDIO", "READ_CALL_LOG", "READ_SMS",
        "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "CAMERA",
        "READ_PHONE_STATE", "READ_EXTERNAL_STORAGE",
        "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO"
    )

    private fun collectUsage(from: Long, to: Long): Map<String, UsageInfo> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val map = HashMap<String, UsageInfo>()

        for (s in usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, from, to) ?: emptyList()) {
            val u = map.getOrPut(s.packageName) { UsageInfo() }
            u.foregroundMs += s.totalTimeInForeground
            if (s.lastTimeUsed > u.lastOpen) u.lastOpen = s.lastTimeUsed
        }

        val events = usm.queryEvents(from, to)
        val resumed = HashSet<String>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> resumed.add(event.packageName)
                UsageEvents.Event.ACTIVITY_PAUSED -> {
                    if (resumed.remove(event.packageName)) {
                        map.getOrPut(event.packageName) { UsageInfo() }.sessions += 1
                    }
                }
            }
        }
        for (pkg in resumed) map.getOrPut(pkg) { UsageInfo() }.sessions += 1
        return map
    }

    /**
     * AppOps history classes are hidden APIs, so this path uses reflection and
     * degrades gracefully: on any failure we return no ops and the score
     * engine falls back to granted-permissions + usage evidence, with UI copy
     * phrased as "may have" rather than "did".
     */
    private fun collectOps(
        from: Long,
        to: Long
    ): Triple<Map<String, Map<String, OpRecord>>, Map<String, IntArray>, Boolean> {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val builderClass = Class.forName("android.app.AppOpsManager\$HistoricalOpsRequest\$Builder")
            val ctor = builderClass.constructors.firstOrNull { it.parameterCount == 2 }
            if (ctor == null) {
                Log.w(
                    TAG,
                    "HistoricalOpsRequest.Builder has no (long,long) ctor; available: " +
                        builderClass.constructors.joinToString { c ->
                            c.parameterTypes.joinToString(prefix = "(", postfix = ")") { it.simpleName }
                        }
                )
                return Triple(emptyMap(), emptyMap(), false)
            }
            val builder = ctor.newInstance(from, to)
            val request = builderClass.getMethod("build").invoke(builder)

            val latch = CountDownLatch(1)
            var result: Any? = null
            val executor = Executors.newSingleThreadExecutor()
            appOps.javaClass.getMethod(
                "getHistoricalOps",
                request.javaClass,
                java.util.concurrent.Executor::class.java,
                java.util.function.Consumer::class.java
            ).invoke(
                appOps,
                request,
                executor,
                java.util.function.Consumer<Any> { ops ->
                    result = ops
                    latch.countDown()
                }
            )
            if (!latch.await(30, TimeUnit.SECONDS)) {
                Log.w(TAG, "getHistoricalOps callback timed out after 30s")
                return Triple(emptyMap(), emptyMap(), false)
            }
            val historicalOps = result
            if (historicalOps == null) {
                Log.w(TAG, "getHistoricalOps callback completed but delivered a null result")
                return Triple(emptyMap(), emptyMap(), false)
            }

            val map = HashMap<String, HashMap<String, OpRecord>>()
            val hours = HashMap<String, IntArray>()
            var any = false
            var uidOps = 0
            var pkgOps = 0
            val calendar = Calendar.getInstance()
            for (uidOp in historicalOps.javaClass.getMethod("getUidOps").invoke(historicalOps) as List<*>) {
                uidOps += 1
                for (pkgOp in uidOp!!.javaClass.getMethod("getPackageOps").invoke(uidOp) as List<*>) {
                    pkgOps += 1
                    val pkgName = pkgOp!!.javaClass.getMethod("getPackageName").invoke(pkgOp) as String
                    for (op in pkgOp.javaClass.getMethod("getOps").invoke(pkgOp) as List<*>) {
                        val opName = op!!.javaClass.getMethod("getOpName").invoke(op) as String
                        val eventCount = op.javaClass.getMethod("getEventCount").invoke(op) as Int
                        for (i in 0 until eventCount) {
                            val ev = op.javaClass.getMethod("getEvent", Int::class.javaPrimitiveType).invoke(op, i)!!
                            val noteTime = ev.javaClass.getMethod("getNoteTime").invoke(ev) as Long
                            if (noteTime < from) continue
                            val foreground = ev.javaClass.getMethod("isForeground").invoke(ev) as Boolean
                            val perPkg = map.getOrPut(pkgName) { HashMap() }
                            val rec = perPkg.getOrPut(opName) { OpRecord() }
                            rec.count += 1
                            if (!foreground) rec.background += 1
                            if (noteTime > rec.last) rec.last = noteTime
                            calendar.timeInMillis = noteTime
                            hours.getOrPut(pkgName) { IntArray(24) }[calendar.get(Calendar.HOUR_OF_DAY)] += 1
                            any = true
                        }
                    }
                }
            }
            Log.i(TAG, "ops traversal: uidOps=$uidOps packageOps=$pkgOps appsWithEvents=${map.size}")
            if (!any) {
                Log.w(TAG, "ops path reachable but returned zero events (fresh install window, or history disabled on this ROM)")
            }
            Triple(map, hours, any).also { (ops, _, ok) ->
                if (ok) {
                    val top = ops.entries.sortedByDescending { e -> e.value.values.sumOf { it.count } }
                        .take(5).joinToString { e -> "${e.key}=${e.value.values.sumOf { p -> p.count }}" }
                    Log.i(TAG, "ops path OK, top packages by events: $top")
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "getHistoricalOps path failed: ${t.javaClass.simpleName}: ${t.message}", t)
            Triple(emptyMap(), emptyMap(), false)
        }
    }
}
