# Architecture — Melody Lab Studio V2.2.2

- **UI Layer (`com.example.ui`)**: Jetpack Compose + Material 3, adaptive Compact bottom bar / Medium & Expanded navigation rail, 5 routes (`home`, `director`, `workspace`, `create`, `settings`). State held in `MainViewModel` via `StateFlow`. Workspace tabs are modularized into `DrumSequencerV2Section`, `PianoRollV2Section`, and `SampleLibrarySection`.
- **Domain Audio (`com.example.domain.audio`)**:
  - `DspAudioEngine`: True interleaved Stereo 16-bit PCM synthesizer (`CHANNEL_OUT_STEREO`), equal-power pan law, one-pole LP filter, circular stereo Reverb (clamped feedback) & Chorus delay lines, continuous Attack/Release (`5ms`/`120ms`) kick-triggered sidechain respecting Mute/Solo/Arrangement/Probability with real linear + dB `GR` telemetry, `dspLock` + `sessionEpoch` thread-safe session ownership, reusable scratch buffers, guaranteed `AudioTrack` release.
  - `AudioAndMidiExporter`: 2-channel stereo WAV writer, multi-voice project `.mid` exporter, and direct Audio-to-MIDI `.mid` exporter.
  - `AudioFileDecoder`: Offline SAF URI → `MediaExtractor` + `MediaCodec` → mono 16-bit PCM (30s cap for RAM safety) + `computeWaveformPeaks()`.
  - `AudioToMidiAnalyzer`: Monophonic autocorrelation pitch tracker + RMS onset BPM estimator + Krumhansl-Schmuckler key/scale detector.
- **Domain AI (`com.example.domain.ai`)**:
  - `AiMusicDirector`: Routes across `OFFLINE`, `ONLINE`, and `HYBRID`. All plans pass zero-trust `PlanSchemaValidator`.
  - `CustomApiProviderService`: OpenAI-compatible Moshi client with TLS-by-default / LAN-only HTTP guard, 256 KB response cap, priority failover, and structured `MusicProjectPlan` connection test.
  - `LocalModelCatalog` & `LocalModelManager`: Resumable downloader, 1 GB hard cap (priority ≤ 900 MB), strict digest verifier (no fake hashes), native runtime gatekeeper (`NATIVE_LLAMA_RUNTIME_AVAILABLE = false`).
- **Domain Security (`com.example.domain.security`)**: `KeystoreSecretVault` (`AES/GCM/NoPadding`) for API keys.
- **Domain Creative (`com.example.domain.creative`)**: `LyricsGenerator`, `MusicScriptGenerator`, `SvgCoverGenerator` (5 distinct styles + downsampled background photo compositing).
- **Data Layer (`com.example.data`)**: Room v3 (`MelodyLabDatabase`, non-destructive `MIGRATION_1_2` and `MIGRATION_2_3` adding `samples`) + DataStore (`StudioPreferences`) + logged JSON decode resilience in `StudioRepository`.
