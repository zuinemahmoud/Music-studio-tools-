# Melody Lab Studio

Autonomous AI-assisted Android music studio built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, real-time PCM DSP synthesis, and Firebase AI Logic (optional Cloud AI).

## Key Capabilities (Implemented)
- **AI Music Director Orchestration Layer**: Central coordinator (`AiMusicDirector`) uniting Music Planner, Creative Assistant, and Decision Engine.
- **Zero-Trust Schema Validation Engine (`PlanSchemaValidator`)**: Blocks arbitrary code/script injection patterns, enforces schema version `1`, clamps BPM (`60..200`), validates keys/scales/chords/drum steps/tracks/arrangement sections, and filters commands strictly against an allowlist.
- **Three Intelligence Modes**: AI Copilot, 17-step AI Autopilot (Pause/Resume/Stop + directives + safety snapshots/restore), and AI Random Creative (0–100% randomness, reproducible Seed, lockable tracks).
- **Offline-First Algorithmic Engine & Real-Time DSP**: Generates complete editable 9-track projects (Drums, Percussions, Sub Bass, Main Bass, Chords, Main Melody, Arpeggiator, Atmospheric Pads, FX) with real `AudioTrack` PCM synthesis (Sine, Triangle, Saw, Square + Kick/Snare/Hi-Hat/Perc), live Canvas oscilloscope, interactive Piano Roll, 16-step Drum Machine, Virtual Keyboard, Arrangement timeline, Mixer, Mastering, Script Generator, and zero-permission SAF Sample import.
- **Real File Export**: Standard MIDI File (`.mid`, Format 1) and 16-bit PCM `.wav` rendering with SHA-256 checksums.
- **Local Small LLM Manager**: Curated catalog strictly capped at ≤ 900 MB priority / ≤ 1,000,000,000 bytes (1 GB) hard limit with real OkHttp resumable downloads, SHA-256 verification, and single-active-model RAM guard (`ActivityManager`).
- **Dynamic Theme Manager**: Instant Light / Dark / System Default + 4 accent palettes persisted via DataStore.

## Honest Scope & Known Limits
- **Native C++ `llama.cpp` tensor inference** is not yet bundled in the APK to keep binary size small and guarantee build stability. Downloaded GGUF models are verified on disk and tracked against device RAM, while local planning currently executes via the hybrid deterministic `BriefParser` + `PlanSchemaValidator`.
- **Optional Cloud AI (Gemini)** uses Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`) with App Check attestation and falls back gracefully to the offline engine when unreachable.
