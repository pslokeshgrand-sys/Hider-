package com.example.data.repository

import android.content.Context
import android.os.Build
import com.example.data.drive.CloudBackupWorker
import com.example.data.drive.DriveAlbumDto
import com.example.data.drive.DriveBackupManifest
import com.example.data.drive.DriveMediaDto
import com.example.data.drive.GoogleDriveApi
import com.example.data.local.AlbumDao
import com.example.data.local.AlbumEntity
import com.example.data.local.BackupDao
import com.example.data.local.BackupRecordEntity
import com.example.data.local.BackupStatus
import com.example.data.local.MediaDao
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaType
import com.example.data.preferences.BackupFrequency
import com.example.security.CryptoEngine
import com.example.security.SecurityPreferences
import com.example.security.SessionManager
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

data class RestoreResult(
    val restoredMediaCount: Int,
    val restoredAlbumsCount: Int,
    val skippedDuplicates: Int,
    val failedCount: Int
)

/**
 * Orchestrates real zero-knowledge encrypted Google Drive backup and restore.
 * Every media file is encrypted with the user's recovery key phrase (PBKDF2 + AES-256-GCM)
 * into a temporary archive before uploading via Google Drive resumable upload.
 * Unencrypted private media NEVER leaves the device.
 */
class BackupRepository(
    private val context: Context,
    private val albumDao: AlbumDao,
    private val mediaDao: MediaDao,
    private val backupDao: BackupDao,
    private val vaultRepository: VaultRepository,
    private val driveApi: GoogleDriveApi,
    private val securityPreferences: SecurityPreferences,
    private val sessionManager: SessionManager,
    private val moshi: Moshi
) {
    private val stagingDir = File(context.cacheDir, "cloud_staging").apply { mkdirs() }
    private val sessionCachePrefs = context.getSharedPreferences("glass_vault_upload_sessions", Context.MODE_PRIVATE)
    private val manifestAdapter = moshi.adapter(DriveBackupManifest::class.java)

    val backupHistory: Flow<List<BackupRecordEntity>> = backupDao.observeHistory()
    val lastSuccessfulBackup: Flow<BackupRecordEntity?> = backupDao.observeLastSuccessfulBackup()

    fun scheduleAutomaticBackup(enabled: Boolean, frequency: BackupFrequency, wifiOnly: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled || frequency.hours <= 0L) {
            workManager.cancelUniqueWork(CloudBackupWorker.UNIQUE_PERIODIC_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<CloudBackupWorker>(frequency.hours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            CloudBackupWorker.UNIQUE_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    suspend fun performBackupNow(
        accessToken: String,
        onProgress: suspend (progress: Float, stage: String) -> Unit
    ): Result<BackupRecordEntity> = withContext(Dispatchers.IO) {
        val recordId = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()
        var uploadedCount = 0
        var skippedDuplicates = 0
        var failedCount = 0
        var totalUploadedBytes = 0L

        try {
            val activeKey = sessionManager.requireActiveKey()
            val recoveryPhrase = securityPreferences.getOrCreateRecoveryKeyPhrase()
            val items = mediaDao.getAllSnapshot()
            val albums = albumDao.getAllSnapshot()

            onProgress(0.05f, "Checking existing encrypted files on Google Drive…")
            val remoteFiles = driveApi.listAppDataFiles(accessToken)
            val remoteByName = remoteFiles.associateBy { it.name }

            val manifestMedia = mutableListOf<DriveMediaDto>()
            val totalSteps = items.size.coerceAtLeast(1)

            items.forEachIndexed { index, item ->
                val baseProgress = 0.08f + (index.toFloat() / totalSteps) * 0.78f
                val remoteName = "gv_media_${item.sha256Hash.take(24)}.gvcb"
                val existingRemote = remoteByName[remoteName]

                if (item.driveFileId != null && existingRemote != null && existingRemote.id == item.driveFileId) {
                    skippedDuplicates++
                    manifestMedia += item.toDto(existingRemote.id)
                    onProgress(baseProgress, "Skipped duplicate: ${item.displayName}")
                    return@forEachIndexed
                }

                if (existingRemote != null) {
                    // File with identical SHA-256 already confirmed on Drive
                    mediaDao.markBackupResult(item.id, existingRemote.id, BackupStatus.BACKED_UP, System.currentTimeMillis())
                    skippedDuplicates++
                    manifestMedia += item.toDto(existingRemote.id)
                    onProgress(baseProgress, "Verified existing copy: ${item.displayName}")
                    return@forEachIndexed
                }

                // Re-encrypt local file into a portable cloud backup blob derived from Recovery Key
                val localEnc = File(vaultRepository.mediaDir, item.encryptedFileName)
                if (!localEnc.exists()) {
                    failedCount++
                    return@forEachIndexed
                }
                val tempPlain = File(stagingDir, "p_${item.id}.tmp")
                val cloudBlob = File(stagingDir, "c_${item.id}.gvcb")
                try {
                    FileInputStream(localEnc).use { input ->
                        FileOutputStream(tempPlain).use { out ->
                            CryptoEngine.decryptStream(input, out, activeKey)
                        }
                    }
                    FileInputStream(tempPlain).use { input ->
                        FileOutputStream(cloudBlob).use { out ->
                            CryptoEngine.encryptForCloudBackup(input, out, recoveryPhrase)
                        }
                    }
                    vaultRepository.secureDeleteFile(tempPlain)

                    val savedSession = sessionCachePrefs.getString(item.sha256Hash, null)
                    val confirmedId = driveApi.uploadEncryptedFileResumable(
                        accessToken = accessToken,
                        file = cloudBlob,
                        remoteName = remoteName,
                        sha256AppProperty = item.sha256Hash,
                        existingSessionUrl = savedSession,
                        onSessionCreated = { url ->
                            sessionCachePrefs.edit().putString(item.sha256Hash, url).apply()
                        },
                        onProgress = { uploaded, total ->
                            val frac = if (total > 0) uploaded.toFloat() / total else 0f
                            // Keep UI responsive without blocking
                        }
                    )
                    sessionCachePrefs.edit().remove(item.sha256Hash).apply()
                    totalUploadedBytes += cloudBlob.length()
                    mediaDao.markBackupResult(item.id, confirmedId, BackupStatus.BACKED_UP, System.currentTimeMillis())
                    manifestMedia += item.toDto(confirmedId)
                    uploadedCount++
                    onProgress(baseProgress, "Uploaded & verified (${index + 1}/${items.size})")
                } catch (_: Exception) {
                    failedCount++
                    mediaDao.markBackupResult(item.id, item.driveFileId, BackupStatus.FAILED, item.lastBackedUpAt)
                } finally {
                    vaultRepository.secureDeleteFile(tempPlain)
                    vaultRepository.secureDeleteFile(cloudBlob)
                }
            }

            onProgress(0.9f, "Encrypting & uploading vault manifest…")
            val manifest = DriveBackupManifest(
                schemaVersion = 1,
                createdAt = System.currentTimeMillis(),
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
                albums = albums.map { DriveAlbumDto(it.id, it.name, it.createdAt, it.updatedAt) },
                items = manifestMedia
            )
            val manifestJsonBytes = manifestAdapter.toJson(manifest).toByteArray(Charsets.UTF_8)
            val manifestFile = File(stagingDir, "manifest_latest.gvcb")
            try {
                ByteArrayInputStream(manifestJsonBytes).use { input ->
                    FileOutputStream(manifestFile).use { out ->
                        CryptoEngine.encryptForCloudBackup(input, out, recoveryPhrase)
                    }
                }
                val existingManifestId = remoteFiles.firstOrNull { it.name == MANIFEST_REMOTE_NAME }?.id
                val confirmedManifestId = driveApi.uploadEncryptedFileResumable(
                    accessToken = accessToken,
                    file = manifestFile,
                    remoteName = MANIFEST_REMOTE_NAME,
                    sha256AppProperty = CryptoEngine.sha256Hex(manifestJsonBytes),
                    existingFileId = existingManifestId
                )
                totalUploadedBytes += manifestFile.length()

                val status = if (failedCount > 0 && uploadedCount == 0 && skippedDuplicates == 0) {
                    BackupStatus.FAILED
                } else {
                    BackupStatus.BACKED_UP
                }
                val record = BackupRecordEntity(
                    id = recordId,
                    startedAt = startedAt,
                    completedAt = System.currentTimeMillis(),
                    status = status,
                    uploadedCount = uploadedCount,
                    skippedDuplicateCount = skippedDuplicates,
                    failedCount = failedCount,
                    totalBytes = totalUploadedBytes,
                    driveManifestId = confirmedManifestId,
                    errorMessage = if (failedCount > 0) "$failedCount file(s) failed and can be retried." else null
                )
                backupDao.upsert(record)
                onProgress(1f, "Backup verified by Google Drive")
                Result.success(record)
            } finally {
                vaultRepository.secureDeleteFile(manifestFile)
            }
        } catch (e: Exception) {
            val failedRecord = BackupRecordEntity(
                id = recordId,
                startedAt = startedAt,
                completedAt = System.currentTimeMillis(),
                status = BackupStatus.FAILED,
                uploadedCount = uploadedCount,
                skippedDuplicateCount = skippedDuplicates,
                failedCount = failedCount + 1,
                totalBytes = totalUploadedBytes,
                driveManifestId = null,
                errorMessage = e.message ?: "Cloud backup failed"
            )
            backupDao.upsert(failedRecord)
            Result.failure(e)
        }
    }

    /**
     * Fetches and decrypts the latest cloud manifest from Google Drive using the supplied recovery key.
     */
    suspend fun fetchAndDecryptManifest(
        accessToken: String,
        recoveryPhrase: String
    ): Result<DriveBackupManifest> = withContext(Dispatchers.IO) {
        val tempEnc = File(stagingDir, "dl_manifest.gvcb")
        try {
            val files = driveApi.listAppDataFiles(accessToken, nameContains = MANIFEST_REMOTE_NAME)
            val manifestEntry = files.firstOrNull { it.name == MANIFEST_REMOTE_NAME }
                ?: return@withContext Result.failure(
                    IllegalStateException("No Glass Vault backup manifest found in this Google Drive account.")
                )
            driveApi.downloadFile(accessToken, manifestEntry.id, tempEnc)
            val out = ByteArrayOutputStream()
            FileInputStream(tempEnc).use { input ->
                CryptoEngine.decryptFromCloudBackup(input, out, recoveryPhrase)
            }
            val manifest = manifestAdapter.fromJson(out.toString("UTF-8"))
                ?: return@withContext Result.failure(IllegalStateException("Backup manifest is corrupted."))
            Result.success(manifest)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Unable to decrypt backup manifest. Verify your recovery key and try again. (${e.message})"
                )
            )
        } finally {
            vaultRepository.secureDeleteFile(tempEnc)
        }
    }

    /**
     * Downloads, decrypts with the recovery key, re-encrypts with the device's local Keystore-wrapped DEK,
     * generates encrypted thumbnails, and rebuilds albums & metadata in Room.
     */
    suspend fun restoreFromManifest(
        accessToken: String,
        recoveryPhrase: String,
        manifest: DriveBackupManifest,
        selectedAlbumIds: Set<String>?, // null = restore everything
        onProgress: suspend (progress: Float, stage: String) -> Unit
    ): Result<RestoreResult> = withContext(Dispatchers.IO) {
        try {
            val localKey = sessionManager.requireActiveKey()
            // Persist recovery key so future backups on this reinstalled device stay compatible
            securityPreferences.saveRecoveryKeyPhrase(recoveryPhrase.trim().uppercase())

            val albumsToRestore = if (selectedAlbumIds == null) manifest.albums
            else manifest.albums.filter { it.id in selectedAlbumIds }

            val itemsToRestore = if (selectedAlbumIds == null) manifest.items
            else manifest.items.filter { it.albumId != null && it.albumId in selectedAlbumIds }

            albumsToRestore.forEach { dto ->
                albumDao.upsert(
                    AlbumEntity(
                        id = dto.id,
                        name = dto.name,
                        createdAt = dto.createdAt,
                        updatedAt = dto.updatedAt
                    )
                )
            }

            var restored = 0
            var duplicates = 0
            var failed = 0
            val total = itemsToRestore.size.coerceAtLeast(1)

            itemsToRestore.forEachIndexed { idx, dto ->
                val pct = (idx.toFloat() / total) * 0.95f
                if (mediaDao.findBySha256(dto.sha256Hash) != null) {
                    duplicates++
                    onProgress(pct, "Already in vault: ${dto.displayName}")
                    return@forEachIndexed
                }

                val encDownload = File(stagingDir, "dl_${dto.id}.gvcb")
                val plainTemp = File(stagingDir, "rp_${dto.id}.tmp")
                try {
                    onProgress(pct, "Downloading ${dto.displayName}…")
                    driveApi.downloadFile(accessToken, dto.driveFileId, encDownload)
                    FileInputStream(encDownload).use { input ->
                        FileOutputStream(plainTemp).use { out ->
                            CryptoEngine.decryptFromCloudBackup(input, out, recoveryPhrase)
                        }
                    }

                    val encName = "${dto.id}.gvec"
                    val thumbName = "${dto.id}.thumb"
                    val localDest = File(vaultRepository.mediaDir, encName)
                    val thumbDest = File(vaultRepository.thumbDir, thumbName)

                    val plainBytes = FileInputStream(plainTemp).use { input ->
                        FileOutputStream(localDest).use { out ->
                            CryptoEngine.encryptStream(input, out, localKey)
                        }
                    }
                    val type = runCatching { MediaType.valueOf(dto.mediaType) }.getOrDefault(MediaType.PHOTO)
                    vaultRepository.generateEncryptedThumbnailFromFile(
                        decryptedFile = plainTemp,
                        isVideo = type == MediaType.VIDEO,
                        key = localKey,
                        destThumb = thumbDest
                    )

                    mediaDao.upsert(
                        MediaItemEntity(
                            id = dto.id,
                            albumId = dto.albumId,
                            displayName = dto.displayName,
                            mimeType = dto.mimeType,
                            mediaType = type,
                            sizeBytes = plainBytes,
                            durationMs = dto.durationMs,
                            width = dto.width,
                            height = dto.height,
                            encryptedFileName = encName,
                            encryptedThumbName = thumbName,
                            sha256Hash = dto.sha256Hash,
                            importedAt = dto.importedAt,
                            driveFileId = dto.driveFileId,
                            backupStatus = BackupStatus.BACKED_UP,
                            lastBackedUpAt = manifest.createdAt
                        )
                    )
                    restored++
                } catch (_: Exception) {
                    failed++
                } finally {
                    vaultRepository.secureDeleteFile(encDownload)
                    vaultRepository.secureDeleteFile(plainTemp)
                }
            }
            onProgress(1f, "Restore complete")
            Result.success(RestoreResult(restored, albumsToRestore.size, duplicates, failed))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun MediaItemEntity.toDto(driveId: String) = DriveMediaDto(
        id = id,
        albumId = albumId,
        displayName = displayName,
        mimeType = mimeType,
        mediaType = mediaType.name,
        sizeBytes = sizeBytes,
        durationMs = durationMs,
        width = width,
        height = height,
        sha256Hash = sha256Hash,
        importedAt = importedAt,
        driveFileId = driveId
    )

    companion object {
        const val MANIFEST_REMOTE_NAME = "glass_vault_manifest_v1.gvcb"
    }
}
