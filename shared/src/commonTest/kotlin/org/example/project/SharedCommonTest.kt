package org.example.project

import org.example.project.model.StarCatalog
import org.example.project.sonification.Composition
import org.example.project.sonification.CompositionCodec
import org.example.project.sonification.ConstellationComposer
import org.example.project.sonification.PlayMode
import org.example.project.sonification.SequenceNode
import org.example.project.sonification.SonificationEngine
import org.example.project.sonification.WaveformRenderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedCommonTest {
    @Test
    fun basicTest() {
        assertTrue(true)
    }

    private val sun = StarCatalog.findById("sun")!!
    private val vega = StarCatalog.findById("vega")!!

    @Test
    fun sequenceConcatenatesNotesAndRests() {
        val rate = 44_100
        val nodes = listOf(
            SequenceNode(sun, durationMs = 800, restMs = 200),
            SequenceNode(vega, durationMs = 800, restMs = 200),
        )
        val samples = WaveformRenderer.renderSequence(nodes, rate)

        // Each node = 0.8s note + 0.2s rest = 1.0s = 44_100 samples.
        val perNode = (800 * rate / 1000) + (200 * rate / 1000)
        assertEquals(perNode * 2, samples.size)
    }

    @Test
    fun emptySequenceIsSilent() {
        assertEquals(0, WaveformRenderer.renderSequence(emptyList()).size)
        assertEquals(0, WaveformRenderer.renderComposition(Composition(emptyList())).size)
    }

    @Test
    fun layerModeOverlapsIntoChord() {
        val comp = Composition(
            nodes = listOf(SequenceNode(sun), SequenceNode(vega)),
            mode = PlayMode.LAYER
        )
        val layered = WaveformRenderer.renderComposition(comp)
        assertTrue(layered.isNotEmpty())

        // Layering overlaps the voices, so the chord is shorter than the same
        // two notes rendered at full length and played one after another.
        val concatenated = listOf(sun, vega)
            .map { WaveformRenderer.render(SonificationEngine.parameterize(it)).size }
            .sum()
        assertTrue(layered.size < concatenated)
    }

    @Test
    fun restGapAddsSilentSamples() {
        val withGap = WaveformRenderer.renderSequence(listOf(SequenceNode(sun, 600, 300)))
        val noGap = WaveformRenderer.renderSequence(listOf(SequenceNode(sun, 600, 0)))
        assertEquals(300 * 44_100 / 1000, withGap.size - noGap.size)
    }

    @Test
    fun constellationComposerOrdersByTemperature() {
        val orion = ConstellationComposer.starsFor("Orion")
        assertTrue(orion.isNotEmpty())
        // Sorted coolest -> hottest, so each step is non-decreasing.
        val temps = orion.map { it.temperatureK }
        assertEquals(temps.sorted(), temps)
        // Orion in the catalog: Betelgeuse (coolest) first, Bellatrix (hottest) last.
        assertEquals("betelgeuse", orion.first().id)
        assertEquals("bellatrix", orion.last().id)
    }

    @Test
    fun codecEncodesExpectedFormat() {
        val comp = Composition(
            nodes = listOf(SequenceNode(sun, 800, 200), SequenceNode(vega, 800, 200)),
            mode = PlayMode.SEQUENCE
        )
        assertEquals("SOS://SUN-VEG/T800/G200/SEQ", CompositionCodec.encode(comp))
    }

    @Test
    fun codecRoundTripsStarsOrderTempoAndMode() {
        val orion = ConstellationComposer.compose("Orion", mode = PlayMode.LAYER, durationMs = 600, restMs = 100)
        val decoded = CompositionCodec.decode(CompositionCodec.encode(orion))!!

        assertEquals(orion.mode, decoded.mode)
        assertEquals(orion.nodes.map { it.star.id }, decoded.nodes.map { it.star.id })
        assertEquals(600L, decoded.nodes.first().durationMs)
        assertEquals(100L, decoded.nodes.first().restMs)
    }

    @Test
    fun codecRejectsGarbageButToleratesWhitespace() {
        assertNull(CompositionCodec.decode("not a code"))
        assertNull(CompositionCodec.decode("SOS://ZZZ/T800/G200/SEQ"))  // no known stars
        val ok = CompositionCodec.decode("  SOS://SIR-VEG/T800/G200/SEQ  ")
        assertEquals(listOf("sirius", "vega"), ok!!.nodes.map { it.star.id })
    }

    @Test
    fun compositionTotalMsForSequence() {
        val comp = Composition(
            nodes = listOf(SequenceNode(sun, 800, 200), SequenceNode(vega, 600, 100)),
            mode = PlayMode.SEQUENCE
        )
        assertEquals(1700L, comp.totalMs)
        assertEquals(0L, comp.startOffsetMs(0))
        assertEquals(1000L, comp.startOffsetMs(1))
    }
}
