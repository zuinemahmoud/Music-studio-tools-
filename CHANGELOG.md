# Changelog — Melody Lab Studio

## V2.0 (Current)
- **Phase 0**: Added missing `gradlew.bat` and regenerated complete Gradle 9.3.1 wrapper; repaired `.github/workflows/android-apk.yml` so `:app:assembleDebug` and `:app:testDebugUnitTest` run independently with SHA-256 verification and artifact uploads.
- **Room v2**: Added `MIGRATION_1_2` and entities `lyrics_entries`, `cover_designs`, `ai_providers`, `drum_presets`.
- **Sequencer V2**: Upgraded to 16/32/64 steps, Pattern A/B/C/D banks + chain rotation, 13 drum voices, per-step inspector (Velocity, Probability, Ratchet ×1..×4, Flam, Accent, Micro-timing, Pan), Euclidean rhythm generator, 6 groove presets, Humanize, Fills, Reverse/Shift/Duplicate Bar/Clear/Mute/Solo/Lock.
- **Piano Roll V2**: Added horizontal zoom, note duration selector (`1/2/4`), scale snap, playhead highlight, interactive velocity lane, and honest monophonic `AudioToMidiAnalyzer`.
- **Creative Studio (`Create` tab)**: Added offline multilingual `LyricsGenerator` (FR/EN/AR), multi-format `MusicScriptGenerator` (Simple/Detailed/Structured/Validated JSON/Negative Prompt), and vector `SvgCoverGenerator` (live preview, `.svg` export, `3000×3000` `.png` export).
- **Hybrid AI & Custom API Providers**: Added `OFFLINE`/`ONLINE`/`HYBRID` routing modes, multi-provider OpenAI-compatible CRUD, connection & priority failover testing, and `KeystoreSecretVault` (AES-256-GCM).
- **Honest Local AI Status**: Explicitly labeled downloaded/verified GGUF weights as `Verified (Runtime Pending)` until native C++ `llama.cpp` is integrated.
- **Ergonomics**: Added 25-step Undo/Redo, project duplication, and favorite toggle.
- **Tests**: Added `MelodyLabV2UnitTest` and expanded `MelodyLabRobolectricTest` covering V2 modules.

## V1.0
- Initial AI Music Director, zero-trust `PlanSchemaValidator`, bilingual `BriefParser`, real-time `DspAudioEngine`, `.mid`/`.wav` exports, `LocalModelCatalog` + resumable downloader, optional Firebase AI Logic + App Check, dynamic M3 theme manager, Room v1, unit & Robolectric tests.
