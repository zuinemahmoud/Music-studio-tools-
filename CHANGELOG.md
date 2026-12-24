# Changelog — Melody Lab Studio

## V2.3.0 (`versionCode = 5`)
- **Music Theory, Harmonic Coherence & Composition Variants**:
  - Expanded `MusicalScale` (`MELODIC_MINOR`, `LYDIAN`, `MIXOLYDIAN`, `LOCRIAN`, `PENTATONIC_MAJOR`, `BLUES`), extended chords (`dim7`, `aug`, `aug7`, `maj9`, `m9`, `add9`, `9`, `11`), `invertChord()`, and genre progressions.
  - Added `HarmonicCoherenceReport`, `validateHarmonicCoherence(project)`, and `quantizeProjectToScale(project)` wired to a `Fix Key` action in `AiDirectorScreen`.
  - Added `CompositionVariantGenerator` (`VariantDirection`, `CompositionProposal`) producing multi-direction variations while preserving locked tracks and locked drum rows.
- **16 Synth Presets & Upgraded Stereo DSP**:
  - Added `SynthPresetLibrary` with 16 distinct procedural presets.
  - Upgraded `DspAudioEngine` with `PULSE` (0.28 duty) and deterministic SplitMix64 `NOISE` waveforms, Chamberlin State-Variable Filter (`LOW_PASS` / `HIGH_PASS` / `BAND_PASS`) with resonance, multi-step ADSR envelope, `detuneCents` + `unisonVoices` (1–2), LFO vibrato/tremolo, soft-limited float output (`0.93f`), and `renderStepStereoFloats(...)` for lossless 24-bit rendering.
- **Sequencer Presets**: Expanded `SequencerEngine` from 6 to **12** groove presets (`Deep House`, `House Classic`, `Melodic Techno`, `UK Garage 2-Step`, `Afro House`, `Tech House`, `Minimal Micro`, `Tribal Perc`, `Hip-Hop Boom Bap`, `Ambient Pulse`, `Breakbeat`, `Trap Bounce`).
- **Pro WAV Exports (16/24-bit, Arrangement, Stems)**:
  - Upgraded `AudioAndMidiExporter` to genuine **16-bit & 24-bit PCM** stereo WAV (`encodeStereoFloatsToPcm`).
  - Added `exportArrangementWav(...)` (up to 64 bars) and `exportTrackStems(...)` (individual stereo WAV per unmuted track with SHA-256 checksums). MP3/FLAC remain explicitly marked **Non intégré**.
- **AI Providers, Direct Gemini REST & 7-Mode Routing**:
  - Expanded `AiRoutingMode` to 7 modes (`OFFLINE`, `LOCAL_FIRST`, `CLOUD_FIRST`, `BEST_AVAILABLE`, `ONLINE`, `HYBRID`, `MANUAL`) with latency-aware `BEST_AVAILABLE` routing and scrollable `FilterChip` selector in `LocalAiSettingsScreen`.
  - Added `discoverModels(...)` (`/v1/models`, `/models`, `/api/tags`, TLS guard, 256 KB cap) and `maxTokens` clamping (`64..4096`) in `CustomApiProviderService`.
  - Added `GeminiDirectClient` (pure-Kotlin **Moshi**, zero Firebase dependency, Keystore-stored key, 256 KB cap, model discovery, clear HTTP 400/403/429 handling) and wired it into `AiMusicDirector`.
- **Freesound Official API v2 Catalog & Sample Provenance**:
  - Added defaulted provenance/license fields on `AudioSampleItem` (`author`, `source`, `sourceUrl`, `license`, `commercialAllowed`, `attributionRequired`, `isCachedOffline`).
  - Added `FreesoundCatalogClient` (pure-Kotlin **Moshi**) with `CC0` / `ATTRIBUTION` / `ALL` license filters, accurate commercial/attribution detection (incl. `by-nc`), private preview cache (`cacheDir/sample_cache`, 8 MB cap), and `SampleLibrarySection` search/cache UI.
- **Verification**:
  - Converted `GeminiDirectClient` and `FreesoundCatalogClient` from `org.json.JSONObject` to pure-Kotlin **Moshi** so JVM unit tests execute cleanly without Android stub failures.
  - `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`: **BUILD SUCCESSFUL in 59s**, **51/51** tests passed (`0` skipped, `0` failed, `0` errors).
  - Signed debug APK: `app/build/outputs/apk/debug/app-debug.apk` (**27M**, SHA-256 `ddbd195ffc1f026bf390a8cc5e499d844fc0f9cccf21fffb2a257da8e78473e8`, ABIs `arm64-v8a, armeabi-v7a, x86, x86_64`, V2 cert SHA-256 `7ce4d0b40cec9c23d409cc57c0cf946a4fb34cb2ad360dfa6c408000647d4851`).

