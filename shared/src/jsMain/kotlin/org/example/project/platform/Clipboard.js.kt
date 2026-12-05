package org.example.project.platform

/** Kotlin/JS: write to the browser clipboard via the async Clipboard API. */
actual fun copyToClipboard(text: String): Boolean {
    return try {
        val clipboard: dynamic =
            js("(typeof navigator !== 'undefined' && navigator.clipboard) ? navigator.clipboard : null")
        if (clipboard != null) {
            clipboard.writeText(text)
            true
        } else {
            false
        }
    } catch (e: Throwable) {
        false
    }
}
