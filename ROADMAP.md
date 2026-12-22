# Roadmap — Melody Lab Studio

## Completed
- **V1**: App shell, AI Music Director, Plan Schema Validator, DSP Synth, MIDI/WAV export, Local Model Catalog (≤1 GB), optional Firebase AI Logic + App Check, Theme Manager.
- **V2**: Gradle Wrapper & CI repair, 16/32/64-step 13-voice Drum Sequencer with Pattern A/B/C/D & Euclidean rhythms, Piano Roll V2 with Velocity Lane & Monophonic Audio-to-MIDI, Multilingual Lyrics Generator (FR/EN/AR), Multi-format Script Generator, Vector SVG & 3000×3000 PNG Cover Designer, Hybrid AI Routing, Custom OpenAI-Compatible API Providers with Keystore AES-256-GCM vault, Undo/Redo, V2 unit & Robolectric tests.

## Planned (V3)
- Integrate native C++ `llama.cpp` AAR/NDK runtime for true on-device GGUF text inference (replacing staged `Runtime Pending` state).
- Add optional polyphonic Audio-to-MIDI ML transcription model (e.g., Basic Pitch / ONNX).
- Expand Arrangement timeline editor with drag-and-drop section reordering and live Pattern Chain playback progression.
- Add real-time SAF audio sample playback lanes inside the DSP drum mixer.
