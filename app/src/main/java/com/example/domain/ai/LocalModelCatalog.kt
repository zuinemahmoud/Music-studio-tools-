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
 * INTEGRITY POLICY (V2.1 Honest Audit):
 * - NEVER invent placeholder SHA-256 hashes.
 * - Until an upstream HuggingFace LFS SHA-256 digest is verified and pinned in code,
 *   [LocalLlmModelSpec.expectedSha256] stays empty and [LocalLlmModelSpec.hasVerifiedOfficialSha256]
 *   is false, so [LocalModelManager] will NEVER display "SHA-256 Verified" falsely.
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
            runtime = "llama.cpp ARM64 (Not bundled)",
            estimatedRamMb = 260,
            license = "Apache-2.0",
            officialSource = "huggingface.co/HuggingFaceTB/SmolLM2-135M-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-135M-Instruct-GGUF/resolve/main/smollm2-135m-instruct-q4_k_m.gguf",
            expectedSha256 = "", // Official upstream LFS digest not pinned yet; do not fake
            recommendedRole = AiRole.DECISION_ENGINE,
            description = "Ultra-lightweight Decision Engine target for 4 GB RAM Android phones.",
            hasVerifiedOfficialSha256 = false,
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
            runtime = "llama.cpp ARM64 (Not bundled)",
            estimatedRamMb = 490,
            license = "Apache-2.0",
            officialSource = "huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF/resolve/main/smollm2-360m-instruct-q4_k_m.gguf",
            expectedSha256 = "",
            recommendedRole = AiRole.CREATIVE_ASSISTANT,
            description = "Fast on-device Creative Assistant balancing melody/chord proposals and RAM safety.",
            hasVerifiedOfficialSha256 = false,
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
            runtime = "llama.cpp ARM64 (Not bundled)",
            estimatedRamMb = 680,
            license = "Apache-2.0",
            officialSource = "huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            expectedSha256 = "",
            recommendedRole = AiRole.MUSIC_PLANNER,
            description = "Recommended Music Planner target under 400 MB for structured JSON output.",
            hasVerifiedOfficialSha256 = false,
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
            runtime = "llama.cpp ARM64 (Not bundled)",
            estimatedRamMb = 980,
            license = "Apache-2.0",
            officialSource = "huggingface.co/TheBloke/TinyLlama-1.1B-Chat-v1.0-GGUF",
            downloadUrl = "https://huggingface.co/TheBloke/TinyLlama-1.1B-Chat-v1.0-GGUF/resolve/main/tinyllama-1.1b-chat-v1.0.Q4_K_M.gguf",
            expectedSha256 = "",
            recommendedRole = AiRole.CREATIVE_ASSISTANT,
            description = "1.1B chat model target fitting safely under 900 MB; suited for 6 GB+ RAM devices.",
            hasVerifiedOfficialSha256 = false,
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
            runtime = "llama.cpp ARM64 (Not bundled)",
            estimatedRamMb = 1150,
            license = "Llama 3.2 Community",
            officialSource = "huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            expectedSha256 = "",
            recommendedRole = AiRole.MUSIC_PLANNER,
            description = "High-quality multilingual instruction planner (~808 MB); requires >= 6 GB device RAM.",
            hasVerifiedOfficialSha256 = false,
        ),
    )

    fun downloadableModels(source: List<LocalLlmModelSpec> = allCatalogEntries): List<LocalLlmModelSpec> {
        return source.filter { isPackageAllowed(it.sizeBytes) }
    }

    fun isPackageAllowed(packageBytes: Long): Boolean {
        return packageBytes in 1L..HARD_CAP_BYTES
    }
}
