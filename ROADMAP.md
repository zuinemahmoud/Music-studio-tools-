# ROADMAP — Melody Lab Studio

- **V1.0 (Current)**
  - AI Music Director orchestration layer + Zero-Trust `PlanSchemaValidator`
  - 3 AI Modes (Copilot, 17-step Autopilot, Seeded Random Creative)
  - Real-time PCM DSP synth, 16-step Drum Machine, Piano Roll, Virtual Keyboard, Arrangement, Mix/Master
  - Standard MIDI (`.mid`) and WAV (`.wav`) exports + Music Script Generator
  - Local Small LLM Manager (real downloads, resume, SHA-256, 1 GB hard cap, RAM monitor)
  - Optional Firebase AI Logic Cloud AI + App Check
  - Light / Dark / System theme manager + 4 accents (DataStore)
  - Room offline persistence + version snapshots + local AI Memory
- **V1.1 (Next)**
  - Integrate native ARM64 `llama.cpp` JNI runtime for on-device GGUF token inference
  - Expand Drum Machine to 32 steps & sample-accurate imported WAV playback via Oboe/AAudio
  - Piano Roll drag-to-resize note duration & per-note velocity lane
