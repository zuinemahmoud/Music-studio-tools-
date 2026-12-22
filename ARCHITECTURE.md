# ARCHITECTURE — Melody Lab Studio

```
com.example
├── MainActivity.kt (App Check init, Edge-to-Edge, NavigationBar/Rail)
├── data
│   ├── db (Room: projects, project_snapshots, ai_memory, ai_activity_logs)
│   └── preferences (DataStore: theme, accent, AI provider, active model, low RAM)
├── domain
│   ├── model (MusicProject, MusicProjectPlan, TrackModel, ArrangementSection, AiModels)
│   ├── music (MusicTheory, AlgorithmicMusicEngine)
│   ├── audio (DspAudioEngine PCM/AudioTrack, AudioAndMidiExporter MID/WAV)
│   └── ai
│       ├── AiMusicDirector (Central Orchestrator)
│       ├── PlanSchemaValidator (Zero-trust JSON & constraint security gate)
│       ├── MusicDirectorCommand (Allowlisted command objects)
│       ├── BriefParser (Offline bilingual FR/EN planner)
│       ├── LocalModelCatalog (<= 900 MB / 1 GB cap)
│       ├── LocalModelManager (OkHttp resumable download, SHA-256, RAM guard)
│       ├── CloudAiService (Optional Firebase AI Logic + transient failover)
│       └── AppCheckInit (Debug/reCAPTCHA App Check setup)
└── ui
    ├── MainViewModel.kt
    ├── theme (Color, Type [Space Grotesk / Inter / JetBrains Mono], Theme)
    ├── components (AiStatusChip, WaveformOscilloscope, CompactTransportBar, SchemaAuditCard)
    └── screens (HomeScreen, AiDirectorScreen, StudioWorkspaceScreen, LocalAiSettingsScreen)
```
