package org.example.project.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/**
 * Holds the application [Context] the Android clipboard actual needs.
 * Initialised once from `MainActivity` via [init].
 */
object AndroidClipboard {
    @Volatile
    var appContext: Context? = null
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}

actual fun copyToClipboard(text: String): Boolean {
    val context = AndroidClipboard.appContext ?: return false
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return false
    manager.setPrimaryClip(ClipData.newPlainText("StellarSynth composition", text))
    return true
}
