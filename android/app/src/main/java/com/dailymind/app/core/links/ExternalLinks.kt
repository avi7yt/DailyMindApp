package com.dailymind.app.core.links

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.net.toUri

/**
 * Opens Gmail and Notion links in their apps when installed, otherwise in the browser.
 *
 * Order:
 * 1. The link itself, sent only to the app. Notion opens that exact page; Gmail opens the
 *    message when it accepts the link.
 * 2. If the app is installed but won't take the link, the app is opened on its home screen.
 * 3. No app: the browser (or any handler) opens the link.
 */
object ExternalLinks {
    private const val TAG = "ExternalLinks"
    const val GMAIL_PACKAGE = "com.google.android.gm"
    const val NOTION_PACKAGE = "notion.id"

    /** Which app should open this link, if any. */
    fun appFor(url: String): String? {
        val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return null
        return when {
            host == "mail.google.com" -> GMAIL_PACKAGE
            host == "notion.so" || host.endsWith(".notion.so") || host.endsWith(".notion.site") -> NOTION_PACKAGE
            else -> null
        }
    }

    fun open(context: Context, url: String) {
        val uri = url.toUri()
        val newTask = if (context is android.app.Activity) 0 else Intent.FLAG_ACTIVITY_NEW_TASK
        val app = appFor(url)
        if (app != null) {
            if (start(context, Intent(Intent.ACTION_VIEW, uri).setPackage(app).addFlags(newTask))) return
            context.packageManager.getLaunchIntentForPackage(app)?.let { launch ->
                if (start(context, launch.addFlags(newTask))) return
            }
        }
        if (!start(context, Intent(Intent.ACTION_VIEW, uri).addFlags(newTask))) {
            Log.w(TAG, "Nothing can open this link")
        }
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed to open ${intent.`package`}: ${e.message}")
        false
    }
}
