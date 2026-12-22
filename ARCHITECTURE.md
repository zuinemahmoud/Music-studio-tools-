# Architecture — Melody Lab Studio V2

- **UI Layer (`com.example.ui`)**: Jetpack Compose + Material 3, dynamic Light/Dark/System themes + 4 accent palettes, `NavigationBar`/`NavigationRail`, adaptive `BoxWithConstraints`.
  - Screens: `HomeScreen`, `AiDirectorScreen`, `StudioWorkspaceScreen` (+ `workspace/DrumSequencerV2Section`, `workspace/PianoRollV2Section`), `CreativeStudioScreen`, `LocalAiSettingsScreen`.
  - State: `MainViewModel` (`StateFlow<StudioUiState>`, 25-step Undo/Redo `ArrayDeque<MusicProject>`).
- **Domain Layer (`com.example.domain`)**:
  - `model`: `MusicProject` (schema v2, 13 `DrumVoice`, `DrumPatternBank` A–D, `DrumStepDetail`), `CreativeModels` (`LyricsDocument`, `CoverDesign`, `CustomAiProvider`, `AiRoutingMode`, `MusicScriptBundle`, `TranscribedMidiNote`).
  - `music`: `MusicTheory`, `AlgorithmicMusicEngine`, `SequencerEngine` (16/32/64 steps, Euclidean, grooves, fills, humanize).
  - `audio`: `DspAudioEngine` (`AudioTrack` PCM 16-bit, 13 drum voices, ratchet/flam/probability), `AudioAndMidiExporter` (`.mid`/`.wav`), `AudioToMidiAnalyzer` (monophonic autocorrelation).
  - `creative`: `LyricsGenerator` (FR/EN/AR), `MusicScriptGenerator`, `SvgCoverGenerator` (XML-escaped `.svg` + `Canvas` PNG up to `3000×3000`).
  - `ai`: `AiMusicDirector`, `BriefParser`, `PlanSchemaValidator` (zero-trust, accepts schema v1–2), `MusicDirectorCommand`, `LocalModelCatalog` (<=900 MB target / 1 GB hard cap), `LocalModelManager`, `CloudAiService` (Firebase AI Logic + App Check), `CustomApiProviderService` (OpenAI-compatible HTTP + failover).
  - `security`: `KeystoreSecretVault` (hardware-backed Android Keystore `AES/GCM/NoPadding`).
- **Data Layer (`com.example.data`)**:
  - `MelodyLabDatabase` (Room v2 with `MIGRATION_1_2` adding `lyrics_entries`, `cover_designs`, `ai_providers`, `drum_presets`).
  - `StudioRepository` (typed Moshi serialization + reactive `Flow`).
  - `StudioPreferences` (DataStore: theme, accent, preferred provider, routing mode, low-RAM guard, AI memory toggle).
