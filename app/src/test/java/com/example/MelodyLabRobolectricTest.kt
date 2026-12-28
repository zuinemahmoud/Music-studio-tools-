package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.MelodyLabDatabase
import com.example.data.db.StudioRepository
import com.example.data.preferences.StudioPreferences
import com.example.domain.audio.AudioAndMidiExporter
import com.example.domain.audio.DspAudioEngine
import com.example.domain.model.AiMemoryPreference
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MelodyLabRobolectricTest {
    private lateinit var context: Context
    private lateinit var db: MelodyLabDatabase
    private lateinit var repo: StudioRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MelodyLabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = StudioRepository(db.dao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name matches Melody Lab Studio`() {
        assertEquals("Melody Lab Studio", context.getString(R.string.app_name))
    }

    @Test
    fun `room saves and restores project snapshots offline`() = runBlocking {
        val project = AlgorithmicMusicEngine.buildDefaultProject(seed = 42L)
        repo.saveProject(project)
        repo.saveSnapshot(project, "Initial v1", "Baseline", "Offline Engine")

        val storedProjects = repo.projectsFlow.first()
        assertEquals(1, storedProjects.size)
        assertEquals("Midnight Electronic Journey", storedProjects.first().title)

        val snaps = repo.observeSnapshots(project.id).first()
        assertEquals(1, snaps.size)
        assertEquals("Initial v1", snaps.first().label)
    }

    @Test
    fun `ai memory supports local add and delete`() = runBlocking {
        val pref = AiMemoryPreference("mem_test", "Tempo", "Favorite BPM", "124")
        repo.upsertMemory(pref)
        assertEquals(1, repo.memoriesFlow.first().size)
        repo.deleteMemory("mem_test")
        assertTrue(repo.memoriesFlow.first().isEmpty())
    }

    @Test
    fun `datastore persists theme mode and accent palette`() = runBlocking {
        val prefs = StudioPreferences(context)
        prefs.setThemeMode(ThemeMode.LIGHT)
        prefs.setAccentPalette(AccentPalette.AMBER)
        val loaded = prefs.prefsFlow.first()
        assertEquals(ThemeMode.LIGHT, loaded.themeMode)
        assertEquals(AccentPalette.AMBER, loaded.accentPalette)
    }

    @Test
    fun `midi and wav exporters write valid files inside private storage`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val midi = AudioAndMidiExporter.exportMidi(context, project)
        val engine = DspAudioEngine()
        val wav = AudioAndMidiExporter.exportWavLoop(context, project, engine, loops = 1)
        assertTrue(midi.sizeBytes > 64L)
        assertTrue(wav.sizeBytes > 1000L)
        assertEquals(64, midi.sha256.length)
        assertEquals(64, wav.sha256.length)
    }

    @Test
    fun `room v2 persists lyrics cover designs and custom api provider metadata`() = runBlocking {
        val lyrics = com.example.domain.creative.LyricsGenerator.generate(
            projectId = "proj_v2",
            title = "Neon Echo",
            language = "English",
            topic = "midnight rain",
            emotion = "Hypnotic",
            genre = "Deep House",
            rhymeScheme = "AABB",
            bpm = 124,
            complexity = "Balanced",
            seed = 99L,
        )
        repo.saveLyrics(lyrics)
        assertEquals(1, repo.lyricsFlow.first().size)

        val cover = com.example.domain.model.CoverDesign(
            id = "cov_v2",
            projectId = "proj_v2",
            title = "Neon Echo",
            subtitle = "124 BPM",
            artist = "Melody Lab",
            album = "V2",
        )
        repo.saveCover(cover)
        assertEquals(1, repo.coversFlow.first().size)

        val provider = com.example.domain.model.CustomAiProvider(
            id = "prov_v2",
            name = "TestEndpoint",
            baseUrl = "https://example.test",
            modelId = "llama-test",
            hasApiKeyStored = true,
        )
        repo.saveProvider(provider)
        assertEquals("TestEndpoint", repo.providersFlow.first().first().name)
    }

    @Test
    fun `svg cover exporter writes valid svg file to app storage`() {
        val cover = com.example.domain.model.CoverDesign(
            id = "cov_exp",
            projectId = "proj_1",
            title = "Midnight Waves",
            subtitle = "Deep House",
            artist = "Melody Lab",
            album = "Session 02",
        )
        val artifact = com.example.domain.creative.SvgCoverGenerator.exportSvgFile(context, cover)
        assertTrue(artifact.fileName.endsWith(".svg"))
        assertTrue(artifact.sizeBytes > 200L)
        assertEquals(64, artifact.sha256.length)
    }

    @Test
    fun `room persists v2_1 pattern chain arrangement and loop fields`() = runBlocking {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val updated = base.copy(
            sequencerStepCount = 64,
            patternChainEnabled = true,
            patternChainRepeats = 3,
            arrangementPlaybackEnabled = true,
            loopStartStep = 16,
            loopEndStep = 48,
            masterGain = 1.15f,
        )
        repo.saveProject(updated)
        val loaded = repo.projectsFlow.first().first()
        assertEquals(64, loaded.sequencerStepCount)
        assertTrue(loaded.patternChainEnabled)
        assertEquals(3, loaded.patternChainRepeats)
        assertTrue(loaded.arrangementPlaybackEnabled)
        assertEquals(16, loaded.loopStartStep)
        assertEquals(48, loaded.loopEndStep)
        assertEquals(1.15f, loaded.masterGain, 0.001f)
    }

    @Test
    fun `local model manager refuses activation when native llama runtime is not bundled`() {
        val mgr = com.example.domain.ai.LocalModelManager(context)
        val firstId = mgr.models.value.first().spec.id
        val (ok, msg) = mgr.activateModel(firstId)
        assertTrue("Activation must be refused when llama.cpp runtime is absent", !ok)
        assertTrue("Message must explain missing runtime: $msg", msg.contains("llama.cpp", ignoreCase = true))
    }

    @Test
    fun `room v3 persists sample library metadata trim tags and favorites`() = runBlocking {
        val sample = com.example.domain.model.AudioSampleItem(
            id = "content://test/sample1.wav",
            name = "Deep Kick Loop.wav",
            uriString = "content://test/sample1.wav",
            mimeType = "audio/wav",
            sizeBytes = 240_000L,
            durationMs = 4000L,
            bpm = 124,
            musicalKey = "F# Minor",
            tags = listOf("house", "loop"),
            isFavorite = true,
            trimStartFraction = 0.1f,
            trimEndFraction = 0.85f,
            waveformPeaks = listOf(0.2f, 0.8f, 0.5f, 0.9f),
        )
        repo.saveSample(sample)
        val loaded = repo.samplesFlow.first()
        assertEquals(1, loaded.size)
        assertEquals("Deep Kick Loop.wav", loaded.first().name)
        assertEquals(124, loaded.first().bpm)
        assertTrue(loaded.first().isFavorite)
        assertEquals(0.1f, loaded.first().trimStartFraction, 0.001f)
        assertEquals(listOf("house", "loop"), loaded.first().tags)

        repo.deleteSample(sample.id)
        assertTrue(repo.samplesFlow.first().isEmpty())
    }

    @Test
    fun `transcribed audio to midi exports valid file with sha256`() {
        val notes = listOf(
            com.example.domain.model.TranscribedMidiNote(69, 0, 2, 0.9f, 440.0),
            com.example.domain.model.TranscribedMidiNote(76, 2, 2, 0.82f, 659.25),
        )
        val artifact = AudioAndMidiExporter.exportTranscribedNotesMidi(context, notes, 124, "Vocal Take")
        assertTrue(artifact.fileName.endsWith(".mid"))
        assertTrue(artifact.sizeBytes > 40L)
        assertEquals(64, artifact.sha256.length)
    }

    @Test
    fun `wav 24bit export writes genuine 24-bit pcm header and larger payload than 16bit`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val engine = com.example.domain.audio.DspAudioEngine()
        val wav16 = AudioAndMidiExporter.exportWavLoop(context, project, engine, loops = 1, bitsPerSample = 16)
        val wav24 = AudioAndMidiExporter.exportWavLoop(context, project, engine, loops = 1, bitsPerSample = 24)

        val bytes24 = java.io.File(wav24.absolutePath).readBytes()
        val bitsField = (bytes24[34].toInt() and 0xFF) or ((bytes24[35].toInt() and 0xFF) shl 8)
        assertEquals("WAV header bitsPerSample must be 24", 24, bitsField)
        assertEquals("RIFF", String(bytes24.copyOfRange(0, 4)))
        assertTrue("24-bit PCM payload must be ~1.5x larger than 16-bit (${wav24.sizeBytes} vs ${wav16.sizeBytes})", wav24.sizeBytes > wav16.sizeBytes * 1.4)
    }

    @Test
    fun `arrangement wav and track stems export real playable files`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val shortProj = base.copy(
            arrangement = listOf(
                com.example.domain.model.ArrangementSection("sec_intro", com.example.domain.model.SectionType.INTRO, "Intro", 2, 0.5f, listOf(com.example.domain.model.TrackType.DRUMS)),
                com.example.domain.model.ArrangementSection("sec_drop", com.example.domain.model.SectionType.DROP, "Drop", 2, 1.0f, listOf(com.example.domain.model.TrackType.DRUMS, com.example.domain.model.TrackType.MAIN_BASS)),
            )
        )
        val engine = com.example.domain.audio.DspAudioEngine()
        val arr = AudioAndMidiExporter.exportArrangementWav(context, shortProj, engine, bitsPerSample = 16, maxBars = 4)
        assertTrue(arr.fileName.endsWith(".wav"))
        assertTrue(arr.sizeBytes > 10_000L)

        val stems = AudioAndMidiExporter.exportTrackStems(context, shortProj, engine, bitsPerSample = 16)
        assertTrue("Expected at least 2 unmuted track stems", stems.size >= 2)
        stems.forEach { stem ->
            assertTrue(stem.fileName.contains("_stem_"))
            assertTrue(stem.sizeBytes > 10_000L)
            assertEquals(64, stem.sha256.length)
        }
    }

    @Test
    fun `flac and compressed audio exporters produce valid containers without corrupt headers`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val engine = com.example.domain.audio.DspAudioEngine()

        val flac = AudioAndMidiExporter.exportFlac(context, project, engine, loops = 1, bitDepth = 24)
        assertTrue(flac.fileName.endsWith(".flac"))
        val flacBytes = java.io.File(flac.absolutePath).readBytes()
        assertEquals("fLaC", String(flacBytes.copyOfRange(0, 4)))
        assertEquals(64, flac.sha256.length)

        val compressed = AudioAndMidiExporter.exportCompressedAudio(context, project, engine, loops = 1)
        val outBytes = java.io.File(compressed.absolutePath).readBytes()
        assertTrue(compressed.sizeBytes > 1000L)
        // On JVM Robolectric without hardware MediaCodec AAC, fallback must be a clean RIFF WAV file, never headerless PCM inside .m4a
        if (compressed.fileName.endsWith(".wav")) {
            assertEquals("RIFF", String(outBytes.copyOfRange(0, 4)))
        } else {
            assertTrue(compressed.fileName.endsWith(".m4a"))
        }
    }

    @Test
    fun `exportStemsZip bundles stereo wav stems midi and manifest into valid zip archive`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val engine = DspAudioEngine()
        val artifact = AudioAndMidiExporter.exportStemsZip(context, project, engine, bitsPerSample = 16)
        assertTrue(artifact.fileName.endsWith(".zip"))
        assertTrue(artifact.sizeBytes > 10_000L)
        assertEquals(64, artifact.sha256.length)

        val zipFile = java.util.zip.ZipFile(java.io.File(artifact.absolutePath))
        zipFile.use { zf ->
            val names = zf.entries().asSequence().map { it.name }.toList()
            assertTrue("ZIP must contain README_bundle.txt: $names", "README_bundle.txt" in names)
            assertTrue("ZIP must contain at least one stems/*.wav entry: $names", names.any { it.startsWith("stems/") && it.endsWith(".wav") })
            assertTrue("ZIP must contain a .mid entry: $names", names.any { it.endsWith(".mid") })
        }
    }

    @Test
    fun `audio focus bridge ducks smoothly on transient notification and pauses on full loss`() {
        var pauseCount = 0
        val duckEvents = mutableListOf<Boolean>()
        val bridge = com.example.domain.audio.AudioFocusBridge(
            context = context,
            onPauseRequested = { pauseCount += 1 },
            onDuckChange = { ducked -> duckEvents += ducked },
        )
        bridge.handleFocusChangeForTest(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertEquals(0, pauseCount)
        assertEquals(listOf(true), duckEvents)

        bridge.handleFocusChangeForTest(android.media.AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(0, pauseCount)
        assertEquals(listOf(true, false), duckEvents)

        bridge.handleFocusChangeForTest(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(1, pauseCount)
        bridge.abandonFocusAndUnregister()
    }
}
