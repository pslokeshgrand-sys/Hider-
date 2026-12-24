package com.example.data.drive

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.GlassVaultApp

/**
 * WorkManager worker executing real encrypted Google Drive backups in the background.
 * Uses the active in-memory session key and recovery key phrase wrapped by Android Keystore.
 * Strictly refuses to claim success without confirmed Drive file IDs.
 */
class CloudBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? GlassVaultApp)?.container
            ?: return Result.failure(workDataOf(KEY_ERROR to "App container unavailable"))

        val accessToken = inputData.getString(KEY_ACCESS_TOKEN)
        if (accessToken.isNullOrBlank()) {
            // Try silent token authorization when launched automatically on schedule
            val outcome = container.googleAuthManager.requestDriveAccessToken()
            if (outcome !is DriveAuthOutcome.Authorized) {
                val msg = if (outcome is DriveAuthOutcome.Error) outcome.message
                else "Interactive Google Drive sign-in is required before automatic backup can run."
                return Result.failure(workDataOf(KEY_ERROR to msg))
            }
            return runBackup(container, outcome.accessToken)
        }
        return runBackup(container, accessToken)
    }

    private suspend fun runBackup(
        container: com.example.di.AppContainer,
        accessToken: String
    ): Result {
        val outcome = container.backupRepository.performBackupNow(accessToken) { progress, label ->
            setProgressAsync(
                workDataOf(
                    KEY_PROGRESS to progress,
                    KEY_STAGE to label
                )
            )
        }
        return outcome.fold(
            onSuccess = { record ->
                Result.success(
                    workDataOf(
                        KEY_UPLOADED_COUNT to record.uploadedCount,
                        KEY_SKIPPED_COUNT to record.skippedDuplicateCount
                    )
                )
            },
            onFailure = { err ->
                Result.failure(workDataOf(KEY_ERROR to (err.message ?: "Backup failed")))
            }
        )
    }

    companion object {
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_PROGRESS = "progress"
        const val KEY_STAGE = "stage"
        const val KEY_ERROR = "error"
        const val KEY_UPLOADED_COUNT = "uploaded_count"
        const val KEY_SKIPPED_COUNT = "skipped_count"
        const val UNIQUE_PERIODIC_NAME = "glass_vault_periodic_backup"
        const val UNIQUE_ONE_TIME_NAME = "glass_vault_manual_backup"
    }
}
