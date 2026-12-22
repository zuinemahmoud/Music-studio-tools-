# Roadmap — Melody Lab Studio

## Completed (V2.2.2)
- [x] Fix GitHub Actions Robolectric failure (`JDK 17` → `JDK 21` for API 36 / Robolectric 4.16.1) + dynamic artifact naming (`v2.2.2`) + APK signature & ABI verification + `-UNVALIDATED` diagnostic upload
- [x] Real continuous Attack/Release sidechain envelope (`5ms`/`120ms`) with Kick Mute/Solo/Probability checks & true linear + dB `GR` readout
- [x] Thread-safe `dspLock` + `sessionEpoch` DSP buffer ownership, reusable scratch buffers, clamped reverb feedback, guaranteed `AudioTrack` release
- [x] Persistent Sample Library (Room v3 `MIGRATION_2_3` + SAF persistent URIs, waveform preview, non-destructive trim, preview playback, BPM/key, tags, favorites, search)
- [x] Direct Audio-to-MIDI `.mid` export from detected monophonic notes
- [x] Logged JSON deserialization resilience in `StudioRepository`
- [x] V2.2 DSP low-pass filter, stereo reverb/chorus, per-track pan slider, cover background photo compositing, 5 distinct cover styles, Saved Covers gallery

## Next Milestones (V3.0 Candidates)
- [ ] Pin official Hugging Face SHA-256 digests per quantized GGUF release
- [ ] Integrate CMake / NDK `llama.cpp` ARM64 JNI runtime for true offline local LLM inference
- [ ] Add optional ONNX/TFLite polyphonic Audio-to-MIDI model (e.g., Basic Pitch)
- [ ] Integrate imported SAF samples directly as playable drum sampler pads inside Sequencer V2
- [ ] Add per-track 3-band EQ and export WAV/live playback parity benchmark tests
