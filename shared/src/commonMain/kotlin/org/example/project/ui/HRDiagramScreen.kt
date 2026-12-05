package org.example.project.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.example.project.model.SpectralClass
import org.example.project.model.Star
import org.example.project.sonification.SequenceNode
import kotlin.math.ln

// Plot insets (px) leaving room for the edge axis labels.
private const val PAD_L = 34f
private const val PAD_R = 16f
private const val PAD_T = 16f
private const val PAD_B = 30f

/** Temperature → X fraction (0 left/hot .. 1 right/cool), log scale, reversed. */
private fun tempXFraction(tempK: Int): Float {
    val logT = ln(tempK.toDouble())
    val f = 1.0 - (logT - ln(3000.0)) / (ln(35000.0) - ln(3000.0))
    return f.coerceIn(0.0, 1.0).toFloat()
}

/** Luminosity → Y fraction (0 top/bright .. 1 bottom/dim), log scale. */
private fun lumYFraction(lumSolar: Double): Float {
    val logL = ln(lumSolar.coerceAtLeast(1e-5))
    val f = 1.0 - (logL - ln(1e-5)) / (ln(200000.0) - ln(1e-5))
    return f.coerceIn(0.0, 1.0).toFloat()
}

private fun plotPos(xf: Float, yf: Float, w: Float, h: Float): Offset =
    Offset(PAD_L + xf * (w - PAD_L - PAD_R), PAD_T + yf * (h - PAD_T - PAD_B))

/**
 * The Hertzsprung–Russell diagram: every catalog star plotted by surface
 * temperature (hot left, cool right — the traditional reversed axis) against
 * luminosity (bright top, dim bottom).
 *
 *  • Tap a star to hear it and open its player.
 *  • Drag a box to play every star inside it at once (a chord of that region).
 *  • Sweep to play them hot→cool as a descending pitch run, a cursor tracking
 *    the note that is sounding.
 */
