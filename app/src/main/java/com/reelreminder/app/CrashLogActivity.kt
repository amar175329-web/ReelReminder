package com.reelreminder.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.reelreminder.app.util.CrashLogStore

/**
 * Non-composable debug screen showing the sanitized last local crash log with a Copy button (G7).
 * Kept separate from SettingsDialog.kt so the parallel UI branch is untouched.
 */
class CrashLogActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F7FCFC"))
            setPadding(pad, dp(40), pad, dp(24))
        }

        val title = TextView(this).apply {
            text = "Last local crash log"
            setTextColor(Color.parseColor("#082A29"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTypeface(typeface, Typeface.BOLD)
        }
        root.addView(title, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val subtitle = TextView(this).apply {
            text = "Stored only on this device. Links and notes are redacted. No telemetry is sent."
            setTextColor(Color.parseColor("#58787A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(4), 0, dp(12))
        }
        root.addView(subtitle, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val logText = CrashLogStore.load(this)
        val display = logText ?: "No local crash recorded."

        val logView = TextView(this).apply {
            text = display
            setTextColor(Color.parseColor("#082A29"))
            setBackgroundColor(Color.WHITE)
            setTypeface(Typeface.MONOSPACE, Typeface.NORMAL)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setTextIsSelectable(true)
        }

        val scroll = ScrollView(this).apply {
            addView(logView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        val scrollParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply {
            bottomMargin = dp(12)
        }
        root.addView(scroll, scrollParams)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val copyBtn = Button(this).apply {
            text = "Copy"
            isEnabled = logText != null
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("ReelReminder crash log", display))
                Toast.makeText(this@CrashLogActivity, "Crash log copied", Toast.LENGTH_SHORT).show()
            }
        }
        buttons.addView(copyBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

        val clearBtn = Button(this).apply {
            text = "Clear"
            isEnabled = logText != null
            setOnClickListener {
                CrashLogStore.clear(this@CrashLogActivity)
                logView.text = "No local crash recorded."
                isEnabled = false
                copyBtn.isEnabled = false
            }
        }
        buttons.addView(clearBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

        val closeBtn = Button(this).apply {
            text = "Close"
            setOnClickListener { finish() }
        }
        buttons.addView(closeBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

        root.addView(buttons, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        setContentView(root)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
