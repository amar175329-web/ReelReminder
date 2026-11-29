package com.reelreminder.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.reelreminder.app.util.AndroidReelLaunchDelegate
import com.reelreminder.app.util.DebugPrefs
import com.reelreminder.app.util.OpenResult
import com.reelreminder.app.util.ReelOpener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * Issue 25: Transparent NoDisplay trampoline activity launched by notification taps.
 * Loads the reel fresh from Room BY ID, opens Instagram directly (with browser fallback),
 * shows "Not saved" if the reel has no link, and calls finish() strictly inside onCreate().
 */
class OpenReelTrampolineActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reelId = extractReelId(intent)
        if (reelId > 0L) {
            val app = application as ReelReminderApplication
            val opener = ReelOpener(
                loadReelById = { id -> app.repository.get(id) },
                getOpenMethod = { DebugPrefs.getOpenMethod(this@OpenReelTrampolineActivity) },
                launcher = AndroidReelLaunchDelegate(
                    context = this@OpenReelTrampolineActivity,
                    onOpenInAppPlayer = { /* notification tap always opens external directly */ }
                )
            )
            val result = runBlocking(Dispatchers.IO) {
                opener.openDirectExternal(reelId)
            }
            if (result is OpenResult.MissingLink || result is OpenResult.NotFound) {
                Toast.makeText(this, "Not saved: this reel has no link", Toast.LENGTH_LONG).show()
            } else if (result is OpenResult.LaunchFailed) {
                Toast.makeText(this, "Could not open reel", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Not saved: this reel has no link", Toast.LENGTH_LONG).show()
        }

        finish()
    }

    private fun extractReelId(intent: Intent?): Long {
        if (intent == null) return -1L
        val fromExtra = intent.getLongExtra(EXTRA_REEL_ID, -1L)
        if (fromExtra > 0L) return fromExtra
        return intent.data?.lastPathSegment?.toLongOrNull() ?: -1L
    }

    companion object {
        const val EXTRA_REEL_ID = "extra_reel_id"

        fun createIntent(context: Context, reelId: Long): Intent {
            return Intent(context, OpenReelTrampolineActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("reelreminder://open/$reelId")
                putExtra(EXTRA_REEL_ID, reelId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
        }
    }
}
