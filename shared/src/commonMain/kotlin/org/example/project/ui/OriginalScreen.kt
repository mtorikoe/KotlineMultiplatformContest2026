package org.example.project.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import org.example.project.model.Star
import org.example.project.model.StarCatalog
import org.example.project.platform.copyToClipboard
import org.example.project.sonification.Composition
import org.example.project.sonification.CompositionCodec
import org.example.project.sonification.ConstellationComposer
import org.example.project.sonification.PlayMode
import org.example.project.sonification.SequenceNode
import kotlin.math.roundToInt

/**
 * "Original" — the Constellation Sequencer.
 *
 * Pick any number of stars (or tap a constellation to grab them all) and lay
 * them out on a timeline. Play them as a melody that walks the track left → right
 * ([PlayMode.SEQUENCE]), or stacked into a chord ([PlayMode.LAYER]). Drag the
 * nodes to reorder; a gold ring tracks the note that is currently sounding.
 */
@Composable
fun OriginalScreen(
    stars: List<Star>,
    playing: Boolean,
    onPlay: (Composition) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Ordered selection — the source of truth for the track, left → right.
    val selected = remember { mutableStateListOf<String>() }
    var playMode by remember { mutableStateOf(PlayMode.SEQUENCE) }
    var noteMs by remember { mutableStateOf(SequenceNode.DEFAULT_DURATION_MS) }
    var gapMs by remember { mutableStateOf(SequenceNode.DEFAULT_REST_MS) }

    val ordered: List<Star> = selected.mapNotNull { id -> stars.firstOrNull { it.id == id } }
    val constellations = remember { StarCatalog.constellationGroups.keys.sorted() }

    fun composition() = Composition(
        nodes = ordered.map { SequenceNode(it, noteMs, gapMs) },
        mode = playMode
    )

    fun reorder(from: Int, to: Int) {
        if (from == to || from !in selected.indices) return
        val target = to.coerceIn(0, selected.lastIndex)
        selected.add(target, selected.removeAt(from))
    }

    // Playhead: while a sequence plays, light up the node that is sounding now.
    var activeIndex by remember { mutableStateOf(-1) }
    LaunchedEffect(playing, playMode, ordered.size, noteMs, gapMs) {
        activeIndex = -1
        if (!playing || playMode != PlayMode.SEQUENCE || ordered.isEmpty()) return@LaunchedEffect
        val step = noteMs + gapMs
        val total = step * ordered.size
        val t0 = withFrameMillis { it }
        while (true) {
            val elapsed = withFrameMillis { it } - t0
            if (elapsed >= total) break
            val idx = (elapsed / step).toInt().coerceIn(0, ordered.lastIndex)
            val within = elapsed - idx * step
            activeIndex = if (within < noteMs) idx else -1   // dark during the rest
        }
        activeIndex = -1
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SpaceM),
    ) {
        Spacer(Modifier.height(SpaceXxl))
        Text("Original", style = TitleStyle)
        Spacer(Modifier.height(SpaceXs))
        Text("Sequence stars into a melody — or layer them into a chord.", style = CaptionStyle)

        Spacer(Modifier.height(SpaceXl))

        // ── Constellations: one tap arranges a whole figure ─────
        SectionHeader("Constellations")
        Spacer(Modifier.height(SpaceS))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SpaceS)
        ) {
            constellations.forEach { name ->
                val count = ConstellationComposer.starsFor(name).size
                Chip(
                    label = "$name · $count",
                    selected = false,
                    onClick = {
                        selected.clear()
                        selected.addAll(ConstellationComposer.starsFor(name).map { it.id })
                        playMode = PlayMode.SEQUENCE
                    }
                )
            }
        }

        Spacer(Modifier.height(SpaceXl))

        SectionHeader("Choose stars")
        Spacer(Modifier.height(SpaceS))
        StarPicker(
            stars = stars,
            selected = selected,
            onToggle = { id -> if (id in selected) selected.remove(id) else selected.add(id) }
        )

        Spacer(Modifier.height(SpaceXl))

        // ── The sequencer ──────────────────────────────────────
        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(CornerL)).padding(SpaceL)
        ) {
            // Mode toggle
            Row(horizontalArrangement = Arrangement.spacedBy(SpaceS)) {
                Chip("Sequence", playMode == PlayMode.SEQUENCE) { playMode = PlayMode.SEQUENCE }
                Chip("Layer", playMode == PlayMode.LAYER) { playMode = PlayMode.LAYER }
            }

            Spacer(Modifier.height(SpaceM))

            Text(
                when (ordered.size) {
                    0 -> "No stars yet"
                    1 -> "1 star"
                    else -> "${ordered.size} stars"
                },
                style = HeadingStyle
            )
            Spacer(Modifier.height(SpaceXs))
            Text(
                when {
                    ordered.isEmpty() -> "Tap a constellation, or pick stars above, to build a track."
                    playMode == PlayMode.SEQUENCE -> "Drag to reorder · tap a node to remove"
                    else -> "All stars sound together as one chord"
                },
                style = CaptionStyle
            )

            Spacer(Modifier.height(SpaceM))

            if (ordered.isEmpty()) {
                EmptyTrack()
            } else {
                SequencerTrack(
                    nodes = ordered,
                    activeIndex = activeIndex,
                    layerGlow = playing && playMode == PlayMode.LAYER,
                    onReorder = ::reorder,
                    onRemove = { id -> selected.remove(id) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Spacing controls only matter for a melody.
            if (playMode == PlayMode.SEQUENCE && ordered.isNotEmpty()) {
                Spacer(Modifier.height(SpaceM))
                Stepper(
                    label = "Note",
                    valueText = "${noteMs} ms",
                    onDec = { noteMs = (noteMs - 100).coerceAtLeast(200) },
                    onInc = { noteMs = (noteMs + 100).coerceAtMost(2000) }
                )
                Spacer(Modifier.height(SpaceS))
                Stepper(
                    label = "Gap",
                    valueText = "${gapMs} ms",
                    onDec = { gapMs = (gapMs - 100).coerceAtLeast(0) },
                    onInc = { gapMs = (gapMs + 100).coerceAtMost(1000) }
                )
            }

            Spacer(Modifier.height(SpaceL))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SpaceM)) {
                if (playing) {
                    FlatButton("Stop", onClick = onStop)
                } else {
                    val label = when {
                        ordered.isEmpty() -> "Play"
                        playMode == PlayMode.LAYER -> if (ordered.size < 2) "Play" else "Play together"
                        else -> "Play sequence"
                    }
                    FlatButton(
                        label = label,
                        onClick = { if (ordered.isNotEmpty()) onPlay(composition()) },
                        emphasised = ordered.isNotEmpty()
                    )
                }
                if (selected.isNotEmpty()) {
                    Text(
                        "Clear",
                        style = LabelStyle.copy(color = InkFaint, letterSpacing = DataStyle.letterSpacing),
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerS))
                            .clickable { selected.clear() }
                            .padding(horizontal = SpaceM, vertical = SpaceS)
                    )
                }
            }

            // ── Share & load ───────────────────────────────────
            var shareCode by remember { mutableStateOf<String?>(null) }
            var loadText by remember { mutableStateOf("") }
            var toast by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(toast) {
                if (toast != null) { delay(2200); toast = null }
            }

            Spacer(Modifier.height(SpaceL))
            Box(Modifier.fillMaxWidth().height(1.dp).background(GlassBorder))
            Spacer(Modifier.height(SpaceL))

            Row(horizontalArrangement = Arrangement.spacedBy(SpaceM), verticalAlignment = Alignment.CenterVertically) {
                FlatButton(
                    label = "Share",
                    emphasised = ordered.isNotEmpty(),
                    onClick = {
                        if (ordered.isNotEmpty()) {
                            val code = CompositionCodec.encode(composition())
                            shareCode = code
                            toast = if (copyToClipboard(code)) "Composition code copied!"
                                    else "Copy unavailable — select the code below"
                        }
                    }
                )
            }

            shareCode?.let { code ->
                Spacer(Modifier.height(SpaceS))
                Text(
                    code,
                    style = DataStyle.copy(color = GoldDeep, fontSize = CaptionStyle.fontSize),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerS))
                        .border(androidx.compose.foundation.BorderStroke(1.dp, GlassBorder), RoundedCornerShape(CornerS))
                        .padding(SpaceM)
                )
            }

            Spacer(Modifier.height(SpaceL))
            Text("LOAD A CODE", style = LabelStyle.copy(color = InkSoft))
            Spacer(Modifier.height(SpaceS))
            Row(horizontalArrangement = Arrangement.spacedBy(SpaceS), verticalAlignment = Alignment.CenterVertically) {
                CodeField(
                    value = loadText,
                    onValueChange = { loadText = it },
                    modifier = Modifier.weight(1f)
                )
                FlatButton(
                    label = "Load",
                    emphasised = loadText.isNotBlank(),
                    onClick = {
                        val decoded = CompositionCodec.decode(loadText)
                        if (decoded == null || decoded.isEmpty) {
                            toast = "Invalid code"
                        } else {
                            selected.clear()
                            selected.addAll(decoded.nodes.map { it.star.id })
                            playMode = decoded.mode
                            decoded.nodes.firstOrNull()?.let {
                                noteMs = it.durationMs
                                gapMs = it.restMs
                            }
                            loadText = ""
                            toast = "Loaded ${decoded.nodes.size} stars"
                        }
                    }
                )
            }

            toast?.let {
                Spacer(Modifier.height(SpaceM))
                Text(
                    it,
                    style = CaptionStyle.copy(color = GoldDeep),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(SpaceXl))

        SectionHeader("Credits")
        CreditLine("Type", "DM Serif Display · Spectral · Space Mono (SIL OFL)")
        CreditLine("Icons", "Heroicons (MIT)")
        CreditLine("Imagery", "Each star's own photo — NASA/ESA, ESO, DSS & Wikimedia Commons")
        CreditLine("", "public domain / CC BY — credited on each file's Commons page")
        CreditLine("Data", "SIMBAD & standard astrophysical references")

        Spacer(Modifier.height(SpaceXxl))
    }
}

