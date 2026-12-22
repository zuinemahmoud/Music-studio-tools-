# Roadmap — Melody Lab Studio

## Completed (V2.1)
- [x] CI `:app:validateSigningDebug` fix + optional `google-services.json` secret handling
- [x] True Stereo PCM DSP engine (`CHANNEL_OUT_STEREO`), equal-power pan, real micro-timing, pattern chain execution, arrangement mode, clipping telemetry
- [x] Full 64-step Piano Roll with X/Y zoom and loop regions
- [x] Real SAF `MediaExtractor`/`MediaCodec` monophonic Audio-to-MIDI with BPM & Krumhansl-Schmuckler key detection
- [x] Strict SHA-256 integrity checks (zero placeholder hashes) & honest native-runtime gate
- [x] Hardened Custom API client (TLS-by-default/LAN allowlist, 256 KB cap, structured plan validation test) wired into Director, Lyrics & Scripts
- [x] Zero-permission `PickVisualMedia` cover photo attachment, pattern copy/paste, preset search, auto-save status

## Next Milestones (V3.0 Candidates)
- [ ] Pin official Hugging Face SHA-256 digests per quantized GGUF release
- [ ] Integrate CMake / NDK `llama.cpp` ARM64 JNI runtime for true offline local LLM inference
- [ ] Add optional ONNX/TFLite polyphonic Audio-to-MIDI model (e.g., Basic Pitch)
- [ ] Add sample slicing & drum sampler pads backed by imported SAF audio files
- [ ] Add real-time sidechain compression visual meter & per-track EQ in Mixer
