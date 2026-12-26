package com.reelreminder.app.cloud

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.reelreminder.app.ReelReminderApplication
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that performs debounced automatic backup to the owner's
 * Google Drive appDataFolder when connected and online.
 */
class CloudBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = CloudBackupPrefs(applicationContext)
        val status = prefs.load()
        if (!status.connected || !status.autoBackupEnabled) {
            return Result.success()
        }

        val app = applicationContext as ReelReminderApplication
        val driveClient = RestDriveAppDataClient(
            accessTokenProvider = { CloudAuthHelper.authorizeSilently(applicationContext) },
            onUnauthorized = { stale -> CloudAuthHelper.invalidateAndRefreshSilently(applicationContext, stale) }
        )
        val manager = CloudBackupManager(
            driveClient = driveClient,
            localData = CloudBackupAndroidDataSource(app),
            stateStore = prefs
        )

        return when (val outcome = manager.backupNow()) {
            is CloudBackupOutcome.Uploaded -> Result.success()
            is CloudBackupOutcome.SkippedEmpty -> Result.success()
            is CloudBackupOutcome.AuthExpired -> Result.failure()
            is CloudBackupOutcome.Failed -> if (outcome.transient && runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}

object CloudBackupScheduler {
    private const val UNIQUE_WORK_NAME = "reelreminder_auto_cloud_backup"
    private const val DEBOUNCE_SECONDS = 15L

    fun enqueueIfEnabled(context: Context) {
        val status = CloudBackupPrefs(context).load()
        if (!status.connected || !status.autoBackupEnabled) return

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
            .setConstraints(constraints)
            .setInitialDelay(DEBOUNCE_SECONDS, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun cancel(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
