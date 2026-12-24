package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MediaType {
    PHOTO, VIDEO
}

enum class BackupStatus {
    PENDING, BACKED_UP, FAILED
}

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "media_items",
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["albumId"]),
        Index(value = ["sha256Hash"], unique = false)
    ]
)
data class MediaItemEntity(
    @PrimaryKey val id: String,
    val albumId: String? = null,
    val displayName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val encryptedFileName: String,
    val encryptedThumbName: String,
    val sha256Hash: String,
    val importedAt: Long = System.currentTimeMillis(),
    val driveFileId: String? = null,
    val backupStatus: BackupStatus = BackupStatus.PENDING,
    val lastBackedUpAt: Long? = null
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val completedAt: Long?,
    val status: BackupStatus,
    val uploadedCount: Int,
    val skippedDuplicateCount: Int,
    val failedCount: Int,
    val totalBytes: Long,
    val driveManifestId: String?,
    val errorMessage: String?
)
