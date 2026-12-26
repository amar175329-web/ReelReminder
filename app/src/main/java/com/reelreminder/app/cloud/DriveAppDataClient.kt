package com.reelreminder.app.cloud

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DriveBackupFile(
    val id: String,
    val name: String,
    val createdTimeMillis: Long,
    val sizeBytes: Long
)

class DriveUnauthorizedException(message: String = "Google Drive authorization expired or revoked") :
    IOException(message)

class DriveApiException(
    val statusCode: Int,
    message: String,
    val transient: Boolean = statusCode == 429 || statusCode >= 500
) : IOException(message)

/**
 * Abstraction over Google Drive appDataFolder REST API v3 so all backup/restore
 * logic is unit-testable with a fake client without network or Play Services.
 */
interface DriveAppDataClient {
    /** Lists backup archives inside appDataFolder, newest first. */
    suspend fun listBackups(): List<DriveBackupFile>

    /** Uploads a ZIP archive into appDataFolder. */
    suspend fun uploadBackup(fileName: String, zipBytes: ByteArray): DriveBackupFile

    /** Downloads a backup archive by Drive file ID. */
    suspend fun downloadBackup(fileId: String): ByteArray

    /** Permanently deletes a file from appDataFolder. */
    suspend fun deleteFile(fileId: String)
}

/**
 * Minimal HTTPS REST v3 client targeting ONLY the hidden `appDataFolder` space.
 * No third-party Google API client bloat, no public sharing endpoints, no redirects.
 *
 * Per Google Drive API v3 docs:
 * - Uses `uploadType=multipart` for archives <= 5 MB and `uploadType=resumable` for > 5 MB.
 * - Distinguishes auth `401`/`403 insufficientPermissions` from quota/rate-limit/disabled-API `403`s.
 * - Supports a single silent token refresh retry on HTTP `401`.
 */
