# AI Context — Melody Lab Studio V2.1

## Non-Negotiable Constraints
- Keep `namespace = "com.example"`, `applicationId = "com.aistudio.melodylab.krqmtx"`, and existing `signingConfigs` untouched in `app/build.gradle.kts`.
- Zero fabrication: never re-introduce fake SHA-256 digests in `LocalModelCatalog`, never claim `LOCAL_AI_ACTIVE` while `NATIVE_LLAMA_RUNTIME_AVAILABLE == false`, never claim polyphonic chord ML transcription.
- Security: keep `KeystoreSecretVault`, never log secrets, keep TLS-by-default (`CustomApiProviderService.isUrlAllowed`), keep 256 KB max response read, keep `PlanSchemaValidator` as mandatory gate for all AI-generated plans.
- Media: zero-permission Android SAF (`OpenDocument` for audio, `PickVisualMedia` for cover photos) only.
- Accessibility: `48.dp` minimum touch targets (`androidx.compose.material3.minimumInteractiveComponentSize`), `testTag`s, `MaterialTheme.colorScheme` tokens.

## Key Coupling Notes
- `LocalModelManager.activateModel(modelId)` returns `Pair<Boolean, String>`.
- `DspAudioEngine` exposes `activeChainSlot`, `activeArrangementLabel`, `peakLevel`, and `isClipping` `StateFlow`s.
- `AudioFileDecoder.decodeUriToMonoPcm(context, uri)` feeds `AudioToMidiAnalyzer.analyzeFullReport(...)`.
