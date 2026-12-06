# StellarSynth — *the night, heard*

**StellarSynth turns real stars into sound.** Every star in the catalog carries
genuine astrophysical data (temperature, luminosity, radius, spectral class),
and a shared Kotlin sonification engine maps that physics to a synthesized
voice you can play, sequence, visualize, and share.

Built with **Kotlin Multiplatform** and **Compose Multiplatform**, it runs from
a single shared codebase on **Android** and the **Web** (Kotlin/JS and
Kotlin/Wasm). All of the interesting logic — the sonification engine, the PCM
waveform renderer, the sequencer, and the share-code codec — lives in
`commonMain` and is 100% shared; only audio output and clipboard access cross
the platform boundary via `expect`/`actual`.

---

## Features

| Screen | What it does | How to try it |
|---|---|---|
| **Home** — interactive sky | A live, pannable night sky filling the screen. Catalog stars are placed across a larger sky you can drag around. | Open the app (starts on Home). Drag the sky; tap a star to select it, then **Open** to meet it. |
| **Catalog** | The 20 stars as a filterable list, grouped and filterable by spectral class (O–M). | Tap the **Catalog** tab. Tap a spectral-class chip to filter; tap a star to open its player. |
| **Chart** — H–R Diagram | A Hertzsprung–Russell scatter plot: temperature (hot ← → cool, reversed log X) vs. luminosity (bright top, dim bottom), over faint temperature zones. | Tap the **Chart** tab. **Tap** a dot to hear + open a star. **Drag a box** over a region to play those stars as a chord. **Sweep hot → cool** to hear a descending-pitch run with a cursor tracking each note. |
| **Player** + Live Waveform | A star's detail view. A real-time **oscilloscope** above the glow draws the actual waveform (sine vs. square vs. sawtooth), reading the same PCM the speaker plays; it flatlines when the sound stops. | Open any star and press **Listen**. Compare Vega (smooth sine) with Spica (buzzy square). |
| **Original** — Constellation Sequencer | Arrange stars on a timeline. **Sequence** plays them as a melody; **Layer** plays them as a chord. Drag nodes to reorder, tap to remove, adjust note/gap tempo. Tap a constellation to auto-arrange its stars (coolest → hottest). | Tap the **Original** tab → tap a constellation (e.g. **Orion**) → **Play sequence**. |
| **Share codes** | Encode your arrangement to a short code like `SOS://BET-RIG-BEL/T800/G200/SEQ`, copied to the clipboard; paste one back to rebuild the exact same stars, order, tempo, and mode. | In **Original**, build a track → **Share** (code is copied). Paste a code into **Load a code** → **Load**. |

### The sonification mapping

Each star's physics drives its sound (see `SonificationEngine`):

- **Temperature → pitch** (hotter = higher, logarithmic, quantized to semitones)
- **Spectral class → timbre** (O/B square, A sawtooth, F/K triangle, G/M sine)
- **Luminosity → amplitude** (brighter = louder)
- **Radius → note duration + ADSR envelope** (bigger = longer, slower attack)

---

## Architecture

```
shared/                         Shared Kotlin Multiplatform library
  commonMain/                   100% shared — all logic + all UI (Compose Multiplatform)
    model/                      Star, StarCatalog, SpectralClass
    sonification/               SonificationEngine, WaveformRenderer, Composition,
                                CompositionCodec  (pure, testable, no platform APIs)
    platform/                   PlatformAudio + copyToClipboard() — expect declarations
    ui/                         App shell, screens, components, theme
  androidMain/                  actual copyToClipboard() (ClipboardManager)
  jsMain/                       WebAudioPlayer + actual copyToClipboard() (navigator.clipboard)
  wasmJsMain/                   actual copyToClipboard()
  commonTest/                   Shared unit tests (sequencer, codec, timing)
androidApp/                     Android entry point (MainActivity, AndroidAudioPlayer)
webApp/                         Web entry point (JS + Wasm); webMain/resources/index.html
```

**Platform boundary.** The common engine produces mono PCM `FloatArray`s; each
platform implements `PlatformAudio.playSamples(...)` to push them to native
output (Android `AudioTrack`, Web Audio API). Clipboard access is the other
`expect`/`actual` pair. Everything else — including the entire UI — is shared.

---

## Prerequisites

- **JDK 17+** (to run Gradle / Android Gradle Plugin 9).
- **Android SDK** with an API-level build + a device or emulator, for the
  Android target. Point the build at your SDK via `local.properties`
  (`sdk.dir=/path/to/Android/sdk`); Android Studio writes this automatically.
- No manual Node.js install is needed for the web target — Gradle provisions
  the toolchain.

The build uses the Gradle wrapper, so no local Gradle install is required. On
Windows use `gradlew.bat` in place of `./gradlew` below.

| Tool | Version |
|---|---|
| Kotlin | 2.4.21 |
| Compose Multiplatform | 1.12.2 |
| Android Gradle Plugin | 9.1.1 |
| Android min / compile SDK | 24 / 37 |
| JVM target | 11 |

---

## Build & run

### Android

```bash
# Install and launch on a connected device or running emulator:
./gradlew :androidApp:installDebug

# Or just build the APK (output under androidApp/build/outputs/apk/debug/):
./gradlew :androidApp:assembleDebug
```

With multiple devices/emulators attached, select one:
`ANDROID_SERIAL=<serial> ./gradlew :androidApp:installDebug`
(list serials with `adb devices`). Then open **StellarSynth** from the launcher.

### Web

The web app ships from the **Kotlin/JS** target, which has full audio (Web Audio
API). A Kotlin/Wasm target is also configured (it renders identically but falls
back to silent audio).

```bash
# Recommended — JS target, full sound:
./gradlew :webApp:jsBrowserDevelopmentRun

# Wasm target (renders the same; audio is silent):
./gradlew :webApp:wasmJsBrowserDevelopmentRun
```

The dev server serves at **http://localhost:8080/** (it picks the next free port,
e.g. 8081, if 8080 is busy — watch the console output). It keeps running and
hot-reloads the bundle; stop it with `Ctrl+C`.

> **Emulator audio note:** on an Android emulator, sound may be silent due to
> host audio routing — the sonification itself is correct (the waveform
> visualizer animates from the real PCM regardless). Use a physical device or
> the JS web build to hear it.

---

## Tests

Shared unit tests cover the sonification/sequencer math and the share-code codec.

```bash
./gradlew :shared:testAndroidHostTest   # run on the JVM host (fastest)
./gradlew :shared:jsTest                # Kotlin/JS (browser)
./gradlew :shared:wasmJsTest            # Kotlin/Wasm (browser)
./gradlew :shared:allTests              # all targets, aggregated report
```

---

## Credits

- **Type** — DM Serif Display · Spectral · Space Mono (SIL OFL)
- **Icons** — Heroicons (MIT)
- **Imagery** — each star's own photo (NASA/ESA, ESO, DSS & Wikimedia Commons;
  public domain / CC BY, credited on each file's Commons page)
- **Data** — SIMBAD and standard astrophysical references

---

*A Kotlin Multiplatform Contest 2026 project.*