class RestDriveAppDataClient(
    private val accessTokenProvider: suspend () -> String?,
    private val onUnauthorized: (suspend (staleToken: String) -> String?)? = null
) : DriveAppDataClient {

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val BACKUP_PREFIX = "reelreminder-backup-"
        const val MULTIPART_MAX_BYTES = 5 * 1024 * 1024 // 5 MB per Drive v3 docs
        private const val FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD_ENDPOINT =
            "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,createdTime,size"
        private const val RESUMABLE_UPLOAD_ENDPOINT =
            "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id,name,createdTime,size"
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MAX_DOWNLOAD_BYTES = 90 * 1024 * 1024
        private const val MAX_ERROR_BYTES = 4_096
        private const val MAX_LIST_JSON_BYTES = 1024 * 1024

        private val AUTH_ERROR_REASONS = setOf(
            "authError",
            "invalidCredentials",
            "insufficientPermissions",
            "insufficientFilePermissions",
            "dailyLimitExceededUnreg"
        )
        private val TRANSIENT_ERROR_REASONS = setOf(
            "rateLimitExceeded",
            "userRateLimitExceeded",
            "backendError",
            "internalError"
        )

        internal fun parseErrorReason(errorJson: String?): String? {
            if (errorJson.isNullOrBlank()) return null
            return runCatching {
                val errObj = JSONObject(errorJson).optJSONObject("error") ?: return@runCatching null
                val errorsArr = errObj.optJSONArray("errors")
                val firstReason = errorsArr?.optJSONObject(0)?.optString("reason")?.ifBlank { null }
                firstReason ?: errObj.optString("status").ifBlank { null }
            }.getOrNull()
        }

        internal fun parseErrorMessage(errorJson: String?): String? {
            if (errorJson.isNullOrBlank()) return null
            return runCatching {
                JSONObject(errorJson).optJSONObject("error")?.optString("message")?.take(120)?.ifBlank { null }
            }.getOrNull()
        }

        internal fun isAuthExpiredResponse(statusCode: Int, errorReason: String?): Boolean {
            if (statusCode == 401) return true
            if (statusCode == 403) {
                return errorReason in AUTH_ERROR_REASONS
            }
            return false
        }

        internal fun isTransientDriveError(statusCode: Int, errorReason: String?): Boolean {
            return statusCode == 429 || statusCode >= 500 || errorReason in TRANSIENT_ERROR_REASONS
        }

        internal fun isSafeResumableUploadUrl(rawUrl: String?): Boolean {
            if (rawUrl.isNullOrBlank()) return false
            return runCatching {
                val uri = URI(rawUrl.trim())
                uri.scheme?.lowercase() == "https" &&
                    uri.rawUserInfo.isNullOrEmpty() &&
                    uri.host?.lowercase() == "www.googleapis.com" &&
                    (uri.rawPath ?: "").startsWith("/upload/drive/v3/files")
            }.getOrDefault(false)
        }
    }

    private suspend fun requireToken(): String =
        accessTokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw DriveUnauthorizedException("Please connect your Google Drive account first.")

    private suspend fun <T> withTokenRefresh(block: suspend (token: String) -> T): T {
        val token = requireToken()
        return try {
            block(token)
        } catch (e: DriveUnauthorizedException) {
            val refreshed = onUnauthorized?.invoke(token)?.takeIf { it.isNotBlank() && it != token }
                ?: throw e
            block(refreshed)
        }
    }

    override suspend fun listBackups(): List<DriveBackupFile> = withContext(Dispatchers.IO) {
        withTokenRefresh { token ->
            val query = URLEncoder.encode("name contains '$BACKUP_PREFIX' and trashed = false", "UTF-8")
            val fields = URLEncoder.encode("files(id,name,createdTime,size)", "UTF-8")
            val url = "$FILES_ENDPOINT?spaces=appDataFolder&pageSize=100&orderBy=createdTime%20desc&q=$query&fields=$fields"
            val conn = openConnection(url, "GET", token)
            try {
                val code = conn.responseCode
                if (code !in 200..299) throw buildHttpException(conn, code)
                val body = conn.inputStream.use { readBounded(it, MAX_LIST_JSON_BYTES) }
                    ?: throw IOException("Drive file list too large")
                parseFileList(body.toString(Charsets.UTF_8))
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun uploadBackup(fileName: String, zipBytes: ByteArray): DriveBackupFile =
        withContext(Dispatchers.IO) {
            withTokenRefresh { token ->
                if (zipBytes.size <= MULTIPART_MAX_BYTES) {
                    uploadMultipart(token, fileName, zipBytes)
                } else {
                    uploadResumable(token, fileName, zipBytes)
                }
            }
        }

    private fun uploadMultipart(token: String, fileName: String, zipBytes: ByteArray): DriveBackupFile {
        val boundary = "rr_boundary_${System.nanoTime()}"
        val metadataJson = JSONObject().apply {
            put("name", fileName)
            put("parents", JSONArray().put("appDataFolder"))
            put("mimeType", "application/zip")
        }.toString()

        val header = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/zip\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        val footer = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)

        val conn = openConnection(UPLOAD_ENDPOINT, "POST", token).apply {
            doOutput = true
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            setFixedLengthStreamingMode(header.size.toLong() + zipBytes.size.toLong() + footer.size.toLong())
        }
        return try {
            conn.outputStream.use { out ->
                out.write(header)
                out.write(zipBytes)
                out.write(footer)
            }
            val code = conn.responseCode
            if (code !in 200..299) throw buildHttpException(conn, code)
            val body = conn.inputStream.use { readBounded(it, MAX_LIST_JSON_BYTES) }
                ?: throw IOException("Unexpected upload response size")
            parseSingleFile(JSONObject(body.toString(Charsets.UTF_8)))
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadResumable(token: String, fileName: String, zipBytes: ByteArray): DriveBackupFile {
        val metadataBytes = JSONObject().apply {
            put("name", fileName)
            put("parents", JSONArray().put("appDataFolder"))
            put("mimeType", "application/zip")
        }.toString().toByteArray(Charsets.UTF_8)

        val initConn = openConnection(RESUMABLE_UPLOAD_ENDPOINT, "POST", token).apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Upload-Content-Type", "application/zip")
            setRequestProperty("X-Upload-Content-Length", zipBytes.size.toString())
            setFixedLengthStreamingMode(metadataBytes.size)
        }
        val sessionUrl = try {
            initConn.outputStream.use { it.write(metadataBytes) }
            val initCode = initConn.responseCode
            if (initCode !in 200..299) throw buildHttpException(initConn, initCode)
            val loc = initConn.getHeaderField("Location")
            if (!isSafeResumableUploadUrl(loc)) {
                throw IOException("Google Drive returned an invalid upload session URL.")
            }
            loc
        } finally {
            initConn.disconnect()
        }

        val putConn = openConnection(sessionUrl, "PUT", token).apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/zip")
            setFixedLengthStreamingMode(zipBytes.size)
        }
        return try {
            putConn.outputStream.use { it.write(zipBytes) }
            val putCode = putConn.responseCode
            if (putCode !in 200..299) throw buildHttpException(putConn, putCode)
            val body = putConn.inputStream.use { readBounded(it, MAX_LIST_JSON_BYTES) }
                ?: throw IOException("Unexpected upload response size")
            parseSingleFile(JSONObject(body.toString(Charsets.UTF_8)))
        } finally {
            putConn.disconnect()
        }
    }

    override suspend fun downloadBackup(fileId: String): ByteArray = withContext(Dispatchers.IO) {
        require(fileId.matches(Regex("^[A-Za-z0-9_-]{4,128}$"))) { "Invalid Drive file ID" }
        withTokenRefresh { token ->
            val url = "$FILES_ENDPOINT/$fileId?alt=media"
            val conn = openConnection(url, "GET", token)
            try {
                val code = conn.responseCode
                if (code !in 200..299) throw buildHttpException(conn, code)
                conn.inputStream.use { readBounded(it, MAX_DOWNLOAD_BYTES) }
                    ?: throw IOException("Backup archive exceeds safety limit")
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun deleteFile(fileId: String): Unit = withContext(Dispatchers.IO) {
        require(fileId.matches(Regex("^[A-Za-z0-9_-]{4,128}$"))) { "Invalid Drive file ID" }
        withTokenRefresh { token ->
            val conn = openConnection("$FILES_ENDPOINT/$fileId", "DELETE", token)
            try {
                val code = conn.responseCode
                if (code == 404) return@withTokenRefresh
                if (code !in 200..299) throw buildHttpException(conn, code)
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openConnection(url: String, method: String, token: String): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("Authorization", "Bearer $token")
        }
    }

    private fun parseFileList(raw: String): List<DriveBackupFile> {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("files") ?: return emptyList()
        val result = mutableListOf<DriveBackupFile>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val parsed = runCatching { parseSingleFile(obj) }.getOrNull() ?: continue
            if (parsed.name.startsWith(BACKUP_PREFIX)) {
                result.add(parsed)
            }
        }
        return result.sortedByDescending { it.createdTimeMillis }
    }

    internal fun parseSingleFile(obj: JSONObject): DriveBackupFile {
        val id = obj.optString("id", "").ifBlank {
            throw IOException("Google Drive response missing file ID")
        }
        val name = obj.optString("name", "")
        val createdRaw = obj.optString("createdTime", "")
        val parsedCreated = runCatching { Instant.parse(createdRaw).toEpochMilli() }.getOrDefault(0L)
        val fallbackFromName = if (parsedCreated <= 0L && name.startsWith(BACKUP_PREFIX)) {
            name.removePrefix(BACKUP_PREFIX).removeSuffix(".zip").toLongOrNull() ?: 0L
        } else {
            0L
        }
        return DriveBackupFile(
            id = id,
            name = name,
            createdTimeMillis = if (parsedCreated > 0L) parsedCreated else fallbackFromName,
            sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L
        )
    }

    private fun buildHttpException(conn: HttpURLConnection, code: Int): IOException {
        val errBody = runCatching {
            conn.errorStream?.use { readBounded(it, MAX_ERROR_BYTES)?.toString(Charsets.UTF_8) }
        }.getOrNull()
        val reason = parseErrorReason(errBody)
        val apiMsg = parseErrorMessage(errBody)
        val summary = if (apiMsg != null) "Google Drive error ($code): $apiMsg" else "Google Drive error ($code)"
        return if (isAuthExpiredResponse(code, reason)) {
            DriveUnauthorizedException(summary)
        } else {
            DriveApiException(
                statusCode = code,
                message = summary,
                transient = isTransientDriveError(code, reason)
            )
        }
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}
