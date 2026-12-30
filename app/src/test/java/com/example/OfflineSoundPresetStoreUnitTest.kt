package com.example

import com.example.domain.model.FilterType
import com.example.domain.model.MixSettings
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.SynthPreset
import com.example.domain.music.OfflineSoundPresetStore
import com.example.domain.music.SoundPresetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OfflineSoundPresetStoreUnitTest {

    private fun tempFile(name: String): File {
        val f = File.createTempFile(name, ".json")
        f.delete()
        f.deleteOnExit()
        return f
    }

    @Test
    fun factoryPresetsLoadedAndCannotBeDeleted() {
        val store = OfflineSoundPresetStore(tempFile("factory_test"))
        assertTrue(store.presets.value.size >= 5)
        assertTrue(store.presets.value.any { it.kind == SoundPresetKind.DSP_FX })
        assertTrue(store.presets.value.any { it.kind == SoundPresetKind.COMBINED })

        val factoryId = store.presets.value.first { it.isFactory }.id
        assertFalse(store.delete(factoryId))
    }

    @Test
    fun savePersistAndReloadCustomCombinedPreset() {
        val file = tempFile("persist_test")
        val store1 = OfflineSoundPresetStore(file)
        val synth = SynthPreset(
            id = "s1",
            name = "Acid Bite",
            waveform = OscillatorWaveform.SAW,
            attackMs = 12,
            decayMs = 180,
            sustain = 0.55f,
            releaseMs = 210,
            filterCutoffHz = 1400f,
            resonance = 0.62f,
            filterType = FilterType.LOW_PASS,
        )
        val mix = MixSettings(
            stereoWidth = 0.92f,
            reverbMix = 0.33f,
            delayMix = 0.28f,
            delayFeedback = 0.44f,
            delayDivision = "1/8D",
            masterEqLowDb = 2.5f,
            masterEqMidDb = -1.0f,
            masterEqHighDb = 3.0f,
        )

        val saved = store1.saveOrDuplicate(
            name = "Acid Dub Live",
            category = "Bass",
            kind = SoundPresetKind.COMBINED,
            description = "Saved offline test",
            synthPreset = synth,
            mixSettings = mix,
            masterGain = 0.96f,
            targetLufs = -10.5f,
        )
        store1.toggleFavorite(saved.id)

        val store2 = OfflineSoundPresetStore(file)
        val reloaded = store2.presets.value.firstOrNull { it.id == saved.id }
        assertNotNull(reloaded)
        assertEquals("Acid Dub Live", reloaded?.name)
        assertEquals("1/8D", reloaded?.mixSettings?.delayDivision)
        assertEquals(2.5f, reloaded?.mixSettings?.masterEqLowDb ?: 0f, 0.01f)
        assertEquals(1400f, reloaded?.synthPreset?.filterCutoffHz ?: 0f, 0.1f)
        assertTrue(saved.id in store2.favoriteIds.value)

        // Delete custom preset
        assertTrue(store2.delete(saved.id))
        assertFalse(store2.presets.value.any { it.id == saved.id })
    }

    @Test
    fun shareTextAndJsonImportRoundTripAndSanitizeValues() {
        val storeA = OfflineSoundPresetStore(tempFile("share_a"))
        val saved = storeA.saveOrDuplicate(
            name = "Wide Space Chain",
            category = "Space FX",
            kind = SoundPresetKind.DSP_FX,
            description = "Ping pong echo",
            synthPreset = null,
            mixSettings = MixSettings(
                stereoWidth = 1.9f, // out of range -> clamped to 1.2
                delayMix = 0.95f,   // clamped to 0.75
                delayDivision = "invalid", // fallback to 1/8D
                masterEqLowDb = 30f, // clamped to 12f
            ),
            masterGain = 2.5f, // clamped to 1.5f
            targetLufs = -3f,  // clamped to -7f
        )

        val shareText = storeA.formatShareText(saved)
        assertTrue(shareText.contains("Melody Lab Studio — Sound Preset"))
        assertTrue(shareText.contains("Wide Space Chain"))

        val storeB = OfflineSoundPresetStore(tempFile("share_b"))
        val result = storeB.importFromJsonOrShareText(shareText)
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull())

        val imported = storeB.presets.value.firstOrNull { it.name == "Wide Space Chain" }
        assertNotNull(imported)
        assertEquals(1.2f, imported?.mixSettings?.stereoWidth ?: 0f, 0.01f)
        assertEquals(0.75f, imported?.mixSettings?.delayMix ?: 0f, 0.01f)
        assertEquals("1/8D", imported?.mixSettings?.delayDivision)
        assertEquals(12f, imported?.mixSettings?.masterEqLowDb ?: 0f, 0.01f)
        assertEquals(1.5f, imported?.masterGain ?: 0f, 0.01f)
        assertEquals(-7f, imported?.targetLufs ?: 0f, 0.01f)

        // Duplicate import should be safely ignored
        val dupResult = storeB.importFromJsonOrShareText(shareText)
        assertEquals(0, dupResult.getOrNull())
    }

    @Test
    fun legacySynthPresetCatalogImportsCleanly() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "userPresets": [
                {
                  "id": "user_legacy1",
                  "name": "Legacy Pluck",
                  "waveform": "SQUARE",
                  "attackMs": 8,
                  "decayMs": 140,
                  "sustain": 0.3,
                  "releaseMs": 120,
                  "filterCutoffHz": 2200,
                  "resonance": 0.25
                }
              ],
              "favoriteIds": []
            }
        """.trimIndent()
        val store = OfflineSoundPresetStore(tempFile("legacy_import"))
        val res = store.importFromJsonOrShareText(legacyJson)
        assertTrue(res.isSuccess)
        assertEquals(1, res.getOrNull())
        val imported = store.presets.value.firstOrNull { it.name == "Legacy Pluck" }
        assertNotNull(imported)
        assertEquals(SoundPresetKind.SYNTH, imported?.kind)
    }
}
