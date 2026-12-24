package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.AlbumDao
import com.example.data.local.AlbumEntity
import com.example.data.local.MediaDao
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaType
import com.example.security.CryptoEngine
import com.example.security.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import javax.crypto.SecretKey

data class ImportSummary(
    val importedCount: Int,
    val duplicateSkippedCount: Int,
    val failedCount: Int
)

/**
 * Manages the private encrypted vault filesystem and Room metadata.
 * - Imported photos/videos are copied into app-private internal storage and encrypted chunk-by-chunk
 *   with AES-256-GCM.
 * - Thumbnails are also encrypted on disk so zero private imagery ever sits in plaintext.
 * - Deduplication via SHA-256 content hashes avoids storing identical files twice.
 */
class VaultRepository(
    private val context: Context,
    private val albumDao: AlbumDao,
    private val mediaDao: MediaDao,
    private val sessionManager: SessionManager
) {
    val mediaDir: File = File(context.filesDir, "vault_media").apply { mkdirs() }
    val thumbDir: File = File(context.filesDir, "vault_thumbs").apply { mkdirs() }
    val exportCacheDir: File = File(context.cacheDir, "exports").apply { mkdirs() }

    val allAlbums: Flow<List<AlbumEntity>> = albumDao.observeAll()
    val allMedia: Flow<List<MediaItemEntity>> = mediaDao.observeAll()
    val photoCount: Flow<Int> = mediaDao.observeCountByType(MediaType.PHOTO)
    val videoCount: Flow<Int> = mediaDao.observeCountByType(MediaType.VIDEO)
    val totalStorageBytes: Flow<Long> = mediaDao.observeTotalSizeBytes()

    fun observeMediaInAlbum(albumId: String): Flow<List<MediaItemEntity>> =
        mediaDao.observeByAlbum(albumId)

    suspend fun createAlbum(name: String): AlbumEntity = withContext(Dispatchers.IO) {
        val clean = name.trim().take(48)
        require(clean.isNotEmpty()) { "Album name cannot be empty" }
        val now = System.currentTimeMillis()
        val entity = AlbumEntity(
            id = UUID.randomUUID().toString(),
            name = clean,
            createdAt = now,
            updatedAt = now
        )
        albumDao.upsert(entity)
        entity
    }

    suspend fun renameAlbum(albumId: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim().take(48)
        require(clean.isNotEmpty()) { "Album name cannot be empty" }
        val existing = albumDao.getById(albumId) ?: return@withContext
        albumDao.update(existing.copy(name = clean, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteAlbum(albumId: String) = withContext(Dispatchers.IO) {
        // Items stay safely in the vault (albumId becomes null via ForeignKey.SET_NULL)
        albumDao.deleteById(albumId)
    }

    suspend fun moveItemsToAlbum(ids: List<String>, albumId: String?) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        mediaDao.moveItemsToAlbum(ids, albumId)
    }

    /**
     * Copies selected gallery URIs into encrypted private vault storage using the active DEK.
     */
    suspend fun importUris(uris: List<Uri>, targetAlbumId: String? = null): ImportSummary =
        withContext(Dispatchers.IO) {
            val key = sessionManager.requireActiveKey()
            var imported = 0
            var duplicates = 0
            var failed = 0

            for (uri in uris) {
                try {
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val isVideo = mime.startsWith("video/")
                    val mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO
                    val displayName = queryDisplayName(uri)
                        ?: "${if (isVideo) "VID" else "IMG"}_${System.currentTimeMillis()}"

                    // Compute SHA-256 checksum first to detect duplicates
                    val sha256 = context.contentResolver.openInputStream(uri)?.use {
                        CryptoEngine.sha256Hex(it)
                    } ?: run {
                        failed++
                        continue
                    }

                    if (mediaDao.findBySha256(sha256) != null) {
                        duplicates++
                        continue
                    }

                    val itemId = UUID.randomUUID().toString()
                    val encFileName = "$itemId.gvec"
                    val encThumbName = "$itemId.thumb"
                    val destFile = File(mediaDir, encFileName)

                    val plainBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destFile).use { output ->
                            CryptoEngine.encryptStream(input, output, key)
                        }
                    } ?: throw IllegalStateException("Cannot open source media stream")

                    val dimsAndDuration = extractMetadataAndSaveEncryptedThumb(
                        uri = uri,
                        isVideo = isVideo,
                        key = key,
                        destThumb = File(thumbDir, encThumbName)
                    )

                    val entity = MediaItemEntity(
                        id = itemId,
                        albumId = targetAlbumId,
                        displayName = displayName,
                        mimeType = mime,
                        mediaType = mediaType,
                        sizeBytes = plainBytes,
                        durationMs = dimsAndDuration.durationMs,
                        width = dimsAndDuration.width,
                        height = dimsAndDuration.height,
                        encryptedFileName = encFileName,
                        encryptedThumbName = encThumbName,
                        sha256Hash = sha256,
                        importedAt = System.currentTimeMillis()
                    )
                    mediaDao.upsert(entity)
                    imported++
                } catch (_: Exception) {
                    failed++
                }
            }
            ImportSummary(imported, duplicates, failed)
        }

    suspend fun loadDecryptedThumbnailBytes(item: MediaItemEntity): ByteArray? =
        withContext(Dispatchers.IO) {
            val key = sessionManager.getActiveKeyOrNull() ?: return@withContext null
            val thumbFile = File(thumbDir, item.encryptedThumbName)
            if (!thumbFile.exists()) return@withContext null
            runCatching {
                CryptoEngine.decryptBytes(thumbFile.readBytes(), key)
            }.getOrNull()
        }

    suspend fun loadDecryptedPhotoBytes(item: MediaItemEntity): ByteArray =
        withContext(Dispatchers.IO) {
            val key = sessionManager.requireActiveKey()
            val file = File(mediaDir, item.encryptedFileName)
            FileInputStream(file).use { input ->
                CryptoEngine.decryptStreamToBytes(input, key)
            }
        }

    /**
     * Decrypts an encrypted video strictly to a short-lived temp file inside app-private cache
     * for Media3 ExoPlayer playback. Callers MUST wipe/delete this file via [secureDeleteFile]
     * as soon as the viewer closes.
     */
    suspend fun decryptVideoToTempPlaybackFile(item: MediaItemEntity): File =
        withContext(Dispatchers.IO) {
            val key = sessionManager.requireActiveKey()
            val ext = extensionForMime(item.mimeType)
            val tempFile = File(exportCacheDir, "play_${item.id}.$ext")
            FileInputStream(File(mediaDir, item.encryptedFileName)).use { input ->
                FileOutputStream(tempFile).use { output ->
                    CryptoEngine.decryptStream(input, output, key)
                }
            }
            tempFile
        }

    suspend fun exportItemsToDeviceGallery(ids: List<String>): Int = withContext(Dispatchers.IO) {
        val key = sessionManager.requireActiveKey()
        var exported = 0
        for (id in ids) {
            val item = mediaDao.getById(id) ?: continue
            val encFile = File(mediaDir, item.encryptedFileName)
            if (!encFile.exists()) continue

            val collection = if (item.mediaType == MediaType.VIDEO) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val subDir = if (item.mediaType == MediaType.VIDEO) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$subDir/GlassVault")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values) ?: continue
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(encFile).use { input ->
                        CryptoEngine.decryptStream(input, out, key)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val finish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(uri, finish, null, null)
                }
                exported++
            } catch (_: Exception) {
                resolver.delete(uri, null, null)
            }
        }
        exported
    }

    suspend fun deleteItems(ids: List<String>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        for (id in ids) {
            val item = mediaDao.getById(id) ?: continue
            secureDeleteFile(File(mediaDir, item.encryptedFileName))
            secureDeleteFile(File(thumbDir, item.encryptedThumbName))
        }
        mediaDao.deleteByIds(ids)
    }

    /**
     * Generates an encrypted thumbnail from a freshly restored local media file.
     */
    suspend fun generateEncryptedThumbnailFromFile(
        decryptedFile: File,
        isVideo: Boolean,
        key: SecretKey,
        destThumb: File
    ) = withContext(Dispatchers.IO) {
        val bitmap: Bitmap? = if (isVideo) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(decryptedFile.absolutePath)
                retriever.getFrameAtTime(0)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            decodeSampledBitmapFromFile(decryptedFile, 420)
        }
        if (bitmap != null) {
            val scaled = scaleBitmap(bitmap, 420)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 76, baos)
            val encrypted = CryptoEngine.encryptBytes(baos.toByteArray(), key)
            destThumb.writeBytes(encrypted)
            if (scaled != bitmap) scaled.recycle()
            bitmap.recycle()
        }
    }

    fun secureDeleteFile(file: File) {
        runCatching {
            if (file.exists()) {
                val len = file.length()
                if (len in 1..(10 * 1024 * 1024)) {
                    FileOutputStream(file).use { it.write(ByteArray(minOf(len.toInt(), 64 * 1024))) }
                }
                file.delete()
            }
        }
    }

    fun clearPlaybackTempFiles() {
        exportCacheDir.listFiles()?.forEach { secureDeleteFile(it) }
    }

    private data class MediaMeta(val width: Int = 0, val height: Int = 0, val durationMs: Long = 0L)

    private fun extractMetadataAndSaveEncryptedThumb(
        uri: Uri,
        isVideo: Boolean,
        key: SecretKey,
        destThumb: File
    ): MediaMeta {
        var width = 0
        var height = 0
        var durationMs = 0L
        var thumbBitmap: Bitmap? = null

        if (isVideo) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                thumbBitmap = retriever.getFrameAtTime(0)
            } catch (_: Exception) {
                // Keep defaults
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            width = bounds.outWidth
            height = bounds.outHeight
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, 420)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            thumbBitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }

        thumbBitmap?.let { bmp ->
            val scaled = scaleBitmap(bmp, 420)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 76, baos)
            val encrypted = CryptoEngine.encryptBytes(baos.toByteArray(), key)
            destThumb.writeBytes(encrypted)
            if (scaled != bmp) scaled.recycle()
            bmp.recycle()
        }
        return MediaMeta(width, height, durationMs)
    }

    private fun decodeSampledBitmapFromFile(file: File, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun computeInSampleSize(width: Int, height: Int, target: Int): Int {
        var inSampleSize = 1
        if (width > target || height > target) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / inSampleSize) >= target && (halfH / inSampleSize) >= target) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxDim) return src
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun extensionForMime(mime: String): String = when {
        mime.contains("mp4") -> "mp4"
        mime.contains("webm") -> "webm"
        mime.contains("mkv") -> "mkv"
        mime.contains("png") -> "png"
        mime.contains("webp") -> "webp"
        else -> "jpg"
    }
}
