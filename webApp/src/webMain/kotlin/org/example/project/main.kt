package org.example.project

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import org.example.project.platform.PlatformAudio
import org.example.project.ui.StellarSynthApp

/**
 * Audio output for the running web target.
 *
 * The JS target returns the Web Audio API player; the wasmJs target falls back
 * to silence (its interop differs). The entry point lives in [webMain], which is
 * shared by both targets and therefore cannot reference a target-specific player
 * directly — so each target supplies its own [actual].
 */
expect fun webPlatformAudio(): PlatformAudio

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport {
        StellarSynthApp(audio = webPlatformAudio())
    }
}
