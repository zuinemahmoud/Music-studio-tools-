# Melody Lab Studio V2.2 (Android)

Offline-first autonomous AI-assisted music studio built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room (v2)**, **DataStore**, **OkHttp**, and optional **Firebase AI Logic (Gemini)**.

## Honest Feature Status Matrix (V2.2)

| Module / Feature | Status | Details |
| --- | --- | --- |
| CI Debug Signing & Firebase Fallback | **Terminé** | `.github/workflows/android-apk.yml` supports `DEBUG_KEYSTORE_BASE64` secret or ephemeral `keytool` keystore (documented); `GOOGLE_SERVICES_JSON_BASE64` optional. |
| True Stereo DSP Audio Engine | **Terminé** | Interleaved `CHANNEL_OUT_STEREO` 16-bit PCM, equal-power pan law, one-pole LP filter (`filterCutoffHz`), kick-triggered sidechain ducking + live `GR` meter, stereo Reverb & Chorus delay lines, sample-accurate `microTimingMs`, probability/ratchet/flam/accent, real `patternChain` (repeats), `arrangementPlaybackEnabled`, loop region, `masterGain`, live peak & clipping telemetry. |
| Mixer Controls (`MIX_EXPORT`) | **Terminé** | Per-track Volume, stereo `Pan L/C/R` slider, Mute/Solo, Reverb/Chorus/Sidechain controls with live `GR -XX%` sidechain meter. |
| Drum Sequencer V2.1 (16/32/64 steps, 13 voices) | **Terminé** | Pattern A/B/C/D banks, Copy/Paste slot, Pattern Chain toggle + repeats, Arrangement mode toggle, Groove preset search, Euclidean generator, Humanize, Fill, per-step Inspector, Mute/Solo/Lock. |
| Piano Roll V2.1 (64 steps) | **Terminé** | Fixed 32-step cap → full **64 steps**, X & Y zoom, Loop Region chips, velocity lane, note duration selector, scale snap. |
| Exports `.mid` & Stereo `.wav` | **Terminé** | 2-channel 16-bit PCM stereo WAV honoring 16/32/64 steps & pattern chain; `.mid` exports all 13 drum voices from active bank. |
| Real SAF Audio-to-MIDI (Monophonic) | **Terminé** | Zero-permission `OpenDocument` → `MediaExtractor`/`MediaCodec` PCM decode → BPM estimation, Krumhansl-Schmuckler key/scale detection, sensitivity & confidence sliders, quantize toggle, Apply BPM/Key, import to Melody. |
| Audio-to-MIDI Self-Test Sine Button | **Démonstration** | Explicitly labeled `Self-Test Sine` for quick pipeline verification without picking a file. |
| Polyphonic Audio-to-MIDI ML (Basic Pitch) | **Non intégré** | Strictly monophonic autocorrelation only; no neural polyphonic chord separation model bundled. |
| Custom OpenAI-Compatible APIs & Routing | **Terminé** | Wired into `AiMusicDirector`, `LyricsGenerator`, and `MusicScriptGenerator` honoring `OFFLINE` / `ONLINE` / `HYBRID`; TLS-by-default (HTTP allowed only for private LAN/localhost IPs), 256 KB response cap, Keystore AES-256-GCM secrets, structured `MusicProjectPlan` validation test. |
| Local Model Catalog & Strict SHA-256 | **Partiel** | All fake placeholder hashes removed. Strict `MATCH` / `MISMATCH` / `OFFICIAL_HASH_UNAVAILABLE` verification + startup re-check implemented. Official SHA-256 digests are NOT yet pinned. |
| Native `llama.cpp` ARM64 Inference Runtime | **Non intégré** | `NATIVE_LLAMA_RUNTIME_AVAILABLE = false`. `activateModel()` strictly refuses activation until both official SHA-256 AND native C++ runtime are bundled. |
| Creative Studio (Lyrics, Scripts, SVG Cover) | **Terminé** | Multilingual Lyrics (FR/EN/AR) + optional AI mode, Multi-format Music Scripts + optional AI refine, Vector SVG Cover Designer with all 5 distinct styles, zero-permission `PickVisualMedia` background photo compositing (preview + PNG export), Saved Covers gallery (favorites first + 1-tap reload), `.svg` / `3000×3000` `.png` export. |
| AI Image Generation (Raster Cover Art) | **Non intégré** | Cover Designer is explicitly a procedural SVG vector composer (not generative image synthesis). |
