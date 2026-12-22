# Changelog — Melody Lab Studio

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
