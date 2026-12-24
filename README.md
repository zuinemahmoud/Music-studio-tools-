# Melody Lab Studio V2.3.0 (Android)

Offline-first autonomous AI-assisted music studio built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room (v3)**, **DataStore**, **OkHttp**, **Moshi**, and optional **Firebase AI Logic (Gemini)** or **Direct Gemini REST API**.

- **Version**: `2.3.0` (`versionCode = 5`)
- **Application ID**: `com.aistudio.melodylab.krqmtx` (`namespace = "com.example"`)
- **SDK**: `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`
- **Verified Unit & Robolectric Tests**: **51/51** passed (`0` skipped, `0` failed, `0` errors)
- **Debug APK Artifact**: `app/build/outputs/apk/debug/app-debug.apk` (**27M**, ABIs `arm64-v8a, armeabi-v7a, x86, x86_64`)
- **APK SHA-256**: `ddbd195ffc1f026bf390a8cc5e499d844fc0f9cccf21fffb2a257da8e78473e8`
- **V2 Debug Certificate**: `CN=Android Debug, O=Android, C=US` (SHA-256: `7ce4d0b40cec9c23d409cc57c0cf946a4fb34cb2ad360dfa6c408000647d4851`, SHA-1: `e8c488a2852cde35c0b2cb5cc25cb14198d428bb`)

## Honest Feature Status Matrix (V2.3.0)

