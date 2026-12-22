# Melody Lab Studio V2.2.2 (Android)

Offline-first autonomous AI-assisted music studio built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room (v3)**, **DataStore**, **OkHttp**, and optional **Firebase AI Logic (Gemini)**.

## Honest Feature Status Matrix (V2.2.2)

| Module / Feature | Status | Details |
| --- | --- | --- |
| CI Build, JDK 21 & Dynamic Artifact Naming | **Terminé et testé** | `.github/workflows/android-apk.yml` uses **JDK 21** (fixes Robolectric 4.16.1 + API 36 `DefaultSdkProvider.java:170` `UnsupportedOperationException`), reads `versionName` (`2.2.2`), verifies APK signature/ABIs, marks failed-test artifacts `-UNVALIDATED`, and strictly gates workflow success on build + tests. |
| True Stereo DSP Engine & Thread Safety | **Terminé et testé** | Interleaved `CHANNEL_OUT_STEREO` 16-bit PCM, equal-power pan law, one-pole LP filter (`filterCutoffHz`), continuous Attack/Release (`5ms`/`120ms`) kick-triggered sidechain respecting Mute/Solo/Probability with **real** linear + dB `GR` readout, stereo Reverb & Chorus with clamped feedback, `dspLock` + `sessionEpoch` buffer ownership, reusable scratch buffers, guaranteed `AudioTrack` release. |
| Mixer Controls (`MIX_EXPORT`) | **Terminé et testé** | Per-track Volume, stereo `Pan L/C/R` slider, Mute/Solo/Lock, Reverb/Chorus/Sidechain Depth sliders with live `GR -XX.X dB (-XX%)` meter. |
| Drum Sequencer V2 (16/32/64 steps, 13 voices) | **Terminé et testé** | Pattern A/B/C/D banks, Copy/Paste slot, Pattern Chain + repeats, Arrangement mode, Groove preset search, Euclidean generator, Humanize, Fill, per-step Inspector. |
| Piano Roll V2 (64 steps) | **Terminé et testé** | Full 64 steps, X/Y zoom, Loop Region chips, velocity lane, duration selector, scale snap. |
| Exports `.mid` & Stereo `.wav` | **Terminé et testé** | 2-channel 16-bit PCM stereo WAV honoring 16/32/64 steps & pattern chain; `.mid` exports all 13 drum voices + direct Audio-to-MIDI `.mid` export. |
| Real SAF Audio-to-MIDI (Monophonic) | **Terminé et testé** | Zero-permission `OpenDocument` → `MediaExtractor`/`MediaCodec` PCM decode → BPM estimation, Krumhansl-Schmuckler key/scale detection, sensitivity & confidence sliders, quantize toggle, Apply BPM/Key, import to Melody, direct `.mid` export. |
| Polyphonic Audio-to-MIDI ML (Basic Pitch) | **Non intégré** | Strictly monophonic autocorrelation only; no neural ONNX/TFLite polyphonic model bundled. |
| Persistent Sample Library (Room v3 + SAF) | **Terminé et testé** | `SampleEntity` (`MIGRATION_2_3`), persistent SAF URI permissions, waveform peak preview, non-destructive Trim Start/End sliders, real `AudioTrack` preview playback, BPM/key auto-analysis, tags, favorites, and search. Original files are never modified. |
| Custom OpenAI-Compatible APIs & Routing | **Terminé et testé** | Wired into `AiMusicDirector`, `LyricsGenerator`, and `MusicScriptGenerator` honoring `OFFLINE` / `ONLINE` / `HYBRID`; TLS-by-default (HTTP allowed only for private LAN/localhost IPs), 256 KB response cap, Keystore AES-256-GCM secrets, structured `MusicProjectPlan` validation test. |
| Local Model Catalog & Strict SHA-256 | **Fonctionnel mais partiel** | Zero fake hashes; strict `MATCH` / `MISMATCH` / `OFFICIAL_HASH_UNAVAILABLE` verification + 1 GB cap (priority ≤ 900 MB). Official Hugging Face SHA-256 digests are NOT yet pinned. |
| Native `llama.cpp` ARM64 Inference Runtime | **Non intégré** | `NATIVE_LLAMA_RUNTIME_AVAILABLE = false`. `activateModel()` strictly refuses activation and UI displays honest missing-runtime notice until NDK ARM64 `.so` runtime is bundled. |
| Creative Studio (Lyrics, Scripts, SVG Cover) | **Terminé et testé** | Multilingual Lyrics (FR/EN/AR) + optional AI mode, Multi-format Music Scripts + optional AI refine, Vector SVG Cover Designer (5 distinct styles, palettes, `PickVisualMedia` background photo compositing in preview & `3000×3000` PNG export, Saved Covers gallery, favorites). |
| AI Image Generation (Raster Cover Art) | **Non intégré** | Cover Designer is a procedural SVG vector composer, not generative raster image AI. |
