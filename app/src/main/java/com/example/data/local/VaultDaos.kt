package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {
    @Query("SELECT * FROM albums ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums ORDER BY name ASC")
    suspend fun getAllSnapshot(): List<AlbumEntity>

    @Query("SELECT * FROM albums WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AlbumEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(album: AlbumEntity)

    @Update
    suspend fun update(album: AlbumEntity)

    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY importedAt DESC")
    suspend fun getAllSnapshot(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE albumId = :albumId ORDER BY importedAt DESC")
    fun observeByAlbum(albumId: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE sha256Hash = :hash LIMIT 1")
    suspend fun findBySha256(hash: String): MediaItemEntity?

    @Query("SELECT COUNT(*) FROM media_items WHERE mediaType = :type")
    fun observeCountByType(type: MediaType): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM media_items")
    fun observeTotalSizeBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaItemEntity)

    @Update
    suspend fun update(item: MediaItemEntity)

    @Query("UPDATE media_items SET albumId = :albumId WHERE id IN (:ids)")
    suspend fun moveItemsToAlbum(ids: List<String>, albumId: String?)

    @Query("UPDATE media_items SET driveFileId = :driveFileId, backupStatus = :status, lastBackedUpAt = :timestamp WHERE id = :id")
    suspend fun markBackupResult(id: String, driveFileId: String?, status: BackupStatus, timestamp: Long?)

    @Query("DELETE FROM media_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM backup_records ORDER BY startedAt DESC")
    fun observeHistory(): Flow<List<BackupRecordEntity>>

    @Query("SELECT * FROM backup_records WHERE status = 'BACKED_UP' ORDER BY completedAt DESC LIMIT 1")
    fun observeLastSuccessfulBackup(): Flow<BackupRecordEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: BackupRecordEntity)
}
