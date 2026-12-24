# AI Context — Melody Lab Studio V2.3.0

## Non-Negotiable Constraints
- Keep `namespace = "com.example"`, `applicationId = "com.aistudio.melodylab.krqmtx"`, `compileSdk = 37`, `targetSdk = 37`, and existing `signingConfigs` untouched in `app/build.gradle.kts`.
- Version: `versionCode = 5`, `versionName = "2.3.0"`.
- Tests / CI: Keep `@Config(sdk = [36])` and `app/src/test/resources/robolectric.properties` (`sdk=36`) AND **JDK 21** in `.github/workflows/android-apk.yml` (Robolectric 4.16.1 + API 36 fails on JDK 17 with `DefaultSdkProvider.java:170 UnsupportedOperationException`).
- JVM unit test JSON rule: NEVER use `org.json.JSONObject` in pure JVM domain code (throws `RuntimeException` stub on JVM tests). Always use pure-Kotlin **Moshi** (`Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)`).
- Zero fabrication: never introduce fake SHA-256 digests in `LocalModelCatalog`, never claim `LOCAL_AI_ACTIVE` while `NATIVE_LLAMA_RUNTIME_AVAILABLE == false`, never claim polyphonic chord ML transcription, Android MP3/FLAC encoders, or AI raster image generation.
- Security: keep `KeystoreSecretVault` (incl. `gemini_direct_api_key` and `freesound_api_token` aliases), never log secrets, keep TLS-by-default (`CustomApiProviderService.isUrlAllowed`), keep 256 KB max response read, keep `PlanSchemaValidator` as mandatory gate.
- Media: zero-permission Android SAF (`OpenDocument` with persistent read permission for audio, `PickVisualMedia` for cover photos) only.
- Accessibility: `48.dp` minimum touch targets, `testTag`s, `MaterialTheme.colorScheme` tokens.

## Key Coupling Notes (V2.3.0)
- `DspAudioEngine` guards FX delay lines, SVF filter states, sidechain envelope, and reusable scratch buffers with `dspLock` + `sessionEpoch` `AtomicLong`; exposes `sidechainGainReduction` (linear), `sidechainGainReductionDb` (dB), and `renderStepStereoFloats(...)` (shared by 16/24-bit WAV loop, arrangement, and stem exports).
- `SynthPresetLibrary` supplies 16 procedural presets; new fields on `SynthPreset` (`filterType`, `unisonVoices`), `CustomAiProvider` (`maxTokens`, `lastLatencyMs`, `discoveredModels`), and `AudioSampleItem` (provenance/licensing/cache) are all defaulted for seamless Room v3 JSON backward compatibility.
- `CompositionVariantGenerator` preserves locked tracks and locked drum rows when generating multi-direction proposals; `MusicTheory.validateHarmonicCoherence` and `quantizeProjectToScale` back the `Fix Key` workflow.
- `GeminiDirectClient` (pure-Kotlin Moshi, zero Firebase dependency) and `CustomApiProviderService` (with `discoverModels`) feed `AiMusicDirector` across all 7 `AiRoutingMode` values (`OFFLINE`, `LOCAL_FIRST`, `CLOUD_FIRST`, `BEST_AVAILABLE`, `ONLINE`, `HYBRID`, `MANUAL`).
- `FreesoundCatalogClient` (pure-Kotlin Moshi) searches Freesound API v2 with license filtering and caches previews inside `context.cacheDir/sample_cache` (8 MB cap).
- `MelodyLabDatabase` remains at **version 3** with non-destructive `MIGRATION_1_2` and `MIGRATION_2_3` (`samples` table).
- `LocalModelManager.activateModel(modelId)` returns `Pair<Boolean, String>` and strictly blocks activation while `NATIVE_LLAMA_RUNTIME_AVAILABLE == false`.
