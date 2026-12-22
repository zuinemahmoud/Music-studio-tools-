# AI_CONTEXT — Melody Lab Studio

- **Platform**: Android (Kotlin, Jetpack Compose, Material 3, Room 2.7, DataStore 1.1.7, OkHttp, Moshi, Firebase AI Logic)
- **Package / Application ID**: `com.aistudio.melodylab.krqmtx` (namespace `com.example` preserved for template compatibility)
- **Architecture**: MVVM + Clean Separation (`domain/model`, `domain/music`, `domain/ai`, `domain/audio`, `data/db`, `data/preferences`, `ui/screens`, `ui/components`, `ui/theme`)
- **Primary Security Invariant**: No LLM output or raw JSON ever executes arbitrary code or directly mutates DSP audio state without passing `PlanSchemaValidator.validateJson(...)`.
- **Model Size Policy**: Target `<= 900,000,000` bytes; absolute hard cap `<= 1,000,000,000` bytes enforced in `LocalModelCatalog` and `LocalModelManager`.
- **4 GB RAM Protection**: Single active model policy, `SAMPLE_RATE = 22050` Hz PCM synthesis off the UI thread.
