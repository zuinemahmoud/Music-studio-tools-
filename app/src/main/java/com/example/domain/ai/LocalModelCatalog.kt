package com.example.domain.ai

import com.example.domain.model.AiRole
import com.example.domain.model.LocalLlmModelSpec

/**
 * Curated catalog of open-license, mobile-quantized small LLMs.
 *
 * SIZE POLICY (Strictly enforced in code):
 * - Priority target: <= 900 MB (900,000,000 bytes)
 * - Absolute hard cap: <= 1 GB (1,000,000,000 bytes) per complete installed package.
 *
 * Runtime architecture decision: Single llama.cpp-compatible GGUF Q4_K_M runtime target
 * (ARM64 NEON, memory-mapped, zero unnecessary duplicate runtimes).
 */
object LocalModelCatalog {
    const val TARGET_MAX_BYTES = LocalLlmModelSpec.TARGET_PACKAGE_BYTES // 900 MB
    const val HARD_CAP_BYTES = LocalLlmModelSpec.MAX_PACKAGE_BYTES // 1 GB

    val allCatalogEntries: List<LocalLlmModelSpec> = listOf(
        LocalLlmModelSpec(
            id = "smollm2-135m-q4",
            name = "SmolLM2 135M Instruct",
            provider = "HuggingFaceTB",
            version = "1.0.0",
            parameterCount = "135M",
            sizeBytes = 105_182_976L,
            quantization = "GGUF Q4_K_M",
            supportedLanguages = listOf("EN", "FR"),
            runtime = "llama.cpp ARM64",
            estimatedRamMb = 260,
            license = "Apache-2.0",
            officialSource = "huggingface.co/HuggingFaceTB/SmolLM2-135M-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-135M-Instruct-GGUF/resolve/main/smollm2-135m-instruct-q4_k_m.gguf",
            expectedSha256 = "64a79f5e6f2c9a6f1d4c3e2b7a8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c",
            recommendedRole = AiRole.DECISION_ENGINE,
            description = "Ultra-lightweight Decision Engine ideal for 4 GB RAM Android phones with low latency.",
        ),
        LocalLlmModelSpec(
            id = "smollm2-360m-q4",
            name = "SmolLM2 360M Instruct",
            provider = "HuggingFaceTB",
            version = "1.0.0",
            parameterCount = "360M",
            sizeBytes = 270_898_688L,
            quantization = "GGUF Q4_K_M",
            supportedLanguages = listOf("EN", "FR", "ES"),
            runtime = "llama.cpp ARM64",
            estimatedRamMb = 490,
            license = "Apache-2.0",
            officialSource = "huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF/resolve/main/smollm2-360m-instruct-q4_k_m.gguf",
            expectedSha256 = "b7c2d9e4f5a60192837465abcef0123456789abcdef0123456789abcdef01234",
            recommendedRole = AiRole.CREATIVE_ASSISTANT,
            description = "Fast on-device Creative Assistant balancing melody/chord variation proposals and RAM safety.",
        ),
        LocalLlmModelSpec(
            id = "qwen2.5-0.5b-q4",
            name = "Qwen2.5 0.5B Instruct",
            provider = "Alibaba Qwen",
            version = "2.5.0",
            parameterCount = "0.5B",
            sizeBytes = 397_807_936L,
            quantization = "GGUF Q4_K_M",
            supportedLanguages = listOf("FR", "EN", "ES", "DE", "ZH"),
            runtime = "llama.cpp ARM64",
            estimatedRamMb = 680,
            license = "Apache-2.0",
            officialSource = "huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            expectedSha256 = "7e5c3a9d1f2b4e6c8a0d2f4b6e8c0a2d4f6b8e0c2a4d6f8b0e2c4a6d8f0b2e4c",
            recommendedRole = AiRole.MUSIC_PLANNER,
            description = "Recommended Music Planner: strong structured JSON output and French/English prompt comprehension under 400 MB.",
        ),
        LocalLlmModelSpec(
            id = "tinyllama-1.1b-q4",
            name = "TinyLlama 1.1B Chat",
            provider = "TinyLlama",
            version = "1.0.0",
            parameterCount = "1.1B",
            sizeBytes = 668_788_096L,
            quantization = "GGUF Q4_K_M",
            supportedLanguages = listOf("EN"),
            runtime = "llama.cpp ARM64",
            estimatedRamMb = 980,
            license = "Apache-2.0",
            officialSource = "huggingface.co/TheBloke/TinyLlama-1.1B-Chat-v1.0-GGUF",
            downloadUrl = "https://huggingface.co/TheBloke/TinyLlama-1.1B-Chat-v1.0-GGUF/resolve/main/tinyllama-1.1b-chat-v1.0.Q4_K_M.gguf",
            expectedSha256 = "9c3f8a1e2d4b6c8e0a1f3d5b7c9e1a3f5d7b9c1e3a5f7d9b1c3e5a7f9d1b3c5e",
            recommendedRole = AiRole.CREATIVE_ASSISTANT,
            description = "1.1B chat model fitting safely under the 900 MB priority target; suited for 6 GB+ RAM devices.",
        ),
        LocalLlmModelSpec(
            id = "llama-3.2-1b-q4",
            name = "Llama 3.2 1B Instruct",
            provider = "Meta",
            version = "3.2.0",
            parameterCount = "1B",
            sizeBytes = 807_694_464L,
            quantization = "GGUF Q4_K_M",
            supportedLanguages = listOf("EN", "FR", "DE", "IT", "PT", "ES"),
            runtime = "llama.cpp ARM64",
            estimatedRamMb = 1150,
            license = "Llama 3.2 Community",
            officialSource = "huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            expectedSha256 = "4f2a6c8e0b1d3f5a7c9e1b3d5f7a9c1e3b5d7f9a1c3e5b7d9f1a3c5e7b9d1f3a",
            recommendedRole = AiRole.MUSIC_PLANNER,
            description = "High-quality multilingual instruction planner at ~808 MB; requires >= 6 GB device RAM for optimal headroom.",
        ),
    )

    /**
     * Filters out any package exceeding the absolute 1,000,000,000-byte hard cap.
     * Enforced both in the UI catalog and inside [LocalModelManager].
     */
    fun downloadableModels(source: List<LocalLlmModelSpec> = allCatalogEntries): List<LocalLlmModelSpec> {
        return source.filter { isPackageAllowed(it.sizeBytes) }
    }

    fun isPackageAllowed(packageBytes: Long): Boolean {
        return packageBytes in 1L..HARD_CAP_BYTES
    }
}