## V2.2.2
- **CI / Robolectric Fix**: Upgraded GitHub Actions JDK from `17` to `21` in `.github/workflows/android-apk.yml` (fixes `DefaultSdkProvider.java:170 UnsupportedOperationException` on Robolectric 4.16.1 + Android API 36 tests without lowering `compileSdk`/`targetSdk`). Dynamic artifact naming now reads `versionName` (`2.2.2`, `versionCode = 4`), verifies APK signature & ABIs, marks unvalidated APKs `-UNVALIDATED` on test failure, and strictly gates workflow success on both build & tests.
- **DSP Sidechain & Thread Safety**: Rebuilt `DspAudioEngine` sidechain with a continuous Attack/Release envelope (`5ms` / `120ms`), Kick Mute/Solo/Arrangement/Probability checks, real applied gain reduction reporting (linear + dB `GR`), `dspLock` + `sessionEpoch` buffer ownership (preventing races with `stop()`), reusable scratch buffers, reverb feedback clamping, and guaranteed `AudioTrack` release.
- **Persistent Sample Library (Room v3 + SAF)**: Added `SampleEntity` + non-destructive `MIGRATION_2_3`, `AudioSampleItem`, and modular `SampleLibrarySection` with persistent SAF URI permissions, waveform peak preview, non-destructive trim sliders, real preview playback, BPM/key auto-analysis, tags, favorites, and search.
- **Audio-to-MIDI Export**: Added direct `.mid` export (`exportTranscribedNotesMidi`) from detected monophonic notes in the Piano Roll analyzer card.
- **Repository Resilience**: Added `Log.w` logging for unreadable JSON payloads in `StudioRepository` instead of silent drops.
- **Tests**: Added unit & Robolectric coverage for Attack/Release GR & dB readout, muted/0%-prob kick & muted melodic track sidechain behavior, Room v3 Sample Library persistence, and direct Audio-to-MIDI `.mid` export.

## V2.2
- **Real Synth DSP Effects**: Added per-track one-pole low-pass filter honoring `filterCutoffHz`, kick-triggered exponential sidechain ducking with live `sidechainGainReduction` telemetry, and circular stereo delay lines for Reverb & Chorus.
- **Mixer Controls**: Added per-track stereo `Pan L/C/R` slider and a live `GR -XX%` sidechain ducking meter in `MIX_EXPORT`.
- **Cover Designer Polish**: Composited optional `backgroundPhotoUri` with center-crop & dark scrim in both live preview and `3000×3000` PNG export; implemented distinct rendering branches for all 5 cover styles (`MINIMAL_GRID`, `AURORA_RINGS`, `GEOMETRIC_PRISM`, `ORBITAL_VINYL`, `WAVEFORM_POSTER`); added a `Saved Covers` gallery with favorites-first sorting and 1-tap reload.
- **Tests**: Added 4 V2.2 DSP unit tests covering low-pass attenuation, kick-triggered sidechain ducking, stereo reverb/chorus tail energy, and synth track stereo pan isolation.

## V2.1
- **CI/CD & Signing**: Fixed `:app:validateSigningDebug` failure in `.github/workflows/android-apk.yml` using `DEBUG_KEYSTORE_BASE64` secret with documented ephemeral `keytool` fallback, plus optional `GOOGLE_SERVICES_JSON_BASE64` injection.
- **True Stereo DSP Engine**: Upgraded `DspAudioEngine` to interleaved `CHANNEL_OUT_STEREO` with equal-power pan law, exact sample-shifted `microTimingMs`, real `patternChain` progression + repeats, `arrangementPlaybackEnabled`, loop regions, `masterGain`, and live peak/clipping telemetry. Upgraded WAV export to true 2-channel stereo and MIDI export to all 13 drum voices.
- **Piano Roll 64 Steps**: Removed 32-step UI clamp → full 64-step Piano Roll with horizontal & vertical zoom and loop region selector.
- **Real SAF Audio-to-MIDI**: Added `AudioFileDecoder` (`MediaExtractor` + `MediaCodec`) wired to zero-permission `OpenDocument` picker. Upgraded `AudioToMidiAnalyzer` with BPM onset autocorrelation, Krumhansl-Schmuckler key/scale detection, sensitivity & confidence controls. Renamed synthetic phrase button honestly to `Self-Test Sine`.
- **Strict Local LLM Integrity & Honesty**: Removed all placeholder SHA-256 digests from `LocalModelCatalog`. Implemented strict `DigestVerificationResult` (`MATCH`/`MISMATCH`/`OFFICIAL_HASH_UNAVAILABLE`), startup re-verification, and hard activation block in `LocalModelManager.activateModel(): Pair<Boolean, String>` while native `llama.cpp` ARM64 runtime is unbundled.
- **Custom API Hardening & Director Wiring**: Enforced TLS-by-default (HTTP allowed only for private LAN/localhost hosts), 256 KB max response cap, structured `MusicProjectPlan` validation inside `testConnection()`, and full routing integration across `AiMusicDirector`, `LyricsGenerator`, and `MusicScriptGenerator`.
- **Creative Studio & QoL**: Added zero-permission `PickVisualMedia` background photo import + favorite toggle on Cover Designer (with explicit SVG ≠ AI image disclaimer), Copy/Paste pattern slot, Groove preset search filter, AI generation toggles, and auto-save timestamp label.
- **Tests**: Expanded `MelodyLabV2UnitTest` and `MelodyLabRobolectricTest` with V2.1 stereo DSP, micro-timing, probability, Audio-to-MIDI full report, strict SHA-256, LAN HTTP guard, structured API plan test, Room V2.1 persistence, and runtime activation refusal tests.

## V2.0
- Complete Gradle 9.3.1 wrapper, Room v2 (`MIGRATION_1_2`), Sequencer V2, Piano Roll V2, Creative Studio (`Lyrics`, `Scripts`, `SVG Cover`), Custom API CRUD + `KeystoreSecretVault`, 25-level Undo/Redo.

## V1.0
- Initial AI Music Director, `PlanSchemaValidator`, bilingual `BriefParser`, real-time DSP synth, `.mid`/`.wav` exports, dynamic M3 theme, Room v1.
