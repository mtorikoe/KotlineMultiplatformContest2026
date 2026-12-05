package org.example.project.platform

/**
 * Copy [text] to the system clipboard.
 *
 * A tiny platform abstraction: the shared code calls this, and each target
 * supplies the actual implementation (Android [android.content.ClipboardManager],
 * web `navigator.clipboard`). Returns `true` if the copy was issued.
 */
expect fun copyToClipboard(text: String): Boolean
