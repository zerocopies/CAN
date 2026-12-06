package com.apptrust.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.apptrust.data.AccessEventRecord
import com.apptrust.data.AppSnapshot
import com.apptrust.data.AppTrustDatabase
import com.apptrust.data.Signing
import com.apptrust.scan.AppScanner
import com.apptrust.score.ScoreEngine
import java.util.concurrent.TimeUnit

class ScanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val result = AppScanner(applicationContext).scan(windowDays = 30)
        val db = AppTrustDatabase.get(applicationContext)
        val now = System.currentTimeMillis()

        val snapshots = result.apps.map {
            AppSnapshot(
                appSignature = Signing.signature(it.packageName),
                label = it.appLabel,
                score = ScoreEngine.score(it).score,
                scannedAt = now
            )
        }
        val events = result.apps.flatMap { app ->
            val sig = Signing.signature(app.packageName)
            app.access.values.map { pa ->
                AccessEventRecord(
                    appSignature = sig,
                    permissionOp = pa.op,
                    timeBucket = now / DAY_MS,
                    foreground = pa.backgroundCount30d < pa.eventCount30d,
                    count = pa.eventCount30d
                )
            }
        }
        db.dao().insertSnapshots(snapshots)
        db.dao().insertEvents(events)
        db.dao().pruneEventsBefore(now / DAY_MS - 90)

        return Result.success()
    }

    companion object {
        private const val DAY_MS = 24L * 60 * 60 * 1000

        fun scheduleDaily(context: Context) {
            val request = PeriodicWorkRequestBuilder<ScanWorker>(1, TimeUnit.DAYS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "daily-scan",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
