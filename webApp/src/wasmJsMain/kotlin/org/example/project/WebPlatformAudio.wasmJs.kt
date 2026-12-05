package org.example.project

import org.example.project.platform.NoAudio
import org.example.project.platform.PlatformAudio

/**
 * Kotlin/Wasm: the app is served from the JS target (index.html loads webApp.js),
 * so this fallback only keeps the wasmJs compilation satisfied.
 */
actual fun webPlatformAudio(): PlatformAudio = NoAudio
