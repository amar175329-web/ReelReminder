package com.reelreminder.app.cloud

import com.reelreminder.app.util.BackupCodec
import com.reelreminder.app.util.BackupPayload
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class UnpackedCloudBackup(
    val json: String,
    val payload: BackupPayload,
    val covers: Map<String, ByteArray>
)

/**
 * Bounded ZIP archive packer/unpacker for Google Drive appDataFolder backups.
 * Contains `backup.json` plus optional cover images under `covers/<entryName>`.
 * Defends against zip-slip paths and oversized/zip-bomb payloads.
 */
object CloudBackupArchive {
    const val BACKUP_JSON_ENTRY = "backup.json"
    const val COVERS_DIR_PREFIX = "covers/"
    const val MAX_SINGLE_COVER_BYTES = 15 * 1024 * 1024 // 15 MB
    const val MAX_JSON_BYTES = 10 * 1024 * 1024 // 10 MB
    const val MAX_TOTAL_UNCOMPRESSED_BYTES = 80 * 1024 * 1024 // 80 MB
    const val MAX_COVER_COUNT = 200

    fun isSafeCoverEntryName(name: String): Boolean {
        if (name.isBlank() || name.length > 120) return false
        if (name.contains("..") || name.contains('/') || name.contains('\\')) return false
        return name.matches(Regex("^[A-Za-z0-9._-]+$"))
    }

    fun pack(payloadJson: String, coverFiles: Map<String, File>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            val jsonBytes = payloadJson.toByteArray(Charsets.UTF_8)
            require(jsonBytes.size <= MAX_JSON_BYTES) { "Backup JSON exceeds maximum allowed size" }
            zos.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
            zos.write(jsonBytes)
            zos.closeEntry()

            var writtenCovers = 0
            var totalBytes = jsonBytes.size.toLong()
            coverFiles.entries
                .take(MAX_COVER_COUNT)
                .forEach { (entryName, file) ->
                    if (!isSafeCoverEntryName(entryName)) return@forEach
                    if (!file.isFile) return@forEach
                    val size = file.length()
                    if (size <= 0L || size > MAX_SINGLE_COVER_BYTES) return@forEach
                    if (totalBytes + size > MAX_TOTAL_UNCOMPRESSED_BYTES) return@forEach
                    // Buffer with strict upper bound so a file growing mid-read never writes a truncated ZIP entry.
                    val coverBytes = file.inputStream().use { readBoundedStream(it, MAX_SINGLE_COVER_BYTES) }
                        ?: return@forEach
                    if (coverBytes.isEmpty() || totalBytes + coverBytes.size > MAX_TOTAL_UNCOMPRESSED_BYTES) {
                        return@forEach
                    }
                    zos.putNextEntry(ZipEntry(COVERS_DIR_PREFIX + entryName))
                    zos.write(coverBytes)
                    zos.closeEntry()
                    totalBytes += coverBytes.size
                    writtenCovers++
                }
        }
        return out.toByteArray()
    }

    fun unpack(zipBytes: ByteArray): UnpackedCloudBackup? {
        if (zipBytes.isEmpty()) return null
        return runCatching {
            var jsonBytes: ByteArray? = null
            val covers = LinkedHashMap<String, ByteArray>()
            var totalBytes = 0L

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val entryName = entry.name
                    if (entry.isDirectory || entryName.contains("..") || entryName.startsWith("/") || entryName.contains("\\")) {
                        zis.closeEntry()
                        continue
                    }

                    when {
                        entryName == BACKUP_JSON_ENTRY -> {
                            val data = readBounded(zis, MAX_JSON_BYTES) ?: return@runCatching null
                            totalBytes += data.size
                            if (totalBytes > MAX_TOTAL_UNCOMPRESSED_BYTES) return@runCatching null
                            jsonBytes = data
                        }
                        entryName.startsWith(COVERS_DIR_PREFIX) && covers.size < MAX_COVER_COUNT -> {
                            val coverName = entryName.removePrefix(COVERS_DIR_PREFIX)
                            if (isSafeCoverEntryName(coverName)) {
                                val data = readBounded(zis, MAX_SINGLE_COVER_BYTES) ?: return@runCatching null
                                totalBytes += data.size
                                if (totalBytes > MAX_TOTAL_UNCOMPRESSED_BYTES) return@runCatching null
                                if (data.isNotEmpty()) {
                                    covers[coverName] = data
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }

            val rawJson = jsonBytes?.toString(Charsets.UTF_8) ?: return@runCatching null
            val payload = BackupCodec.decode(rawJson) ?: return@runCatching null
            UnpackedCloudBackup(json = rawJson, payload = payload, covers = covers)
        }.getOrNull()
    }

    private fun readBoundedStream(input: java.io.InputStream, maxBytes: Int): ByteArray? {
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

    private fun readBounded(zis: ZipInputStream, maxBytes: Int): ByteArray? =
        readBoundedStream(zis, maxBytes)
}
