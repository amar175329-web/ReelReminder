package com.reelreminder.app.cloud

import android.content.Context

/**
 * Persists only non-secret cloud backup status metadata (never stores OAuth tokens).
 */
class CloudBackupPrefs(context: Context) : CloudBackupStateStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): CloudBackupStatus {
        return CloudBackupStatus(
            connected = prefs.getBoolean(KEY_CONNECTED, false),
            autoBackupEnabled = prefs.getBoolean(KEY_AUTO_BACKUP, true),
            lastBackupAt = prefs.getLong(KEY_LAST_BACKUP_AT, 0L),
            lastError = prefs.getString(KEY_LAST_ERROR, null)?.ifBlank { null },
            versionCount = prefs.getInt(KEY_VERSION_COUNT, 0)
        )
    }

    override fun save(status: CloudBackupStatus) {
        prefs.edit()
            .putBoolean(KEY_CONNECTED, status.connected)
            .putBoolean(KEY_AUTO_BACKUP, status.autoBackupEnabled)
            .putLong(KEY_LAST_BACKUP_AT, status.lastBackupAt)
            .putString(KEY_LAST_ERROR, status.lastError)
            .putInt(KEY_VERSION_COUNT, status.versionCount)
            .apply()
    }

    fun setConnected(connected: Boolean) {
        val cur = load()
        save(cur.copy(connected = connected, lastError = if (connected) null else cur.lastError))
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        save(load().copy(autoBackupEnabled = enabled))
    }

    companion object {
        private const val PREFS_NAME = "cloud_backup_prefs"
        private const val KEY_CONNECTED = "connected"
        private const val KEY_AUTO_BACKUP = "auto_backup_enabled"
        private const val KEY_LAST_BACKUP_AT = "last_backup_at"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_VERSION_COUNT = "version_count"

        fun isConnected(context: Context): Boolean = CloudBackupPrefs(context).load().connected
    }
}
