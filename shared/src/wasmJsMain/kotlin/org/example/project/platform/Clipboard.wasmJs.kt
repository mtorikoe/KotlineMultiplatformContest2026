@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.example.project.platform

/**
 * Kotlin/Wasm: write to the browser clipboard. The web app is served from the
 * JS target, so this mainly keeps the wasmJs compilation satisfied, but it is a
 * best-effort real implementation too.
 */
private fun writeToClipboard(text: String): Boolean =
    js("(typeof navigator !== 'undefined' && navigator.clipboard) ? (navigator.clipboard.writeText(text), true) : false")

actual fun copyToClipboard(text: String): Boolean =
    try {
        writeToClipboard(text)
    } catch (e: Throwable) {
        false
    }
