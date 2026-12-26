package com.reelreminder.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import com.reelreminder.app.data.Reel
import com.reelreminder.app.ui.theme.ThemeMode

enum class TapAction(val label: String) {
    INSTAGRAM("Original app / browser (default)"),
    IN_APP_PREVIEW("In-app preview (Instagram)")
}

enum class OpenMethod(val label: String, val description: String) {
    M1_DEEP_LINK(
        label = "M1: Instagram deep link",
        description = "instagram://media?id=<mediaId> (undocumented, test on device)"
    ),
    M2_INSTAGRAM_HTTPS(
        label = "M2: Instagram app (HTTPS)",
        description = "ACTION_VIEW canonical HTTPS URL in com.instagram.android"
    ),
    M3_BROWSER(
        label = "M3: Browser (HTTPS)",
        description = "ACTION_VIEW canonical HTTPS URL in browser"
    ),
    IN_APP_PLAYER(
        label = "In-app Player",
        description = "Safe WebView embed + Reel ID + Open in Instagram button"
    )
}

sealed class OpenResult {
    data class Opened(
        val reelId: Long,
        val shortcode: String,
        val uri: String,
        val method: OpenMethod
    ) : OpenResult()

    data class MissingLink(val reelId: Long) : OpenResult()
    data class NotFound(val reelId: Long) : OpenResult()
    data class LaunchFailed(val reelId: Long, val shortcode: String, val uri: String) : OpenResult()
}

interface ReelLaunchDelegate {
    fun launch(method: OpenMethod, reelId: Long, shortcode: String, uri: String): Boolean
}

/**
 * Single entry point for opening any saved reel from Today, Vault, Collections, or Notifications.
 * Always loads the reel from Room BY ID at tap time and logs only id, shortcode, method, and uri.
 */
class ReelOpener(
    private val loadReelById: suspend (Long) -> Reel?,
    private val getOpenMethod: () -> OpenMethod,
    private val launcher: ReelLaunchDelegate,
    private val logger: (String) -> Unit = { msg -> Log.i(TAG, msg) }
) {
    suspend fun open(reelId: Long, overrideMethod: OpenMethod? = null): OpenResult {
        val reel = loadReelById(reelId) ?: return OpenResult.NotFound(reelId)
        val parsedLink = LinkParser.parse(reel.url)
        if (parsedLink == null) {
            logger("ReelOpener: id=$reelId shortcode=NONE uri=NONE (missing link)")
            return OpenResult.MissingLink(reelId)
        }

        // Issue 38: Non-Instagram HTTPS links always open via system/browser, never forcing Instagram package.
        if (parsedLink.platform != LinkPlatform.INSTAGRAM) {
            val itemKey = parsedLink.itemId ?: parsedLink.host
            logger("ReelOpener: id=$reelId platform=${parsedLink.platform.name} uri=${parsedLink.canonicalUrl}")
            val launched = launcher.launch(
                method = OpenMethod.M3_BROWSER,
                reelId = reelId,
                shortcode = itemKey,
                uri = parsedLink.canonicalUrl
            )
            return if (launched) {
                OpenResult.Opened(reelId, itemKey, parsedLink.canonicalUrl, OpenMethod.M3_BROWSER)
            } else {
                OpenResult.LaunchFailed(reelId, itemKey, parsedLink.canonicalUrl)
            }
        }

        val parsed = ShortcodeParser.parse(parsedLink.canonicalUrl)
            ?: return OpenResult.MissingLink(reelId)

        val method = overrideMethod ?: getOpenMethod()
        val targetUri = buildUri(method, parsed)
        logger("ReelOpener: id=$reelId shortcode=${parsed.shortcode} method=${method.name} uri=$targetUri")

        val launched = launcher.launch(
            method = method,
            reelId = reelId,
            shortcode = parsed.shortcode,
            uri = targetUri
        )
        return if (launched) {
            OpenResult.Opened(
                reelId = reelId,
                shortcode = parsed.shortcode,
                uri = targetUri,
                method = method
            )
        } else {
            OpenResult.LaunchFailed(reelId, parsed.shortcode, targetUri)
        }
    }

    /**
     * Issue 25: Notification tap always opens Instagram directly (never in-app screen first),
     * honoring M1/M2/M3 Debug open method and falling back to M2_INSTAGRAM_HTTPS if set to IN_APP_PLAYER.
     */
    suspend fun openDirectExternal(reelId: Long): OpenResult {
        val selected = getOpenMethod()
        val externalMethod = if (selected == OpenMethod.IN_APP_PLAYER) {
            OpenMethod.M2_INSTAGRAM_HTTPS
        } else {
            selected
        }
        return open(reelId, overrideMethod = externalMethod)
    }

    /**
     * Issue 26: Play buttons follow TapAction (default = Instagram direct).
     */
    suspend fun openForPlay(reelId: Long, tapAction: TapAction): OpenResult {
        return when (tapAction) {
            TapAction.INSTAGRAM -> openDirectExternal(reelId)
            TapAction.IN_APP_PREVIEW -> open(reelId, overrideMethod = OpenMethod.IN_APP_PLAYER)
        }
    }

    private fun buildUri(method: OpenMethod, parsed: ParsedInstagramReel): String {
        return when (method) {
            OpenMethod.M1_DEEP_LINK -> {
                val mediaId = MediaIdCodec.shortcodeToMediaId(parsed.shortcode)
                if (mediaId != null) {
                    "instagram://media?id=$mediaId"
                } else {
                    parsed.canonicalUrl
                }
            }
            OpenMethod.M2_INSTAGRAM_HTTPS -> parsed.canonicalUrl
            OpenMethod.M3_BROWSER -> parsed.canonicalUrl
            OpenMethod.IN_APP_PLAYER -> "https://www.instagram.com/reel/${parsed.shortcode}/embed/"
        }
    }

    companion object {
        private const val TAG = "ReelOpener"
    }
}

