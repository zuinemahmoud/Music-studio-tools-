# CHANGELOG — Melody Lab Studio

## v1.0.0
- Initial complete V1 release replacing template placeholder.
- Added AI Music Director orchestration layer (`AiMusicDirector`), `PlanSchemaValidator`, `MusicDirectorCommand`, and bilingual offline `BriefParser`.
- Implemented real-time `DspAudioEngine` (`AudioTrack` PCM 16-bit), `AudioAndMidiExporter` (`.mid` & `.wav`), `MusicTheory`, and `AlgorithmicMusicEngine`.
- Added `LocalModelCatalog` (<= 900 MB priority, 1 GB hard cap) and `LocalModelManager` (OkHttp resumable download, SHA-256 check, RAM telemetry).
- Integrated optional Gemini Cloud AI via Firebase AI Logic with App Check attestation and automatic offline fallback.
- Built Light / Dark / System theme manager with 4 accent palettes persisted via DataStore.
- Built adaptive Jetpack Compose UI (`HomeScreen`, `AiDirectorScreen`, `StudioWorkspaceScreen`, `LocalAiSettingsScreen`) and bundled Space Grotesk / Inter / JetBrains Mono fonts.
- Added Unit & Robolectric test suites and GitHub Actions CI workflow.
