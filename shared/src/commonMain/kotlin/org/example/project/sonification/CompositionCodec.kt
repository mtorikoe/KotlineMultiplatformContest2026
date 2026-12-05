package org.example.project.sonification

import org.example.project.model.Star
import org.example.project.model.StarCatalog

/**
 * Encodes a [Composition] to a short, shareable text code and back.
 *
 * Example:  `SOS://BET-RIG-BEL/T800/G200/SEQ`
 *   • `SOS://`      — "Sound Of the Stars" scheme marker.
 *   • `BET-RIG-BEL` — stars, in order, as three-letter codes.
 *   • `T800`        — note length in ms.
 *   • `G200`        — rest/gap in ms.
 *   • `SEQ` / `LAY` — play mode.
 *
 * Pure [commonMain] string manipulation — the shared logic a second device
 * uses to rebuild the exact same arrangement (same stars, order, tempo, mode).
 */
object CompositionCodec {

    const val PREFIX = "SOS://"

    /** Catalog star id → stable three-letter code (all 20 are distinct). */
    val STAR_CODES: Map<String, String> = mapOf(
        "spica" to "SPI",
        "rigel" to "RIG",
        "bellatrix" to "BEL",
        "regulus" to "REG",
        "achernar" to "ACH",
        "sirius" to "SIR",
        "vega" to "VEG",
        "fomalhaut" to "FOM",
        "deneb" to "DEN",
        "altair" to "ALT",
        "canopus" to "CAN",
        "procyon" to "PRO",
        "polaris" to "POL",
        "sun" to "SUN",
        "capella" to "CAP",
        "arcturus" to "ARC",
        "pollux" to "PLX",
        "aldebaran" to "ALD",
        "betelgeuse" to "BET",
        "antares" to "ANT",
    )

    private val CODE_TO_ID: Map<String, String> =
        STAR_CODES.entries.associate { (id, code) -> code to id }

    /** Three-letter code for a star (falls back to the first 3 letters of its id). */
    fun codeFor(star: Star): String =
        STAR_CODES[star.id] ?: star.id.take(3).uppercase()

    fun encode(composition: Composition): String {
        val stars = composition.nodes.joinToString("-") { codeFor(it.star) }
        val note = composition.nodes.firstOrNull()?.durationMs ?: SequenceNode.DEFAULT_DURATION_MS
        val gap = composition.nodes.firstOrNull()?.restMs ?: SequenceNode.DEFAULT_REST_MS
        val mode = if (composition.mode == PlayMode.SEQUENCE) "SEQ" else "LAY"
        return "$PREFIX$stars/T$note/G$gap/$mode"
    }

    /**
     * Parse a code back into a [Composition], or `null` if it is not a valid
     * code or names no known stars. Tolerant of extra whitespace and of the
     * T/G/mode fields appearing in any order; unknown fields are ignored.
     */
    fun decode(code: String, catalog: List<Star> = StarCatalog.stars): Composition? {
        val trimmed = code.trim()
        if (!trimmed.startsWith(PREFIX)) return null

        val parts = trimmed.removePrefix(PREFIX).split("/").filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        var note = SequenceNode.DEFAULT_DURATION_MS
        var gap = SequenceNode.DEFAULT_REST_MS
        var mode = PlayMode.SEQUENCE
        for (field in parts.drop(1)) {
            when {
                field == "SEQ" -> mode = PlayMode.SEQUENCE
                field == "LAY" -> mode = PlayMode.LAYER
                field.startsWith("T") -> field.drop(1).toLongOrNull()?.let { note = it }
                field.startsWith("G") -> field.drop(1).toLongOrNull()?.let { gap = it }
            }
        }

        val stars = parts[0].split("-")
            .mapNotNull { resolve(it, catalog) }
            .mapNotNull { id -> catalog.firstOrNull { it.id == id } }
        if (stars.isEmpty()) return null

        return Composition(stars.map { SequenceNode(it, note, gap) }, mode)
    }

    /** Resolve a star code to a catalog id, trying the map then the 3-letter fallback. */
    private fun resolve(code: String, catalog: List<Star>): String? =
        CODE_TO_ID[code] ?: catalog.firstOrNull { it.id.take(3).uppercase() == code }?.id
}
