package com.berkeozkul.babylog.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.berkeozkul.babylog.AppGraph
import com.berkeozkul.babylog.widget.BebekWidgetProvider
import java.util.concurrent.TimeUnit

/**
 * Uygulama kapalıyken aile verisini eşitler ve ana ekran widget'ını yeniler.
 * Android'in izin verdiği en sık aralık 15 dakikadır; sistem pil durumuna göre geciktirebilir.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = AppGraph.repository(applicationContext)
        val sync = FamilySyncController(repo)
        if (sync.familyCode().isNullOrBlank()) return Result.success()
        val ok = runCatching { sync.syncOnce() }.isSuccess
        runCatching { BebekWidgetProvider.updateAll(applicationContext) }
        return if (ok) Result.success() else Result.retry()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("family_sync", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
