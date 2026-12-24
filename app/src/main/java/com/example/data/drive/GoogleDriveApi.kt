package com.example.data.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Production Google Drive REST API v3 client operating strictly inside `appDataFolder`
 * (hidden per-app cloud container accessible only by Glass Vault with the user's OAuth token).
 *
 * Implements:
 * - Resumable upload protocol with HTTP 308 range resume for interrupted uploads.
 * - Real upload confirmation parsing (`id` must be returned by Google Drive).
 * - Duplicate listing and binary streaming download.
 */
class GoogleDriveApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()
    private val octetMediaType = "application/octet-stream".toMediaType()

    suspend fun listAppDataFiles(accessToken: String, nameContains: String? = null): List<DriveFileSummary> =
        withContext(Dispatchers.IO) {
            val query = buildString {
                append("trashed = false")
                if (!nameContains.isNullOrBlank()) {
                    val safe = nameContains.replace("'", "\\'")
                    append(" and name contains '")
                    append(safe)
                    append("'")
                }
            }
            val encodedQ = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder" +
                "&q=$encodedQ&fields=files(id,name,size,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=100"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Drive list failed (${response.code}): ${extractError(body)}")
                }
                val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                val out = mutableListOf<DriveFileSummary>()
                for (i in 0 until files.length()) {
                    val f = files.getJSONObject(i)
                    out += DriveFileSummary(
                        id = f.getString("id"),
                        name = f.optString("name", ""),
                        sizeBytes = f.optString("size", "0").toLongOrNull() ?: 0L,
                        modifiedTime = f.optString("modifiedTime").ifBlank { null }
                    )
                }
                out
            }
        }

    /**
     * Uploads an encrypted file using Google Drive's resumable upload session.
     * Supports resuming from an existing `existingSessionUrl` if a previous upload was interrupted.
     * Returns a pair of (confirmedDriveFileId, sessionUrlOrNull).
     * Never reports success unless Drive responds with HTTP 200/201 and a non-empty file `id`.
     */
    suspend fun uploadEncryptedFileResumable(
        accessToken: String,
        file: File,
        remoteName: String,
        sha256AppProperty: String,
        existingFileId: String? = null,
        existingSessionUrl: String? = null,
        onSessionCreated: (String) -> Unit = {},
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): String = withContext(Dispatchers.IO) {
        val totalSize = file.length()
        val sessionUrl = existingSessionUrl?.takeIf { it.isNotBlank() }
            ?: startResumableSession(accessToken, remoteName, sha256AppProperty, totalSize, existingFileId)
                .also(onSessionCreated)

        var startByte = if (!existingSessionUrl.isNullOrBlank()) {
            queryUploadedOffset(accessToken, sessionUrl, totalSize)
        } else {
            0L
        }

        val chunkSize = 512 * 1024L // 512 KiB (multiple of 256 KiB required by Drive resumable API)
        RandomAccessFile(file, "r").use { raf ->
            while (startByte < totalSize) {
                val endByteExclusive = minOf(startByte + chunkSize, totalSize)
                val length = (endByteExclusive - startByte).toInt()
                val chunk = ByteArray(length)
                raf.seek(startByte)
                raf.readFully(chunk)

                val body = chunk.toRequestBody(octetMediaType)
                val rangeHeader = "bytes $startByte-${endByteExclusive - 1}/$totalSize"
                val putRequest = Request.Builder()
                    .url(sessionUrl)
                    .header("Content-Range", rangeHeader)
                    .put(body)
                    .build()

                client.newCall(putRequest).execute().use { response ->
                    when (response.code) {
                        200, 201 -> {
                            val responseText = response.body?.string().orEmpty()
                            val fileId = JSONObject(responseText).optString("id")
                            if (fileId.isBlank()) {
                                throw IOException("Google Drive did not confirm an uploaded file ID.")
                            }
                            onProgress(totalSize, totalSize)
                            return@withContext fileId
                        }
                        308 -> {
                            val committed = parseRangeUpperBound(response.header("Range"))
                            startByte = committed?.plus(1) ?: endByteExclusive
                            onProgress(startByte, totalSize)
                        }
                        else -> {
                            val err = response.body?.string().orEmpty()
                            throw IOException("Drive upload failed (${response.code}): ${extractError(err)}")
                        }
                    }
                }
            }
        }
        throw IOException("Upload ended before Google Drive confirmed completion.")
    }

    suspend fun downloadFile(
        accessToken: String,
        fileId: String,
        destination: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val url = "https://www.googleapis.com/drive/v3/files/$fileId?alt=media"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val err = response.body?.string().orEmpty()
                throw IOException("Drive download failed (${response.code}): ${extractError(err)}")
            }
            val body = response.body ?: throw IOException("Empty response from Google Drive.")
            val total = body.contentLength()
            body.byteStream().use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var copied = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        onProgress(copied, total)
                    }
                    output.flush()
                }
            }
        }
    }

    suspend fun deleteFile(accessToken: String, fileId: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId")
            .header("Authorization", "Bearer $accessToken")
            .delete()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 404) {
                val err = response.body?.string().orEmpty()
                throw IOException("Drive delete failed (${response.code}): ${extractError(err)}")
            }
        }
    }

    private fun startResumableSession(
        accessToken: String,
        remoteName: String,
        sha256Property: String,
        totalSize: Long,
        existingFileId: String?
    ): String {
        val metadata = JSONObject().apply {
            put("name", remoteName)
            if (existingFileId == null) {
                put("parents", JSONArray().put("appDataFolder"))
            }
            put("appProperties", JSONObject().put("sha256", sha256Property))
        }
        val url = if (existingFileId == null) {
            "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id"
        } else {
            "https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=resumable&fields=id"
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .header("X-Upload-Content-Type", "application/octet-stream")
            .header("X-Upload-Content-Length", totalSize.toString())

        val body = metadata.toString().toRequestBody(jsonMediaType)
        val request = if (existingFileId == null) reqBuilder.post(body).build() else reqBuilder.patch(body).build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val err = response.body?.string().orEmpty()
                throw IOException("Could not initialize Drive upload (${response.code}): ${extractError(err)}")
            }
            return response.header("Location")
                ?: throw IOException("Google Drive did not provide a resumable upload URL.")
        }
    }

    private fun queryUploadedOffset(accessToken: String, sessionUrl: String, totalSize: Long): Long {
        val emptyBody = object : RequestBody() {
            override fun contentType() = octetMediaType
            override fun contentLength() = 0L
            override fun writeTo(sink: BufferedSink) = Unit
        }
        val request = Request.Builder()
            .url(sessionUrl)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Range", "bytes */$totalSize")
            .put(emptyBody)
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (response.code == 308) {
                    (parseRangeUpperBound(response.header("Range")) ?: -1L) + 1L
                } else {
                    0L
                }
            }
        }.getOrDefault(0L)
    }

    private fun parseRangeUpperBound(rangeHeader: String?): Long? {
        if (rangeHeader.isNullOrBlank()) return null
        val dashIdx = rangeHeader.indexOf('-')
        if (dashIdx < 0) return null
        return rangeHeader.substring(dashIdx + 1).trim().toLongOrNull()
    }

    private fun extractError(body: String): String = runCatching {
        JSONObject(body).optJSONObject("error")?.optString("message").orEmpty().ifBlank { body.take(180) }
    }.getOrDefault(body.take(180))
}
