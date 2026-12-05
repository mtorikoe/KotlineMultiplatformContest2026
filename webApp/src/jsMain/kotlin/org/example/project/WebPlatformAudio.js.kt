package org.example.project

import org.example.project.platform.PlatformAudio
import org.example.project.platform.WebAudioPlayer

/** Kotlin/JS: real sound through the Web Audio API. */
actual fun webPlatformAudio(): PlatformAudio = WebAudioPlayer()
