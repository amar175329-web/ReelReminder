package com.reelreminder.app.cloud

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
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

class DriveApiException(val statusCode: Int, message: String) : IOException(message)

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
 */
class RestDriveAppDataClient(
    private val accessTokenProvider: suspend () -> String?
) : DriveAppDataClient {

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val BACKUP_PREFIX = "reelreminder-backup-"
        private const val FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD_ENDPOINT =
            "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,createdTime,size"
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MAX_DOWNLOAD_BYTES = 90 * 1024 * 1024
        private const val MAX_ERROR_BYTES = 4_096
        private const val MAX_LIST_JSON_BYTES = 1024 * 1024
    }

    private suspend fun requireToken(): String =
        accessTokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw DriveUnauthorizedException("Please connect your Google Drive account first.")

    override suspend fun listBackups(): List<DriveBackupFile> = withContext(Dispatchers.IO) {
        val token = requireToken()
        val query = URLEncoder.encode("name contains '$BACKUP_PREFIX' and trashed = false", "UTF-8")
        val fields = URLEncoder.encode("files(id,name,createdTime,size)", "UTF-8")
        val url = "$FILES_ENDPOINT?spaces=appDataFolder&pageSize=100&orderBy=createdTime%20desc&q=$query&fields=$fields"
        val conn = openConnection(url, "GET", token)
        try {
            val code = conn.responseCode
            if (code == 401 || code == 403) throw DriveUnauthorizedException("Drive access denied ($code)")
            if (code !in 200..299) throw DriveApiException(code, readErrorSummary(conn, code))
            val body = conn.inputStream.use { readBounded(it, MAX_LIST_JSON_BYTES) }
                ?: throw IOException("Drive file list too large")
            parseFileList(body.toString(Charsets.UTF_8))
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun uploadBackup(fileName: String, zipBytes: ByteArray): DriveBackupFile =
        withContext(Dispatchers.IO) {
            val token = requireToken()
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
            try {
                conn.outputStream.use { out ->
                    out.write(header)
                    out.write(zipBytes)
                    out.write(footer)
                }
                val code = conn.responseCode
                if (code == 401 || code == 403) throw DriveUnauthorizedException("Drive upload denied ($code)")
                if (code !in 200..299) throw DriveApiException(code, readErrorSummary(conn, code))
                val body = conn.inputStream.use { readBounded(it, MAX_LIST_JSON_BYTES) }
                    ?: throw IOException("Unexpected upload response size")
                parseSingleFile(JSONObject(body.toString(Charsets.UTF_8)))
            } finally {
                conn.disconnect()
            }
        }

    override suspend fun downloadBackup(fileId: String): ByteArray = withContext(Dispatchers.IO) {
        val token = requireToken()
        require(fileId.matches(Regex("^[A-Za-z0-9_-]{4,128}$"))) { "Invalid Drive file ID" }
        val url = "$FILES_ENDPOINT/$fileId?alt=media"
        val conn = openConnection(url, "GET", token)
        try {
            val code = conn.responseCode
            if (code == 401 || code == 403) throw DriveUnauthorizedException("Drive download denied ($code)")
            if (code !in 200..299) throw DriveApiException(code, readErrorSummary(conn, code))
            conn.inputStream.use { readBounded(it, MAX_DOWNLOAD_BYTES) }
                ?: throw IOException("Backup archive exceeds safety limit")
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun deleteFile(fileId: String): Unit = withContext(Dispatchers.IO) {
        val token = requireToken()
        require(fileId.matches(Regex("^[A-Za-z0-9_-]{4,128}$"))) { "Invalid Drive file ID" }
        val conn = openConnection("$FILES_ENDPOINT/$fileId", "DELETE", token)
        try {
            val code = conn.responseCode
            if (code == 404) return@withContext
            if (code == 401 || code == 403) throw DriveUnauthorizedException("Drive delete denied ($code)")
            if (code !in 200..299) throw DriveApiException(code, readErrorSummary(conn, code))
        } finally {
            conn.disconnect()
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
            val parsed = parseSingleFile(obj)
            if (parsed.name.startsWith(BACKUP_PREFIX)) {
                result.add(parsed)
            }
        }
        return result.sortedByDescending { it.createdTimeMillis }
    }

    internal fun parseSingleFile(obj: JSONObject): DriveBackupFile {
        val name = obj.optString("name", "")
        val createdRaw = obj.optString("createdTime", "")
        val parsedCreated = runCatching { Instant.parse(createdRaw).toEpochMilli() }.getOrDefault(0L)
        val fallbackFromName = if (parsedCreated <= 0L && name.startsWith(BACKUP_PREFIX)) {
            name.removePrefix(BACKUP_PREFIX).removeSuffix(".zip").toLongOrNull() ?: 0L
        } else {
            0L
        }
        return DriveBackupFile(
            id = obj.getString("id"),
            name = name,
            createdTimeMillis = if (parsedCreated > 0L) parsedCreated else fallbackFromName,
            sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L
        )
    }

    private fun readErrorSummary(conn: HttpURLConnection, code: Int): String {
        val errBody = runCatching {
            conn.errorStream?.use { readBounded(it, MAX_ERROR_BYTES)?.toString(Charsets.UTF_8) }
        }.getOrNull()
        val apiMsg = errBody?.let {
            runCatching { JSONObject(it).optJSONObject("error")?.optString("message") }.getOrNull()
        }?.take(120)?.ifBlank { null }
        return if (apiMsg != null) "Google Drive error ($code): $apiMsg" else "Google Drive error ($code)"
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
