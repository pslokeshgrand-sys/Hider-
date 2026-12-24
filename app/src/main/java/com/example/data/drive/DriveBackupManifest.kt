package com.example.data.drive

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DriveAlbumDto(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class DriveMediaDto(
    val id: String,
    val albumId: String?,
    val displayName: String,
    val mimeType: String,
    val mediaType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sha256Hash: String,
    val importedAt: Long,
    val driveFileId: String
)

@JsonClass(generateAdapter = true)
data class DriveBackupManifest(
    val schemaVersion: Int = 1,
    val createdAt: Long,
    val deviceModel: String,
    val albums: List<DriveAlbumDto>,
    val items: List<DriveMediaDto>
)

@JsonClass(generateAdapter = true)
data class DriveFileSummary(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedTime: String?
)