// ─── The track lane ────────────────────────────────────────────

private val NodeSize = 60.dp
private val NodeGap = SpaceM

@Composable
private fun SequencerTrack(
    nodes: List<Star>,
    activeIndex: Int,
    layerGlow: Boolean,
    onReorder: (Int, Int) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val slotPx = with(density) { (NodeSize + NodeGap).toPx() }

    var dragIndex by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableStateOf(0f) }

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(vertical = SpaceS),
        horizontalArrangement = Arrangement.spacedBy(NodeGap),
        verticalAlignment = Alignment.Top,
    ) {
        nodes.forEachIndexed { index, star ->
            val dragging = index == dragIndex
            SequencerNode(
                star = star,
                order = index + 1,
                active = index == activeIndex || layerGlow,
                dragging = dragging,
                translationX = if (dragging) dragOffset else 0f,
                onRemove = { onRemove(star.id) },
                modifier = Modifier.pointerInput(star.id) {
                    detectDragGestures(
                        onDragStart = { dragIndex = index; dragOffset = 0f },
                        onDragEnd = { dragIndex = -1; dragOffset = 0f },
                        onDragCancel = { dragIndex = -1; dragOffset = 0f },
                        onDrag = { change, delta ->
                            change.consume()
                            dragOffset += delta.x
                            val from = dragIndex
                            if (from >= 0) {
                                val target = (from + (dragOffset / slotPx).roundToInt())
                                    .coerceIn(0, nodes.lastIndex)
                                if (target != from) {
                                    onReorder(from, target)
                                    dragOffset -= (target - from) * slotPx
                                    dragIndex = target
                                }
                            }
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun SequencerNode(
    star: Star,
    order: Int,
    active: Boolean,
    dragging: Boolean,
    translationX: Float,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = star.spectralClass.starColor.toColor()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { this.translationX = translationX }
            .width(NodeSize),
    ) {
        Box(
            Modifier
                .size(NodeSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.22f)))
                )
                .then(
                    if (active || dragging)
                        Modifier.border(BorderStroke(2.dp, GoldDeep), CircleShape)
                    else
                        Modifier.border(BorderStroke(1.dp, GlassBorder), CircleShape)
                )
                .clickable { onRemove() },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$order",
                style = DataStyle.copy(
                    fontSize = CaptionStyle.fontSize,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(Modifier.height(SpaceXs))
        Text(
            star.name,
            style = CaptionStyle.copy(fontSize = LabelStyle.fontSize),
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(NodeSize + SpaceM)
        )
    }
}

@Composable
private fun EmptyTrack() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(NodeSize + SpaceXl)
            .clip(RoundedCornerShape(CornerM))
            .border(BorderStroke(1.dp, GlassBorder), RoundedCornerShape(CornerM)),
        contentAlignment = Alignment.Center
    ) {
        Text("Your track is empty", style = CaptionStyle.copy(color = InkFaint))
    }
}

// ─── Small controls ────────────────────────────────────────────

@Composable
private fun Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label.uppercase(),
        style = LabelStyle.copy(
            color = if (selected) GoldDeep else InkFaint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = DataStyle.letterSpacing
        ),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(CornerS))
            .border(
                BorderStroke(
                    if (selected) 1.5.dp else 1.dp,
                    if (selected) GoldDeep.copy(alpha = 0.9f) else GlassBorder
                ),
                RoundedCornerShape(CornerS)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = SpaceM, vertical = SpaceS)
    )
}