object DebugPrefs {
    private const val PREFS_NAME = "reelreminder_debug"
    private const val KEY_OPEN_METHOD = "open_method"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_TAP_ACTION = "tap_action"
    private const val KEY_DEBUG_UNLOCKED = "debug_unlocked"

    fun isDebugUnlocked(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_DEBUG_UNLOCKED, false)
    }

    fun setDebugUnlocked(context: Context, unlocked: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DEBUG_UNLOCKED, unlocked)
            .apply()
    }

    fun getTapAction(context: Context): TapAction {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_TAP_ACTION, TapAction.INSTAGRAM.name)
        return TapAction.entries.firstOrNull { it.name == saved } ?: TapAction.INSTAGRAM
    }

    fun setTapAction(context: Context, action: TapAction) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TAP_ACTION, action.name)
            .apply()
    }

    fun getOpenMethod(context: Context): OpenMethod {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_OPEN_METHOD, OpenMethod.M2_INSTAGRAM_HTTPS.name)
        return OpenMethod.entries.firstOrNull { it.name == saved } ?: OpenMethod.M2_INSTAGRAM_HTTPS
    }

    fun setOpenMethod(context: Context, method: OpenMethod) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OPEN_METHOD, method.name)
            .apply()
    }

    fun getThemeMode(context: Context): ThemeMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.name)
        return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.LIGHT
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.name)
            .apply()
    }
}

class AndroidReelLaunchDelegate(
    private val context: Context,
    private val onOpenInAppPlayer: (Long) -> Unit
) : ReelLaunchDelegate {

    override fun launch(method: OpenMethod, reelId: Long, shortcode: String, uri: String): Boolean {
        return when (method) {
            OpenMethod.IN_APP_PLAYER -> {
                onOpenInAppPlayer(reelId)
                true
            }
            OpenMethod.M1_DEEP_LINK -> launchM1(uri, shortcode)
            OpenMethod.M2_INSTAGRAM_HTTPS -> launchInstagramHttps(uri)
            OpenMethod.M3_BROWSER -> launchBrowser(uri)
        }
    }

    private fun launchM1(uri: String, shortcode: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
            setPackage(INSTAGRAM_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            launchInstagramHttps("https://www.instagram.com/reel/$shortcode/")
        }
    }

    private fun launchInstagramHttps(uri: String): Boolean {
        val parsedUri = Uri.parse(uri)
        if (isInstagramInstalled()) {
            val igIntent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                setPackage(INSTAGRAM_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(igIntent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Fall back to browser below
            }
        }
        return launchBrowser(uri)
    }

    private fun launchBrowser(uri: String): Boolean {
        val parsedUri = Uri.parse(uri)
        // Issue 38: Allow system app links (YouTube/X/Pinterest) or browser when opening non-Instagram HTTPS links.
        val isInstagramUrl = parsedUri.host?.lowercase()?.let {
            it == "instagram.com" || it == "www.instagram.com"
        } ?: false
        if (!isInstagramUrl) {
            val direct = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(direct); true }.getOrDefault(false)) {
                return true
            }
        }
        val browserProbe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val browserPackage = resolveBrowserPackage(browserProbe)
        val intent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (browserPackage != null) {
                setPackage(browserPackage)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    private fun resolveBrowserPackage(probe: Intent): String? {
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                probe,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return activities
            .mapNotNull { it.activityInfo?.packageName }
            .firstOrNull { it != INSTAGRAM_PACKAGE && it != context.packageName }
    }

    private fun isInstagramInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    INSTAGRAM_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(INSTAGRAM_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
    }
}
