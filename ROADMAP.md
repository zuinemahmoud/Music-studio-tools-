# Roadmap — Melody Lab Studio

## Completed (V2.3.0)
- [x] Expanded music theory (scales, extended chords, inversions, genre progressions), `HarmonicCoherenceReport` + `Fix Key`, and lock-preserving `CompositionVariantGenerator`
- [x] `SynthPresetLibrary` (16 procedural presets) & upgraded stereo DSP (`PULSE`, SplitMix64 `NOISE`, Chamberlin SVF `LP`/`HP`/`BP` + resonance, ADSR, unison/detune, LFO, soft limiter, `renderStepStereoFloats`)
- [x] Expanded `SequencerEngine` from 6 to **12** groove presets
- [x] True **16-bit & 24-bit** stereo WAV export, `exportArrangementWav(...)` (up to 64 bars), and per-track `exportTrackStems(...)` with SHA-256
- [x] 7-mode `AiRoutingMode` with latency-aware `BEST_AVAILABLE`, custom provider `discoverModels()` & `maxTokens` clamping, and pure-Kotlin Moshi `GeminiDirectClient` (zero Firebase dependency)
- [x] Official Freesound API v2 pure-Kotlin Moshi client (`FreesoundCatalogClient`) with license filters, provenance/attribution badges, and 8 MB private preview cache
- [x] **51/51** JVM & Robolectric tests passing + verified V2-signed debug APK (`versionName = "2.3.0"`, `versionCode = 5`, `27M`)

## Completed (V2.2.2)
- [x] Fix GitHub Actions Robolectric failure (`JDK 17` → `JDK 21` for API 36 / Robolectric 4.16.1) + dynamic artifact naming + APK signature & ABI verification + `-UNVALIDATED` diagnostic upload
- [x] Real continuous Attack/Release sidechain envelope (`5ms`/`120ms`) with Kick Mute/Solo/Probability checks & true linear + dB `GR` readout
- [x] Thread-safe `dspLock` + `sessionEpoch` DSP buffer ownership, reusable scratch buffers, clamped reverb feedback, guaranteed `AudioTrack` release
- [x] Persistent Sample Library (Room v3 `MIGRATION_2_3` + SAF persistent URIs, waveform preview, non-destructive trim, preview playback, BPM/key, tags, favorites, search)
- [x] Direct Audio-to-MIDI `.mid` export from detected monophonic notes
- [x] Logged JSON deserialization resilience in `StudioRepository`
- [x] V2.2 DSP low-pass filter, stereo reverb/chorus, per-track pan slider, cover background photo compositing, 5 distinct cover styles, Saved Covers gallery

## Next Milestones (V3.0 Candidates)
- [ ] Pin official Hugging Face SHA-256 digests per quantized GGUF release
- [ ] Integrate CMake / NDK `llama.cpp` ARM64 JNI runtime for true offline local LLM inference
- [ ] Add optional ONNX/TFLite polyphonic Audio-to-MIDI model (e.g., Basic Pitch)
- [ ] Evaluate Android-bundled MP3/FLAC native encoders (currently **Non intégré**)
- [ ] Live-test Freesound API v2 search/download and Direct Gemini REST calls on device with user-supplied API keys
- [ ] Integrate imported SAF / cached Freesound samples directly as playable drum sampler pads inside Sequencer V2
- [ ] Add per-track 3-band EQ and export WAV/live playback parity benchmark tests
