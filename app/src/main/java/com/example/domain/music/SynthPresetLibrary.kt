package com.example.domain.music

import com.example.domain.model.FilterType
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.SynthPreset

/**
 * 16 lightweight procedural synth instrument presets covering classic studio families.
 * Every parameter (waveform, filter type/cutoff/resonance, ADSR, detune, LFO, unison)
 * is genuinely applied by [com.example.domain.audio.DspAudioEngine].
 */
object SynthPresetLibrary {

    val allPresets: List<SynthPreset> = listOf(
        SynthPreset("inst_piano", "Grand Piano (Synth)", OscillatorWaveform.TRIANGLE, 8, 420, 0.32f, 520, 2900f, 0.14f, 4f, 0f, 0f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_epiano", "Electric Piano", OscillatorWaveform.SINE, 12, 520, 0.45f, 460, 2100f, 0.18f, 3f, 3.2f, 0.18f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_bass", "Deep Analog Bass", OscillatorWaveform.SAW, 6, 180, 0.56f, 120, 560f, 0.42f, 6f, 0f, 0f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_sub", "Pure Sub Bass", OscillatorWaveform.SINE, 10, 140, 0.88f, 140, 220f, 0.08f, 0f, 0f, 0f, FilterType.LOW_PASS, 1),
        SynthPreset("inst_pluck", "Velvet Pluck", OscillatorWaveform.PULSE, 4, 150, 0.12f, 160, 3200f, 0.32f, 5f, 0f, 0f, FilterType.LOW_PASS, 1),
        SynthPreset("inst_lead", "Detuned Saw Lead", OscillatorWaveform.SAW, 14, 240, 0.68f, 260, 3800f, 0.28f, 14f, 4.8f, 0.14f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_pad", "Warm Tape Pad", OscillatorWaveform.SAW, 360, 620, 0.78f, 880, 1150f, 0.16f, 12f, 0.6f, 0.22f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_strings", "Cinema Strings", OscillatorWaveform.SAW, 280, 480, 0.82f, 700, 2400f, 0.18f, 16f, 5.2f, 0.12f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_bell", "Glass Bell", OscillatorWaveform.SINE, 3, 620, 0.18f, 680, 5200f, 0.22f, 7f, 0f, 0f, FilterType.BAND_PASS, 1),
        SynthPreset("inst_keys", "Lo-Fi Soft Keys", OscillatorWaveform.TRIANGLE, 18, 300, 0.48f, 320, 1550f, 0.16f, 9f, 2.4f, 0.15f, FilterType.LOW_PASS, 1),
        SynthPreset("inst_organ", "Classic Organ", OscillatorWaveform.SQUARE, 6, 80, 0.90f, 90, 2600f, 0.14f, 5f, 5.8f, 0.12f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_mallet", "Marimba Mallet", OscillatorWaveform.TRIANGLE, 2, 140, 0.08f, 130, 2800f, 0.24f, 2f, 0f, 0f, FilterType.BAND_PASS, 1),
        SynthPreset("inst_brass", "Synth Brass", OscillatorWaveform.SAW, 55, 220, 0.72f, 240, 2200f, 0.34f, 10f, 0f, 0f, FilterType.LOW_PASS, 2),
        SynthPreset("inst_arp", "Crisp Pulse Arp", OscillatorWaveform.PULSE, 4, 120, 0.22f, 110, 3400f, 0.36f, 4f, 0f, 0f, FilterType.HIGH_PASS, 1),
        SynthPreset("inst_texture", "Air Texture", OscillatorWaveform.NOISE, 340, 500, 0.52f, 720, 1800f, 0.38f, 0f, 0.4f, 0.35f, FilterType.BAND_PASS, 1),
        SynthPreset("inst_fx", "Noise Riser FX", OscillatorWaveform.NOISE, 220, 420, 0.48f, 650, 3600f, 0.42f, 0f, 1.5f, 0.40f, FilterType.HIGH_PASS, 1),
    )
}