| Module / Feature | Status | Details |
| --- | --- | --- |
| Build, Robolectric & Signed Debug APK | **Terminé et testé** | `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon` passed (**51/51** tests: `ExampleUnitTest` 1, `ExampleRobolectricTest` 1, `MelodyLabRobolectricTest` 13, `MelodyLabV2UnitTest` 26, `MusicDirectorUnitTest` 10). CI workflow uses **JDK 21** and dynamic artifact naming. |
| Music Theory, Harmonic Coherence & Variants | **Terminé et testé** | Expanded scales (`MELODIC_MINOR`, `LYDIAN`, `MIXOLYDIAN`, `LOCRIAN`, `PENTATONIC_MAJOR`, `BLUES`), extended chords (`dim7`, `aug`, `aug7`, `maj9`, `m9`, `add9`, `9`, `11`), chord inversions, `HarmonicCoherenceReport` + `Fix Key`, and `CompositionVariantGenerator` preserving locked tracks/drum rows. |
| 16 Synth Presets & Upgraded Stereo DSP | **Terminé et testé** | `SynthPresetLibrary` (16 procedural presets), `PULSE` (0.28 duty) & deterministic SplitMix64 `NOISE` waveforms, Chamberlin SVF (`LOW_PASS` / `HIGH_PASS` / `BAND_PASS`) with resonance, multi-step ADSR envelope, `detuneCents` + `unisonVoices` (1–2), LFO vibrato/tremolo, continuous Attack/Release sidechain (`5ms`/`120ms`), clamped stereo Reverb & Chorus, `dspLock` + `sessionEpoch` thread safety. |
| Pro WAV Exports (16/24-bit, Arrangement, Stems) & MIDI | **Terminé et testé** | True stereo **16-bit & 24-bit PCM** WAV loop export via `renderStepStereoFloats(...)`, `exportArrangementWav(...)` (up to 64 bars), per-track `exportTrackStems(...)` with SHA-256 checksums, plus 13-voice project `.mid` and direct Audio-to-MIDI `.mid` export. |
| MP3 / FLAC Encoders | **Non intégré** | No Android MP3/FLAC native encoder library bundled (`ffmpeg` is not available inside the Android APK). |
| Drum Sequencer V2 (16/32/64 steps, 13 voices, 12 grooves) | **Terminé et testé** | Pattern A/B/C/D banks, Copy/Paste slot, Pattern Chain + repeats, Arrangement mode, **12** groove presets (`Deep House`, `House Classic`, `Melodic Techno`, `UK Garage 2-Step`, `Afro House`, `Tech House`, `Minimal Micro`, `Tribal Perc`, `Hip-Hop Boom Bap`, `Ambient Pulse`, `Breakbeat`, `Trap Bounce`), search, Euclidean generator, Humanize, Fill, per-step Inspector. |
| Piano Roll V2 (64 steps) | **Terminé et testé** | Full 64 steps, X/Y zoom, Loop Region chips, velocity lane, duration selector, scale snap. |
| Real SAF Audio-to-MIDI (Monophonic) | **Terminé et testé** | Zero-permission `OpenDocument` → `MediaExtractor`/`MediaCodec` PCM decode → BPM estimation, Krumhansl-Schmuckler key/scale detection, sensitivity & confidence sliders, quantize toggle, Apply BPM/Key, import to Melody, direct `.mid` export. |
| Polyphonic Audio-to-MIDI ML (Basic Pitch) | **Non intégré** | Strictly monophonic autocorrelation only; no neural ONNX/TFLite polyphonic model bundled. |
| Persistent Sample Library (Room v3 + SAF) | **Terminé et testé** | `SampleEntity` (`MIGRATION_2_3`), persistent SAF URI permissions, waveform peak preview, non-destructive Trim Start/End sliders, real `AudioTrack` preview playback, BPM/key auto-analysis, tags, favorites, search, plus provenance & licensing fields (`author`, `source`, `sourceUrl`, `license`, `commercialAllowed`, `attributionRequired`, `isCachedOffline`). |
| Online Sample Catalog (Freesound API v2) | **Implémenté mais à tester** | Pure-Kotlin **Moshi** client (`FreesoundCatalogClient`) supporting `CC0` / `ATTRIBUTION` / `ALL` filters, accurate license/attribution badges (incl. `by-nc`), private preview cache (`cacheDir/sample_cache`, 8 MB cap), Keystore token storage. Unit-tested with fixtures; live network calls require a user-supplied Freesound API token. |
| Custom APIs, Direct Gemini REST & 7-Mode Routing | **Terminé et testé** | `AiMusicDirector` supports 7 modes (`OFFLINE`, `LOCAL_FIRST`, `CLOUD_FIRST`, `BEST_AVAILABLE`, `ONLINE`, `HYBRID`, `MANUAL`) with latency-aware sorting. `CustomApiProviderService` adds `/v1/models` `/models` `/api/tags` discovery and `maxTokens` clamping. `GeminiDirectClient` (pure-Kotlin Moshi, Keystore key, 256 KB cap, clear HTTP 400/403/429 handling) works without Firebase. Live cloud calls require user API keys. |
| Local Model Catalog & Strict SHA-256 | **Partiellement implémenté** | Zero fake hashes; strict `MATCH` / `MISMATCH` / `OFFICIAL_HASH_UNAVAILABLE` verification + 1 GB cap (priority ≤ 900 MB). Official Hugging Face SHA-256 digests are NOT yet pinned. |
| Native `llama.cpp` ARM64 Inference Runtime | **Bloqué avec justification** | `NATIVE_LLAMA_RUNTIME_AVAILABLE = false`. NDK/`cmake`/`ninja`/`clang++` are absent from the build container, so no ARM64 `.so` can be compiled here. `activateModel()` strictly refuses activation. |
| Creative Studio (Lyrics, Scripts, SVG Cover) | **Terminé et testé** | Multilingual Lyrics (FR/EN/AR) + optional AI mode, Multi-format Music Scripts + optional AI refine, Vector SVG Cover Designer (5 distinct styles, palettes, `PickVisualMedia` background photo compositing in preview & `3000×3000` PNG export, Saved Covers gallery, favorites). |
| AI Image Generation (Raster Cover Art) | **Non intégré** | Cover Designer is a procedural SVG vector composer, not generative raster image AI. |
| Git Push / GitHub Actions Remote Trigger | **Bloqué avec justification** | Container workspace has no `.git` repository or GitHub credentials; push via the AI Studio GitHub panel. |
