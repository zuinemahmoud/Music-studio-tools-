# Architecture — Melody Lab Studio V2.1

- **UI Layer (`com.example.ui`)**: Jetpack Compose + Material 3, adaptive Compact bottom bar / Medium & Expanded navigation rail, 5 routes (`home`, `director`, `workspace`, `create`, `settings`). State held in `MainViewModel` via `StateFlow`.
- **Domain Audio (`com.example.domain.audio`)**:
  - `DspAudioEngine`: True interleaved Stereo 16-bit PCM synthesizer (`CHANNEL_OUT_STEREO`), equal-power pan law, micro-timing sample offset, probability/ratchet/flam/accent, pattern chain repeats, arrangement section energy/activeTracks, loop region, master gain, clipping telemetry.
  - `AudioAndMidiExporter`: 2-channel stereo WAV writer & multi-voice MIDI exporter.
  - `AudioFileDecoder`: Offline SAF URI → `MediaExtractor` + `MediaCodec` → mono 16-bit PCM (30s cap for RAM safety).
  - `AudioToMidiAnalyzer`: Monophonic autocorrelation pitch tracker + RMS onset BPM estimator + Krumhansl-Schmuckler key/scale detector.
- **Domain AI (`com.example.domain.ai`)**:
  - `AiMusicDirector`: Routes across `OFFLINE` (deterministic or bundled native local runtime), `ONLINE` (Custom APIs / Gemini), and `HYBRID` (Custom API failover → Gemini → deterministic fallback). All plans pass zero-trust `PlanSchemaValidator`.
  - `CustomApiProviderService`: Pure-Kotlin Moshi OpenAI-compatible client with TLS-by-default / LAN-only HTTP guard, 256 KB response cap, priority failover, and structured `MusicProjectPlan` connection testing.
  - `LocalModelCatalog` & `LocalModelManager`: Resumable downloader, 1 GB hard cap, strict digest verifier (no fake hashes, no automatic verified flags), native runtime gatekeeper (`NATIVE_LLAMA_RUNTIME_AVAILABLE = false`).
- **Domain Security (`com.example.domain.security`)**: `KeystoreSecretVault` (`AES/GCM/NoPadding`) for API keys; keys never logged or stored in Room.
- **Domain Creative (`com.example.domain.creative`)**: `LyricsGenerator`, `MusicScriptGenerator`, `SvgCoverGenerator`.
- **Data Layer (`com.example.data`)**: Room v2 (`MelodyLabDatabase`, `MIGRATION_1_2`) + DataStore (`StudioPreferences`).
