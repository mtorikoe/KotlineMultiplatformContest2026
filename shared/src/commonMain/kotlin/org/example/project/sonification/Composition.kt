package org.example.project.sonification

import org.example.project.model.Star
import org.example.project.model.StarCatalog

/**
 * How a set of stars is heard.
 *
 *  • [SEQUENCE] — the stars play one after another as a melody (walk the track
 *    left → right).
 *  • [LAYER]    — the stars sound at once as a chord (the original behaviour).
 */
enum class PlayMode { SEQUENCE, LAYER }

/**
 * One note on the Constellation Sequencer timeline.
 *
 * @param star       the star whose sonified voice plays.
 * @param durationMs how long the note sounds.
 * @param restMs     the silent gap before the next note (ignored in [PlayMode.LAYER]).
 */
data class SequenceNode(
    val star: Star,
    val durationMs: Long = DEFAULT_DURATION_MS,
    val restMs: Long = DEFAULT_REST_MS,
) {
    companion object {
        const val DEFAULT_DURATION_MS = 800L
        const val DEFAULT_REST_MS = 200L
    }
}

/**
 * An ordered arrangement of stars plus the mode they are heard in.
 * This is pure [commonMain] data — [WaveformRenderer] turns it into PCM samples
 * with no platform code involved.
 */
data class Composition(
    val nodes: List<SequenceNode>,
    val mode: PlayMode = PlayMode.SEQUENCE,
) {
    val isEmpty: Boolean get() = nodes.isEmpty()

    /**
     * Wall-clock length of the arrangement in milliseconds.
     * For [PlayMode.SEQUENCE] this is the sum of every note and its trailing
     * rest; for [PlayMode.LAYER] it is the longest single note (the others
     * overlap it).
     */
    val totalMs: Long
        get() = when (mode) {
            PlayMode.SEQUENCE -> nodes.sumOf { it.durationMs + it.restMs }
            PlayMode.LAYER -> nodes.maxOfOrNull { it.durationMs }?.plus(nodes.size * 300L) ?: 0L
        }

    /** Millisecond offset at which the note at [index] begins (SEQUENCE only). */
    fun startOffsetMs(index: Int): Long {
        var acc = 0L
        for (i in 0 until index.coerceIn(0, nodes.size)) {
            acc += nodes[i].durationMs + nodes[i].restMs
        }
        return acc
    }
}

/**
 * Builds a [Composition] from a whole constellation.
 *
 * Tapping a constellation name auto-selects every catalog star that belongs to
 * it and arranges them into a phrase. With no sky coordinates to trace, the
 * notes are ordered by temperature (coolest → hottest), so the motif rises in
 * pitch — e.g. Orion becomes Betelgeuse → Rigel → Bellatrix.
 */
object ConstellationComposer {

    fun compose(
        constellation: String,
        mode: PlayMode = PlayMode.SEQUENCE,
        durationMs: Long = SequenceNode.DEFAULT_DURATION_MS,
        restMs: Long = SequenceNode.DEFAULT_REST_MS,
        catalog: List<Star> = StarCatalog.stars,
    ): Composition {
        val stars = starsFor(constellation, catalog)
        return Composition(
            nodes = stars.map { SequenceNode(it, durationMs, restMs) },
            mode = mode,
        )
    }

    /** Catalog stars of [constellation], ordered coolest → hottest. */
    fun starsFor(constellation: String, catalog: List<Star> = StarCatalog.stars): List<Star> =
        catalog.filter { it.constellation == constellation }
            .sortedBy { it.temperatureK }
}
