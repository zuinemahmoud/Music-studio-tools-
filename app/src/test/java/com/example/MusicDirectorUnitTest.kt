package com.example

import com.example.domain.ai.BriefParser
import com.example.domain.ai.LocalModelCatalog
import com.example.domain.ai.MusicDirectorCommand
import com.example.domain.ai.PlanSchemaValidator
import com.example.domain.audio.AudioAndMidiExporter
import com.example.domain.model.LocalLlmModelSpec
import com.example.domain.model.MusicProjectPlan
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.music.MusicTheory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MusicDirectorUnitTest {
    private val validator = PlanSchemaValidator()

    @Test
    fun `brief parser extracts deep house 124 bpm f sharp minor accurately`() {
        val brief = "Crée-moi un morceau Deep House hypnotique à 124 BPM, en F# minor, avec une basse profonde et des percussions organiques."
        val plan = BriefParser.parseToPlan(brief)
        assertEquals("Deep House", plan.genre)
        assertEquals(124, plan.bpm)
        assertEquals("F#", plan.key)
        assertEquals("MINOR", plan.scale)
        assertTrue(plan.chordProgression.isNotEmpty())
        assertTrue(plan.drumPatternKick.contains(0))
    }

    @Test
    fun `schema validator accepts valid plan and compiles safe commands`() {
        val plan = BriefParser.parseToPlan("Deep House 124 BPM F# minor")
        val json = validator.serializePlan(plan)
        val report = validator.validateJson(json, "UnitTest")
        assertTrue(report.isValid)
        assertNotNull(report.sanitizedPlan)
        assertTrue(report.errors.isEmpty())
        val commands = MusicDirectorCommand.compileFromValidatedPlan(report.sanitizedPlan!!)
        assertEquals(10, commands.size)
    }

    @Test
    fun `schema validator blocks arbitrary code injection payloads`() {
        val maliciousJson = """
            {
              "schemaVersion": 1,
              "title": "eval(Runtime.getRuntime().exec('rm -rf /'))",
              "genre": "Techno",
              "bpm": 130,
              "key": "C",
              "scale": "MINOR",
              "chordProgression": ["Cm7"],
              "activeTracks": ["DRUMS"],
              "drumPatternKick": [0,4,8,12],
              "drumPatternSnare": [4,12],
              "drumPatternHiHat": [2,6,10,14],
              "arrangementOrder": ["INTRO"]
            }
        """.trimIndent()
        val report = validator.validateJson(maliciousJson, "UntrustedLLM")
        assertFalse(report.isValid)
        assertNull(report.sanitizedPlan)
        assertTrue(report.errors.any { it.contains("unsafe", ignoreCase = true) })
    }

    @Test
    fun `schema validator clamps out of range bpm and filters invalid drum steps`() {
        val raw = MusicProjectPlan(
            title = "Extreme Tempo Test",
            genre = "Techno",
            bpm = 999,
            key = "A",
            scale = "MINOR",
            chordProgression = listOf("Am7", "INVALID@@@", "Fmaj7"),
            activeTracks = listOf("DRUMS", "FAKE_TRACK"),
            drumPatternKick = listOf(-1, 0, 4, 8, 12, 99),
            drumPatternSnare = listOf(4, 12),
            drumPatternHiHat = listOf(2, 6, 10, 14),
            arrangementOrder = listOf("INTRO", "DROP", "UNKNOWN_SEC"),
            allowedCommands = listOf("SET_TEMPO", "RUN_SHELL"),
        )
        val report = validator.validatePlanObject(raw, "ConstraintTest")
        assertTrue(report.isValid)
        val safe = report.sanitizedPlan!!
        assertEquals(200, safe.bpm)
        assertEquals(listOf(0, 4, 8, 12), safe.drumPatternKick)
        assertEquals(listOf("Am7", "Fmaj7"), safe.chordProgression)
        assertEquals(listOf("SET_TEMPO"), safe.allowedCommands)
        assertTrue(report.warnings.isNotEmpty())
    }

    @Test
    fun `random seed produces identical deterministic music projects`() {
        val plan = BriefParser.parseToPlan("Synthwave 108 BPM A minor")
        val p1 = AlgorithmicMusicEngine.materializeFromPlan(plan, "test", seed = 777123L, randomnessPercent = 65)
        val p2 = AlgorithmicMusicEngine.materializeFromPlan(plan, "test", seed = 777123L, randomnessPercent = 65)
        val p3 = AlgorithmicMusicEngine.materializeFromPlan(plan, "test", seed = 999999L, randomnessPercent = 65)
        assertEquals(p1.tracks.first { it.type == TrackType.MAIN_MELODY }.notes, p2.tracks.first { it.type == TrackType.MAIN_MELODY }.notes)
        assertNotEquals(p1.tracks.first { it.type == TrackType.MAIN_MELODY }.notes, p3.tracks.first { it.type == TrackType.MAIN_MELODY }.notes)
    }

    @Test
    fun `locked elements remain unchanged during regeneration`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject(seed = 100L)
        val plan = BriefParser.parseToPlan("Techno 132 BPM G minor")
        val updated = AlgorithmicMusicEngine.materializeFromPlan(
            plan = plan,
            promptBrief = "Techno",
            seed = 202L,
            randomnessPercent = 80,
            existingProject = base,
            lockedElements = setOf("CHORDS", "MAIN_BASS"),
        )
        assertEquals(base.chords, updated.chords)
        assertEquals(
            base.tracks.first { it.type == TrackType.MAIN_BASS }.notes,
            updated.tracks.first { it.type == TrackType.MAIN_BASS }.notes,
        )
    }

    @Test
    fun `local model catalog strictly enforces 1 gb hard cap and 900 mb priority target`() {
        val models = LocalModelCatalog.downloadableModels()
        assertTrue(models.isNotEmpty())
        models.forEach { m ->
            assertTrue("Model ${m.id} exceeds 1 GB hard cap", m.sizeBytes <= LocalLlmModelSpec.MAX_PACKAGE_BYTES)
            assertTrue("Model ${m.id} exceeds 900 MB priority target", m.sizeBytes <= LocalLlmModelSpec.TARGET_PACKAGE_BYTES)
        }
        assertFalse(LocalModelCatalog.isPackageAllowed(1_000_000_001L))
        assertTrue(LocalModelCatalog.isPackageAllowed(900_000_000L))
    }

    @Test
    fun `midi exporter produces valid standard midi header`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val midi = AudioAndMidiExporter.buildMidiBytes(project)
        assertTrue(midi.size > 64)
        val header = String(midi.copyOfRange(0, 4))
        assertEquals("MThd", header)
    }

    @Test
    fun `sha256 verification produces deterministic 64 char hex`() {
        val tmp = File.createTempFile("melodylab_hash", ".bin")
        try {
            tmp.writeText("melody-lab-studio-integrity-test")
            val hash = com.example.domain.ai.LocalModelManager.computeSha256(tmp)
            assertEquals(64, hash.length)
            assertEquals(hash, AudioAndMidiExporter.sha256Hex("melody-lab-studio-integrity-test".toByteArray()))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `music theory midi to frequency A4 is 440 hz`() {
        assertEquals(440.0, MusicTheory.midiToFrequency(69), 0.001)
    }
}
