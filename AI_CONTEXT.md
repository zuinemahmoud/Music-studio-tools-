# AI Context — Melody Lab Studio V2.2.2

## Non-Negotiable Constraints
- Keep `namespace = "com.example"`, `applicationId = "com.aistudio.melodylab.krqmtx"`, `compileSdk = 37`, `targetSdk = 37`, and existing `signingConfigs` untouched in `app/build.gradle.kts`.
- Version: `versionCode = 4`, `versionName = "2.2.2"`.
- Tests / CI: Keep `@Config(sdk = [36])` and `app/src/test/resources/robolectric.properties` (`sdk=36`) AND **JDK 21** in `.github/workflows/android-apk.yml` (Robolectric 4.16.1 + API 36 fails on JDK 17 with `DefaultSdkProvider.java:170 UnsupportedOperationException`).
- Zero fabrication: never introduce fake SHA-256 digests in `LocalModelCatalog`, never claim `LOCAL_AI_ACTIVE` while `NATIVE_LLAMA_RUNTIME_AVAILABLE == false`, never claim polyphonic chord ML transcription or AI raster image generation.
- Security: keep `KeystoreSecretVault`, never log secrets, keep TLS-by-default (`CustomApiProviderService.isUrlAllowed`), keep 256 KB max response read, keep `PlanSchemaValidator` as mandatory gate.
- Media: zero-permission Android SAF (`OpenDocument` with persistent read permission for audio, `PickVisualMedia` for cover photos) only.
- Accessibility: `48.dp` minimum touch targets, `testTag`s, `MaterialTheme.colorScheme` tokens.

## Key Coupling Notes
- `DspAudioEngine` guards FX delay lines, sidechain envelope, and reusable scratch buffers with `dspLock` + `sessionEpoch` `AtomicLong`; exposes `sidechainGainReduction` (linear) and `sidechainGainReductionDb` (dB).
- `MelodyLabDatabase` is at **version 3** with non-destructive `MIGRATION_1_2` and `MIGRATION_2_3` (`samples` table).
- `AudioAndMidiExporter.exportTranscribedNotesMidi(...)` exports monophonic Audio-to-MIDI notes directly as Format 1 `.mid`.
- `LocalModelManager.activateModel(modelId)` returns `Pair<Boolean, String>`.
