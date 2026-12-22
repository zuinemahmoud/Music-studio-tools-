# Melody Lab Studio V2 (Android)

Offline-first autonomous AI-assisted music studio built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room (v2)**, **DataStore**, **OkHttp**, and optional **Firebase AI Logic (Gemini)**.

## Implemented in V2
- **Phase 0 — Build & CI**: Complete Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar`, `gradle-wrapper.properties` for Gradle 9.3.1) and repaired `.github/workflows/android-apk.yml` separating APK assembly from test execution, with SHA-256 verification.
- **Navigation & Ergonomics**: 5 adaptive destinations (`Home`, `AI`, `Studio`, `Create`, `Settings`), bottom bar on Compact / Navigation Rail on Medium & Expanded screens, Undo/Redo stack (25 levels), project duplication, favorite toggle.
- **Advanced Drum Sequencer V2**:
  - 16 / 32 / 64 step resolution, Pattern `A/B/C/D` banks & chain rotation.
  - All **13 drum voices**: Kick, Snare, Clap, Closed Hat, Open Hat, Ride, Crash, Tom, Rim, Shaker, Conga, Bongo, Perc.
  - Long-press Per-Step Inspector: **Velocity**, **Probability (10–100%)**, **Ratchet (×1..×4)**, **Flam**, **Accent**, **Micro-timing (-25..+25 ms)**, **Pan**.
  - **Euclidean Rhythm Generator**, 6 Groove Presets (`Deep House`, `UK Garage 2-Step`, `Afro House`, `Tech House`, `Breakbeat`, `Trap Bounce`), Humanize, Snare/Tom Fills, Reverse/Shift/Duplicate Bar/Clear/Mute/Solo/Lock, Custom Kit saving (Room v2).
- **Advanced Piano Roll V2**: Horizontal zoom, note duration selector (`1/2/4` steps), scale snap, visible playhead, interactive **Velocity Lane**, and **Monophonic Audio-to-MIDI** (offline autocorrelation pitch/onset detector).
- **Creative Studio (`Create` tab)**:
  - **Multilingual Lyrics Generator** (`Français`, `English`, `العربية`) with topic, emotion, rhyme scheme (`AABB`/`ABAB`/`Free`), BPM syllable guide, rhyme finder, section regeneration, inline line editing, TXT/Markdown copy/share, Room save.
  - **Multi-Format AI Music Script Generator**: Simple Prompt, Detailed Prompt, Structured Script, Validated Executable JSON (`PlanSchemaValidator`), and Negative Prompt.
  - **Vector SVG Cover Designer**: 5 geometric/harmonic styles, 5 palettes, live preview, editable title/artist/subtitle, real `.svg` XML export & high-res square `.png` export (up to `3000×3000 px`).
- **Hybrid AI & Custom API Providers**:
  - `OFFLINE` / `ONLINE` / `HYBRID` routing modes (DataStore).
  - Multi-provider OpenAI-compatible CRUD (`baseUrl`, `endpoint`, `modelId`, `timeout`, `temperature`, `priority`, `fallback`).
  - API keys encrypted with **Android Keystore (AES-256-GCM)** — never stored in plaintext or Git.
  - Single-provider connection testing & automatic priority failover.
- **Audio Engine & Exports**: Real-time 16-bit PCM DSP synthesizer (`AudioTrack`) + `.mid` & `.wav` rendering with SHA-256 hashes. Zero-permission SAF sample import.

## Honest Pending Items (Not Yet Bundled)
- **Native C++ `llama.cpp` tensor runtime**: Local GGUF download, resume, 1 GB hard cap, and SHA-256 verification are implemented, but on-device GGUF text inference is NOT yet compiled into the APK (`Verified (Runtime Pending)`).
- **Polyphonic Audio-to-MIDI ML**: Current `AudioToMidiAnalyzer` is strictly **monophonic** (autocorrelation), not polyphonic chord separation (e.g., Basic Pitch).
- **Direct GitHub Push**: Push updates from AI Studio via the GitHub panel to trigger `.github/workflows/android-apk.yml`.
