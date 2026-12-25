package com.reelreminder.app.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Copies user-picked Photo Picker images into app-internal storage (no storage permission needed).
 */
object CoverStorage {
    private const val DIR_NAME = "covers"
    const val MAX_COVER_BYTES = 15 * 1024 * 1024 // 15 MB safety cap

    fun copyFromUri(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val dest = File(dir, "cover_${UUID.randomUUID()}.jpg")
            val copied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                copyBounded(input, dest, MAX_COVER_BYTES)
            } ?: false
            if (!copied) {
                dest.delete()
                return null
            }
            dest.absolutePath
        }.getOrNull()
    }

    internal fun copyBounded(input: InputStream, dest: File, maxBytes: Int): Boolean {
        var total = 0L
        var exceeded = false
        val buffer = ByteArray(8192)
        return try {
            dest.outputStream().use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        exceeded = true
                        break
                    }
                    output.write(buffer, 0, read)
                }
            }
            if (exceeded || total <= 0L) {
                dest.delete()
                false
            } else {
                true
            }
        } catch (_: Throwable) {
            dest.delete()
            false
        }
    }

    fun deleteFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    fun deleteAll(context: Context) {
        runCatching {
            File(context.filesDir, DIR_NAME).deleteRecursively()
        }
    }
}