@Composable
fun HRDiagramScreen(
    stars: List<Star>,
    playingStarId: String?,
    onStarSelect: (Star) -> Unit,
    onPlayRegion: (List<Star>) -> Unit,
    onSweep: (List<Star>) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Precomputed, size-independent plot fractions.
    val fractions = remember(stars) {
        stars.associate { it.id to Offset(tempXFraction(it.temperatureK), lumYFraction(it.luminositySolar)) }
    }
    fun xf(star: Star) = fractions[star.id]?.x ?: 0.5f
    fun yf(star: Star) = fractions[star.id]?.y ?: 0.5f

    // Selection box (px, in canvas space).
    var boxStart by remember { mutableStateOf<Offset?>(null) }
    var boxEnd by remember { mutableStateOf<Offset?>(null) }

    // Sweep state.
    var sweepId by remember { mutableStateOf(0) }
    var sweeping by remember { mutableStateOf(false) }
    var activeId by remember { mutableStateOf<String?>(null) }
    val cursor = remember { Animatable(-1f) }   // x fraction of the sweeping cursor; <0 = hidden

    LaunchedEffect(sweepId) {
        if (sweepId == 0) return@LaunchedEffect
        val order = stars.sortedByDescending { it.temperatureK }
        if (order.isEmpty()) return@LaunchedEffect
        sweeping = true
        onSweep(order)
        val step = (SequenceNode.DEFAULT_DURATION_MS + SequenceNode.DEFAULT_REST_MS).toInt()
        try {
            cursor.snapTo(xf(order.first()))
            for (i in order.indices) {
                activeId = order[i].id
                val to = if (i < order.lastIndex) xf(order[i + 1]) else xf(order[i])
                cursor.snapTo(xf(order[i]))
                cursor.animateTo(to, tween(step, easing = LinearEasing))
            }
        } finally {
            activeId = null
            sweeping = false
            cursor.snapTo(-1f)
        }
    }

    val zoneBrush = Brush.horizontalGradient(
        listOf(
            SpectralClass.O.starColor.toColor().copy(alpha = 0.16f),
            SpectralClass.A.starColor.toColor().copy(alpha = 0.10f),
            SpectralClass.G.starColor.toColor().copy(alpha = 0.12f),
            SpectralClass.K.starColor.toColor().copy(alpha = 0.12f),
            SpectralClass.M.starColor.toColor().copy(alpha = 0.18f),
        )
    )

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = SpaceM),
    ) {
        Spacer(Modifier.height(SpaceXxl))
        Text("H–R Diagram", style = TitleStyle)
        Spacer(Modifier.height(SpaceXs))
        Text("Temperature vs. luminosity — tap a star, drag a box, or sweep.", style = CaptionStyle)

        Spacer(Modifier.height(SpaceL))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SpaceM)) {
            if (sweeping) {
                FlatButton("Stop", onClick = { onStop(); sweeping = false; activeId = null })
            } else {
                FlatButton("Sweep hot → cool", onClick = { sweepId++ })
            }
            val active = activeId?.let { id -> stars.firstOrNull { it.id == id } }
            if (active != null) {
                Text(active.name, style = DataStyle.copy(color = GoldDeep, fontSize = CaptionStyle.fontSize), maxLines = 1)
            }
        }

        Spacer(Modifier.height(SpaceM))

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(CornerM))
                .border(BorderStroke(1.dp, GlassBorder), RoundedCornerShape(CornerM))
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(stars) {
                        detectTapGestures { tap ->
                            val w = size.width.toFloat(); val h = size.height.toFloat()
                            val hit = stars.minByOrNull { (plotPos(xf(it), yf(it), w, h) - tap).getDistance() }
                            if (hit != null && (plotPos(xf(hit), yf(hit), w, h) - tap).getDistance() < 34f) {
                                onStarSelect(hit)
                            }
                        }
                    }
                    .pointerInput(stars) {
                        detectDragGestures(
                            onDragStart = { boxStart = it; boxEnd = it },
                            onDragCancel = { boxStart = null; boxEnd = null },
                            onDrag = { change, _ -> change.consume(); boxEnd = change.position },
                            onDragEnd = {
                                val s = boxStart; val e = boxEnd
                                if (s != null && e != null) {
                                    val w = size.width.toFloat(); val h = size.height.toFloat()
                                    val rect = Rect(
                                        Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                                        Offset(maxOf(s.x, e.x), maxOf(s.y, e.y))
                                    )
                                    val inside = stars.filter { rect.contains(plotPos(xf(it), yf(it), w, h)) }
                                    if (inside.isNotEmpty()) onPlayRegion(inside)
                                }
                                boxStart = null; boxEnd = null
                            }
                        )
                    }
            ) {
                val w = size.width; val h = size.height

                // Temperature zones behind everything.
                drawRect(zoneBrush)

                // Faint plot frame.
                val frame = Offset(PAD_L, PAD_T)
                drawRect(
                    color = GlassBorder,
                    topLeft = frame,
                    size = Size(w - PAD_L - PAD_R, h - PAD_T - PAD_B),
                    style = Stroke(1f)
                )

                // Stars: glow + core, with a gold ring on the playing/active one.
                stars.forEach { star ->
                    val p = plotPos(xf(star), yf(star), w, h)
                    val c = star.spectralClass.starColor.toColor()
                    val isActive = star.id == activeId || star.id == playingStarId
                    drawCircle(c.copy(alpha = 0.30f), radius = if (isActive) 16f else 12f, center = p)
                    drawCircle(c, radius = 6f, center = p)
                    drawCircle(Color.White.copy(alpha = 0.9f), radius = 2.4f, center = p)
                    if (isActive) {
                        drawCircle(GoldDeep, radius = 13f, center = p, style = Stroke(2f))
                    }
                }

                // Selection box while dragging.
                val s = boxStart; val e = boxEnd
                if (s != null && e != null) {
                    val tl = Offset(minOf(s.x, e.x), minOf(s.y, e.y))
                    val sz = Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y))
                    drawRect(GoldDeep.copy(alpha = 0.12f), topLeft = tl, size = sz)
                    drawRect(GoldDeep, topLeft = tl, size = sz, style = Stroke(1.5f))
                }

                // Sweep cursor.
                val cf = cursor.value
                if (cf >= 0f) {
                    val x = PAD_L + cf * (w - PAD_L - PAD_R)
                    drawLine(
                        GoldDeep.copy(alpha = 0.8f),
                        start = Offset(x, PAD_T),
                        end = Offset(x, h - PAD_B),
                        strokeWidth = 2f
                    )
                }
            }

            // Axis labels (overlaid, theme-consistent).
            Text("HOT", style = LabelStyle.copy(color = InkSoft),
                modifier = Modifier.align(Alignment.TopStart).padding(start = SpaceL, top = SpaceXs))
            Text("COOL", style = LabelStyle.copy(color = InkSoft),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = SpaceS, top = SpaceXs))
            Text("LUMINOUS", style = LabelStyle.copy(color = InkFaint),
                modifier = Modifier.align(Alignment.TopStart).padding(start = SpaceXs, top = SpaceXl))
            Text("DIM", style = LabelStyle.copy(color = InkFaint),
                modifier = Modifier.align(Alignment.BottomStart).padding(start = SpaceXs, bottom = SpaceL))
        }

        Spacer(Modifier.height(SpaceS))
        Text(
            "Main sequence runs top-left to bottom-right · giants sit upper-right · the Sun is mid-chart.",
            style = CaptionStyle.copy(color = InkFaint),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(SpaceL))
    }
}