@Composable
private fun Stepper(
    label: String,
    valueText: String,
    onDec: () -> Unit,
    onInc: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpaceS)
    ) {
        Text(label.uppercase(), style = LabelStyle.copy(color = InkSoft), modifier = Modifier.width(56.dp))
        StepButton("–", onDec)
        Text(
            valueText,
            style = DataStyle.copy(color = GoldDeep, fontSize = CaptionStyle.fontSize),
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 72.dp)
        )
        StepButton("+", onInc)
    }
}

@Composable
private fun StepButton(glyph: String, onClick: () -> Unit) {
    Text(
        glyph,
        style = DataStyle.copy(color = Ink, fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .size(32.dp)
            .glass(RoundedCornerShape(CornerS))
            .clickable(onClick = onClick)
            .wrapContentHeight(Alignment.CenterVertically)
    )
}

@Composable
private fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = DataStyle.copy(color = Ink, fontSize = CaptionStyle.fontSize),
        cursorBrush = SolidColor(GoldDeep),
        modifier = modifier
            .glass(RoundedCornerShape(CornerS))
            .padding(horizontal = SpaceM, vertical = SpaceM),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        "paste SOS://…",
                        style = DataStyle.copy(color = InkFaint, fontSize = CaptionStyle.fontSize),
                        maxLines = 1
                    )
                }
                inner()
            }
        }
    )
}

// ─── Star picker (wrapping chip grid) ──────────────────────────

@Composable
private fun StarPicker(
    stars: List<Star>,
    selected: List<String>,
    onToggle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(SpaceS)) {
        stars.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(SpaceS)) {
                pair.forEach { star ->
                    StarChip(
                        star = star,
                        isSelected = star.id in selected,
                        onClick = { onToggle(star.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StarChip(
    star: Star,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .glass(RoundedCornerShape(CornerM))
            .then(if (isSelected) Modifier.border(BorderStroke(1.5.dp, GoldDeep.copy(alpha = 0.9f)), RoundedCornerShape(CornerM)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = SpaceM, vertical = SpaceM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpaceS)
    ) {
        StarDot(star, size = 22.dp)
        Text(
            star.name,
            style = BodyStyle.copy(
                fontSize = CaptionStyle.fontSize,
                color = if (isSelected) GoldDeep else Ink,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CreditLine(tag: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = SpaceXs), horizontalArrangement = Arrangement.spacedBy(SpaceM)) {
        Text(tag.uppercase(), style = LabelStyle.copy(color = GoldDeep), modifier = Modifier.width(72.dp))
        Text(text, style = CaptionStyle, modifier = Modifier.weight(1f))
    }
}
