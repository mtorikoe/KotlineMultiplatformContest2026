package org.example.project.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import org.example.project.sonification.WaveformRenderer

/**
 * Live oscilloscope for the star's sound.
 *
 * It does not analyse audio output — it reads the very same PCM [samples] the
 * sonification engine produced, so the trace is the true waveform. Playback is
 * tracked by wall-clock time, so the window slides in step with the audio and
 * you can literally see the shape differ between a sine (A-class), a soft-clipped
 * square (O/B) and a sawtooth. When sound stops the line eases back to flat.
 *
 * Pure Compose Canvas — zero platform code.
 */
@Composable
fun WaveformVisualizer(
    samples: FloatArray,
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    sampleRate: Int = WaveformRenderer.SAMPLE_RATE,
    windowSize: Int = 512,
) {
    // Current read head into the sample buffer.
    var playbackPosition by remember(samples) { mutableStateOf(0) }

    // Advance the read head in real time while the sound plays.
    LaunchedEffectPlayback(isPlaying, samples, sampleRate) { playbackPosition = it }

    // Graceful flatline: the trace amplitude eases to 0 when the sound stops.
    val level by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "waveLevel"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        if (w <= 0f || h <= 0f) return@Canvas

        val path = Path()
        if (samples.isEmpty()) {
            // Nothing to show — draw a flat baseline.
            path.moveTo(0f, midY)
            path.lineTo(w, midY)
        } else {
            val win = windowSize.coerceAtMost(samples.size)
            val start = playbackPosition.coerceIn(0, (samples.size - win).coerceAtLeast(0))
            val denom = (win - 1).coerceAtLeast(1)
            for (i in 0 until win) {
                val sample = samples[start + i] * level
                val x = (i.toFloat() / denom) * w
                val y = midY - sample * (h / 2f) * 0.9f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }

        // Layered strokes fake a soft glow: wide + faint under a crisp core.
        drawPath(path, color = color.copy(alpha = 0.22f), style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color = color.copy(alpha = 0.5f), style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color = color, style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * Drives [onPosition] from real elapsed time whenever [isPlaying] is true,
 * resetting to the start of [samples] each time playback begins.
 */
@Composable
private fun LaunchedEffectPlayback(
    isPlaying: Boolean,
    samples: FloatArray,
    sampleRate: Int,
    onPosition: (Int) -> Unit,
) {
    androidx.compose.runtime.LaunchedEffect(isPlaying, samples) {
        if (!isPlaying || samples.isEmpty()) return@LaunchedEffect
        onPosition(0)
        val startNanos = withFrameNanos { it }
        while (true) {
            val nowNanos = withFrameNanos { it }
            val elapsedSec = (nowNanos - startNanos) / 1_000_000_000f
            val pos = (elapsedSec * sampleRate).toInt()
            onPosition(pos)
            if (pos >= samples.size) break
        }
    }
}
