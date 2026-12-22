package com.example.domain.ai

import android.app.ActivityManager
import android.content.Context
import com.example.domain.model.DeviceMemoryTelemetry
import com.example.domain.model.LocalLlmModelSpec
import com.example.domain.model.LocalModelDownloadStatus
import com.example.domain.model.LocalModelRuntimeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class DigestVerificationResult {
    MATCH,
    MISMATCH,
    OFFICIAL_HASH_UNAVAILABLE,
}

/**
 * Real HTTP download manager, strict SHA-256 verifier, package-size enforcer,
 * and honest native-runtime gatekeeper for on-device LLMs.
 *
 * V2.1 Security & Honesty Guarantees:
 * - NEVER marks `sha256Verified = true` simply because a file exists on disk.
 * - Compares `actualSha256` against `expectedSha256` strictly when pinned.
 * - Refuses to mark a model as `ACTIVE` / `LOCAL AI ACTIVE` unless BOTH integrity
 *   is officially verified AND the native llama.cpp ARM64 runtime is actually loaded.
 * - Re-verifies installed files on restart asynchronously.
 */
class LocalModelManager(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadJobs = mutableMapOf<String, Job>()

    private val modelsDir: File
        get() = File(context.filesDir, "local_llm_models").apply { mkdirs() }

    private val _models = MutableStateFlow<List<LocalModelRuntimeState>>(emptyList())
    val models: StateFlow<List<LocalModelRuntimeState>> = _models.asStateFlow()

    private val _memoryTelemetry = MutableStateFlow(readDeviceMemory())
    val memoryTelemetry: StateFlow<DeviceMemoryTelemetry> = _memoryTelemetry.asStateFlow()

    private val _activeModelId = MutableStateFlow<String?>(null)
    val activeModelId: StateFlow<String?> = _activeModelId.asStateFlow()

    val isNativeRuntimeBundled: Boolean = NATIVE_LLAMA_RUNTIME_AVAILABLE

    init {
        refreshCatalogState()
    }

    fun refreshCatalogState(savedActiveId: String? = _activeModelId.value) {
        val mem = readDeviceMemory()
        _memoryTelemetry.value = mem
        val catalog = LocalModelCatalog.downloadableModels()
        val toReverify = mutableListOf<String>()

        _models.value = catalog.map { spec ->
            val partFile = File(modelsDir, "${spec.id}.gguf.part")
            val installedFile = File(modelsDir, "${spec.id}.gguf")
            val compat = compatibilityLabel(spec, mem)
            when {
                installedFile.exists() && LocalModelCatalog.isPackageAllowed(installedFile.length()) -> {
                    toReverify.add(spec.id)
                    LocalModelRuntimeState(
                        spec = spec,
                        status = LocalModelDownloadStatus.INSTALLED,
                        downloadedBytes = installedFile.length(),
                        progressFraction = 1f,
                        sha256Verified = false, // Never assume verified merely because file exists!
                        integrityStatusLabel = if (spec.hasVerifiedOfficialSha256) "Pending SHA-256 check" else "Unverified (no official hash pinned)",
                        nativeRuntimeReady = isNativeRuntimeBundled,
                        localFilePath = installedFile.absolutePath,
                        deviceCompatibility = compat,
                    )
                }
                installedFile.exists() && !LocalModelCatalog.isPackageAllowed(installedFile.length()) -> {
                    LocalModelRuntimeState(
                        spec = spec,
                        status = LocalModelDownloadStatus.BLOCKED_OVER_LIMIT,
                        downloadedBytes = installedFile.length(),
                        sha256Verified = false,
                        integrityStatusLabel = "Blocked (>1 GB cap)",
                        errorMessage = "Installed file exceeds 1 GB hard cap.",
                        deviceCompatibility = compat,
                    )
                }
                partFile.exists() && partFile.length() > 0L -> {
                    LocalModelRuntimeState(
                        spec = spec,
                        status = LocalModelDownloadStatus.PAUSED,
                        downloadedBytes = partFile.length(),
                        progressFraction = (partFile.length().toFloat() / spec.sizeBytes.toFloat()).coerceIn(0f, 0.99f),
                        integrityStatusLabel = "Download paused",
                        localFilePath = partFile.absolutePath,
                        deviceCompatibility = compat,
                    )
                }
                else -> LocalModelRuntimeState(
                    spec = spec,
                    status = LocalModelDownloadStatus.NOT_DOWNLOADED,
                    integrityStatusLabel = if (isNativeRuntimeBundled) "Ready to download" else "Runtime pending (llama.cpp)",
                    nativeRuntimeReady = isNativeRuntimeBundled,
                    deviceCompatibility = compat,
                )
            }
        }
        // Honest policy: never restore ACTIVE state unless runtime is genuinely bundled
        _activeModelId.value = if (isNativeRuntimeBundled) savedActiveId else null

        // Re-verify existing installed files on startup
        toReverify.forEach { id -> verifyInstalledModel(id) }
    }

    fun readDeviceMemory(): DeviceMemoryTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalMb = (info.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)
        val availMb = (info.availMem / (1024L * 1024L)).toInt().coerceAtLeast(256)
        val runtime = Runtime.getRuntime()
        val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()
        val heapMaxMb = (runtime.maxMemory() / (1024L * 1024L)).toInt().coerceAtLeast(128)
        val lowRam = totalMb <= 4400 || (am?.isLowRamDevice == true)
        val safeBudget = (availMb * 0.45f).toInt().coerceAtLeast(256)
        return DeviceMemoryTelemetry(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            appHeapUsedMb = heapUsedMb,
            appHeapMaxMb = heapMaxMb,
            isLowRamDevice = lowRam,
            safeBudgetForLlmMb = safeBudget,
        )
    }

    private fun compatibilityLabel(spec: LocalLlmModelSpec, mem: DeviceMemoryTelemetry): String {
        return when {
            !LocalModelCatalog.isPackageAllowed(spec.sizeBytes) -> "Blocked (>1 GB)"
            !isNativeRuntimeBundled -> "Runtime Pending"
            spec.estimatedRamMb <= mem.safeBudgetForLlmMb -> "Optimal"
            spec.estimatedRamMb <= (mem.totalRamMb * 0.45f) -> "Low-RAM Mode"
            else -> "Tight RAM (${spec.estimatedRamMb} MB)"
        }
    }

    fun startOrResumeDownload(modelId: String) {
        val state = _models.value.firstOrNull { it.spec.id == modelId } ?: return
        val spec = state.spec

        if (!LocalModelCatalog.isPackageAllowed(spec.sizeBytes)) {
            updateState(modelId) {
                it.copy(
                    status = LocalModelDownloadStatus.BLOCKED_OVER_LIMIT,
                    integrityStatusLabel = "Blocked (>1 GB)",
                    errorMessage = "Blocked: package exceeds 1,000,000,000-byte hard limit.",
                )
            }
            return
        }

        if (downloadJobs[modelId]?.isActive == true) return
        val partFile = File(modelsDir, "${spec.id}.gguf.part")
        val finalFile = File(modelsDir, "${spec.id}.gguf")

        val job = scope.launch {
            try {
                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                val requestBuilder = Request.Builder().url(spec.downloadUrl)
                if (existingBytes > 0L) {
                    requestBuilder.addHeader("Range", "bytes=$existingBytes-")
                }
                updateState(modelId) {
                    it.copy(
                        status = LocalModelDownloadStatus.DOWNLOADING,
                        downloadedBytes = existingBytes,
                        integrityStatusLabel = "Downloading...",
                        errorMessage = null,
                    )
                }

                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        updateState(modelId) {
                            it.copy(
                                status = LocalModelDownloadStatus.ERROR,
                                errorMessage = "Download failed (HTTP ${response.code}).",
                            )
                        }
                        return@launch
                    }

                    val body = response.body ?: throw IllegalStateException("Empty HTTP body")
                    val contentLen = body.contentLength()
                    val totalExpected = when {
                        response.code == 206 && contentLen > 0L -> existingBytes + contentLen
                        contentLen > 0L -> contentLen
                        else -> spec.sizeBytes
                    }

                    if (!LocalModelCatalog.isPackageAllowed(totalExpected)) {
                        partFile.delete()
                        updateState(modelId) {
                            it.copy(
                                status = LocalModelDownloadStatus.BLOCKED_OVER_LIMIT,
                                downloadedBytes = 0L,
                                progressFraction = 0f,
                                errorMessage = "Server reported ${totalExpected / 1_000_000} MB, exceeding 1 GB hard limit.",
                            )
                        }
                        return@launch
                    }

                    val append = (response.code == 206 && existingBytes > 0L)
                    RandomAccessFile(partFile, "rw").use { raf ->
                        if (append) raf.seek(existingBytes) else raf.setLength(0L)
                        var downloaded = if (append) existingBytes else 0L
                        val buffer = ByteArray(16 * 1024)
                        var lastReportTime = System.currentTimeMillis()
                        var bytesSinceReport = 0L

                        body.byteStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                downloaded += read
                                bytesSinceReport += read
                                if (!LocalModelCatalog.isPackageAllowed(downloaded)) {
                                    throw SecurityException("Package exceeded 1 GB hard cap during download.")
                                }
                                raf.write(buffer, 0, read)
                                val now = System.currentTimeMillis()
                                if (now - lastReportTime >= 250L) {
                                    val speed = ((bytesSinceReport * 1000L) / (now - lastReportTime).coerceAtLeast(1L))
                                    val prog = (downloaded.toFloat() / totalExpected.toFloat()).coerceIn(0f, 0.99f)
                                    updateState(modelId) {
                                        it.copy(downloadedBytes = downloaded, progressFraction = prog, speedBytesPerSec = speed)
                                    }
                                    lastReportTime = now
                                    bytesSinceReport = 0L
                                }
                            }
                        }
                    }
                }

                updateState(modelId) {
                    it.copy(status = LocalModelDownloadStatus.VERIFYING, progressFraction = 1f, speedBytesPerSec = 0L, integrityStatusLabel = "Computing SHA-256...")
                }
                val actualHash = computeSha256(partFile)
                val finalSize = partFile.length()
                if (!LocalModelCatalog.isPackageAllowed(finalSize)) {
                    partFile.delete()
                    updateState(modelId) {
                        it.copy(status = LocalModelDownloadStatus.BLOCKED_OVER_LIMIT, errorMessage = "Installed file exceeds 1 GB hard cap; deleted.")
                    }
                    return@launch
                }

                val check = verifyDigestMatch(actualHash, spec.expectedSha256)
                if (check == DigestVerificationResult.MISMATCH) {
                    partFile.delete()
                    updateState(modelId) {
                        it.copy(
                            status = LocalModelDownloadStatus.ERROR,
                            sha256Verified = false,
                            actualSha256 = actualHash,
                            integrityStatusLabel = "SHA-256 MISMATCH (Deleted)",
                            errorMessage = "Integrity check failed: computed hash does not match official digest.",
                        )
                    }
                    return@launch
                }

                if (finalFile.exists()) finalFile.delete()
                partFile.renameTo(finalFile)
                val verified = check == DigestVerificationResult.MATCH
                updateState(modelId) {
                    it.copy(
                        status = LocalModelDownloadStatus.INSTALLED,
                        downloadedBytes = finalSize,
                        progressFraction = 1f,
                        sha256Verified = verified,
                        actualSha256 = actualHash,
                        integrityStatusLabel = if (verified) "SHA-256 Verified" else "Hash computed (no official digest pinned)",
                        localFilePath = finalFile.absolutePath,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateState(modelId) {
                    it.copy(
                        status = LocalModelDownloadStatus.ERROR,
                        speedBytesPerSec = 0L,
                        errorMessage = e.localizedMessage ?: "Download error.",
                    )
                }
            }
        }
        downloadJobs[modelId] = job
    }

    fun pauseDownload(modelId: String) {
        downloadJobs[modelId]?.cancel()
        downloadJobs.remove(modelId)
        val partFile = File(modelsDir, "$modelId.gguf.part")
        updateState(modelId) {
            it.copy(
                status = LocalModelDownloadStatus.PAUSED,
                downloadedBytes = if (partFile.exists()) partFile.length() else it.downloadedBytes,
                speedBytesPerSec = 0L,
                integrityStatusLabel = "Paused",
            )
        }
    }

    fun cancelDownload(modelId: String) {
        downloadJobs[modelId]?.cancel()
        downloadJobs.remove(modelId)
        File(modelsDir, "$modelId.gguf.part").delete()
        updateState(modelId) {
            it.copy(
                status = LocalModelDownloadStatus.NOT_DOWNLOADED,
                downloadedBytes = 0L,
                progressFraction = 0f,
                speedBytesPerSec = 0L,
                integrityStatusLabel = "Not downloaded",
                errorMessage = null,
            )
        }
    }

    fun verifyInstalledModel(modelId: String) {
        val file = File(modelsDir, "$modelId.gguf")
        if (!file.exists()) {
            updateState(modelId) { it.copy(status = LocalModelDownloadStatus.ERROR, sha256Verified = false, errorMessage = "Model file missing.") }
            return
        }
        scope.launch {
            updateState(modelId) { it.copy(status = LocalModelDownloadStatus.VERIFYING, integrityStatusLabel = "Checking SHA-256...") }
            val actualHash = computeSha256(file)
            val okSize = LocalModelCatalog.isPackageAllowed(file.length())
            val spec = _models.value.firstOrNull { it.spec.id == modelId }?.spec
            val match = verifyDigestMatch(actualHash, spec?.expectedSha256.orEmpty())
            updateState(modelId) {
                when {
                    !okSize -> it.copy(
                        status = LocalModelDownloadStatus.BLOCKED_OVER_LIMIT,
                        sha256Verified = false,
                        actualSha256 = actualHash,
                        integrityStatusLabel = "Blocked (>1 GB cap)",
                        errorMessage = "File violates 1 GB hard cap.",
                    )
                    match == DigestVerificationResult.MISMATCH -> it.copy(
                        status = LocalModelDownloadStatus.ERROR,
                        sha256Verified = false,
                        actualSha256 = actualHash,
                        integrityStatusLabel = "SHA-256 MISMATCH",
                        errorMessage = "Computed digest does not match official expected SHA-256.",
                    )
                    match == DigestVerificationResult.MATCH -> it.copy(
                        status = if (_activeModelId.value == modelId && isNativeRuntimeBundled) LocalModelDownloadStatus.ACTIVE else LocalModelDownloadStatus.INSTALLED,
                        sha256Verified = true,
                        actualSha256 = actualHash,
                        integrityStatusLabel = "SHA-256 Verified",
                        errorMessage = null,
                    )
                    else -> it.copy(
                        status = LocalModelDownloadStatus.INSTALLED,
                        sha256Verified = false,
                        actualSha256 = actualHash,
                        integrityStatusLabel = "Unverified (no official hash pinned)",
                        errorMessage = null,
                    )
                }
            }
        }
    }

    /**
     * Strictly blocks activation unless:
     * 1. Native llama.cpp ARM64 runtime is actually bundled.
     * 2. Official SHA-256 verification passed.
     * 3. Package fits under 1 GB hard cap.
     */
    fun activateModel(modelId: String): Pair<Boolean, String> {
        val target = _models.value.firstOrNull { it.spec.id == modelId }
            ?: return false to "Model not found."
        if (!isNativeRuntimeBundled) {
            return false to "Native llama.cpp ARM64 runtime is not bundled in this APK. Use Custom OpenAI-compatible APIs or the deterministic offline engine."
        }
        if (target.status != LocalModelDownloadStatus.INSTALLED && target.status != LocalModelDownloadStatus.ACTIVE) {
            return false to "Download and verify the model first."
        }
        if (!target.sha256Verified) {
            return false to "Cannot activate unverified model: official SHA-256 digest mismatch or missing."
        }
        if (!LocalModelCatalog.isPackageAllowed(target.spec.sizeBytes)) {
            return false to "Package exceeds 1 GB hard cap."
        }

        _activeModelId.value = modelId
        val mem = readDeviceMemory()
        _memoryTelemetry.value = mem
        _models.update { list ->
            list.map { item ->
                when {
                    item.spec.id == modelId -> item.copy(
                        status = LocalModelDownloadStatus.ACTIVE,
                        measuredRamMb = estimateActiveRamMb(item.spec),
                    )
                    item.status == LocalModelDownloadStatus.ACTIVE -> item.copy(
                        status = LocalModelDownloadStatus.INSTALLED,
                        measuredRamMb = null,
                    )
                    else -> item
                }
            }
        }
        return true to "Activated ${target.spec.name}."
    }

    fun deactivateModel(modelId: String) {
        if (_activeModelId.value == modelId) _activeModelId.value = null
        updateState(modelId) {
            if (it.status == LocalModelDownloadStatus.ACTIVE) {
                it.copy(status = LocalModelDownloadStatus.INSTALLED, measuredRamMb = null)
            } else it
        }
        System.gc()
        _memoryTelemetry.value = readDeviceMemory()
    }

    fun deleteModel(modelId: String) {
        cancelDownload(modelId)
        File(modelsDir, "$modelId.gguf").delete()
        if (_activeModelId.value == modelId) _activeModelId.value = null
        updateState(modelId) {
            it.copy(
                status = LocalModelDownloadStatus.NOT_DOWNLOADED,
                downloadedBytes = 0L,
                progressFraction = 0f,
                speedBytesPerSec = 0L,
                sha256Verified = false,
                integrityStatusLabel = "Not downloaded",
                actualSha256 = null,
                localFilePath = null,
                measuredRamMb = null,
                errorMessage = null,
            )
        }
    }

    private fun estimateActiveRamMb(spec: LocalLlmModelSpec): Int {
        val mem = readDeviceMemory()
        return (mem.appHeapUsedMb + (spec.estimatedRamMb * 0.55f).toInt()).coerceAtMost(mem.totalRamMb)
    }

    private fun updateState(modelId: String, transform: (LocalModelRuntimeState) -> LocalModelRuntimeState) {
        _models.update { list ->
            list.map { if (it.spec.id == modelId) transform(it) else it }
        }
    }

    companion object {
        // Honestly reflects whether native C++ llama.cpp JNI .so is compiled into this APK
        const val NATIVE_LLAMA_RUNTIME_AVAILABLE = false

        fun verifyDigestMatch(actualSha256: String, expectedSha256: String): DigestVerificationResult {
            val expected = expectedSha256.trim()
            if (expected.isEmpty() || !expected.matches(Regex("^[a-fA-F0-9]{64}$"))) {
                return DigestVerificationResult.OFFICIAL_HASH_UNAVAILABLE
            }
            return if (actualSha256.trim().equals(expected, ignoreCase = true)) {
                DigestVerificationResult.MATCH
            } else {
                DigestVerificationResult.MISMATCH
            }
        }

        fun computeSha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buffer = ByteArray(8192)
                var read = fis.read(buffer)
                while (read != -1) {
                    md.update(buffer, 0, read)
                    read = fis.read(buffer)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
