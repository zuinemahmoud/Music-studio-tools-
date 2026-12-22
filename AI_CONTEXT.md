# AI Context — Melody Lab Studio V2

- **Package / Namespace**: `com.example` (kept stable for R class & directories).
- **Application ID**: `com.aistudio.melodylab.krqmtx`.
- **Firebase Project**: `gen-lang-client-0314326707` (Firebase AI Logic + App Check configured in `MainActivity.onCreate()` before Compose).
- **Key Guardrails**:
  1. Never fake native C++ `llama.cpp` inference or polyphonic Audio-to-MIDI transcription.
  2. Never store or log API keys in plaintext — always route secrets through `KeystoreSecretVault`.
  3. All LLM/AI JSON plans must pass `PlanSchemaValidator` (accepts `schemaVersion` 1..2).
  4. Never modify `debug.keystore`, `signingConfigs`, or `gradle/wrapper/gradle-wrapper.jar` manually.
  5. Keep `48.dp` minimum touch targets (`androidx.compose.material3.minimumInteractiveComponentSize`), `testTag`s, and `MaterialTheme.colorScheme` tokens.
