package com.example.domain.audio

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class FreesoundSampleResult(
    val id: String,
    val name: String,
    val author: String,
    val license: String,
    val sourceUrl: String,
    val previewUrl: String,
    val durationSec: Double,
    val tags: List<String>,
    val commercialAllowed: Boolean,
    val attributionRequired: Boolean,
)

data class FreesoundSearchOutcome(
    val ok: Boolean,
    val results: List<FreesoundSampleResult> = emptyList(),
    val errorMessage: String? = null,
)

/**
 * Official Freesound API v2 client for legal, license-aware online sample discovery.
 *
 * Uses pure-Kotlin Moshi JSON parsing so Android runtime and JVM unit tests execute
 * identically. Requires an optional user-supplied Freesound API token stored in Android
 * Keystore. Preserves full attribution/license provenance (CC0, CC-BY, CC-BY-NC) and
 * caches preview audio safely inside private `context.cacheDir/sample_cache`.
 */
class FreesoundCatalogClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build(),
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    suspend fun searchSamples(
        apiKey: String,
        query: String,
        licenseFilter: String = "ALL", // ALL, CC0, ATTRIBUTION
        maxDurationSec: Int = 15,
        pageSize: Int = 12,
    ): FreesoundSearchOutcome = withContext(Dispatchers.IO) {
        val token = apiKey.trim()
        if (token.isBlank()) {
            return@withContext FreesoundSearchOutcome(
                ok = false,
                errorMessage = "Configure a free Freesound API token to search the online catalog.",
            )
        }
        val cleanQuery = query.trim().ifBlank { "deep house loop" }
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val licenseClause = when (licenseFilter.uppercase()) {
            "CC0" -> " license:\"Creative Commons 0\""
            "ATTRIBUTION" -> " license:\"Attribution\""
            else -> ""
        }
        val filterParam = URLEncoder.encode("duration:[0.2 TO $maxDurationSec]$licenseClause", "UTF-8")
        val fields = "id,name,username,license,url,previews,duration,tags"
        val url = "https://freesound.org/apiv2/search/text/?query=$encoded&filter=$filterParam&fields=$fields&page_size=${pageSize.coerceIn(1, 25)}&token=$token"

        val req = Request.Builder().url(url).get().build()
        try {
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = when (resp.code) {
                        401, 403 -> "Invalid Freesound API token (HTTP ${resp.code})."
                        429 -> "Freesound rate limit reached (HTTP 429)."
                        else -> "Freesound HTTP ${resp.code}."
                    }
                    return@withContext FreesoundSearchOutcome(ok = false, errorMessage = msg)
                }
                FreesoundSearchOutcome(ok = true, results = parseSearchJson(bodyStr))
            }
        } catch (e: Exception) {
            FreesoundSearchOutcome(
                ok = false,
                errorMessage = e.localizedMessage ?: "Network error contacting Freesound.",
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseSearchJson(rawJson: String): List<FreesoundSampleResult> {
        val root = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return emptyList()
        val arr = root["results"] as? List<*> ?: return emptyList()
        val results = mutableListOf<FreesoundSampleResult>()
        for (entry in arr) {
            val obj = entry as? Map<String, Any?> ?: continue
            val rawId = obj["id"] ?: continue
            val id = when (rawId) {
                is Number -> rawId.toLong().toString()
                else -> rawId.toString().trim()
            }.ifBlank { continue }
            val name = (obj["name"] as? String)?.trim().orEmpty().ifBlank { "Sample $id" }
            val author = (obj["username"] as? String)?.trim().orEmpty().ifBlank { "Unknown" }
            val licenseRaw = (obj["license"] as? String)?.trim().orEmpty()
            val licenseLabel = simplifyLicense(licenseRaw)
            val commercialAllowed = !licenseRaw.contains("noncommercial", ignoreCase = true) &&
                !licenseRaw.contains("by-nc", ignoreCase = true) &&
                !licenseRaw.contains("sampling", ignoreCase = true)
            val attributionRequired = !licenseRaw.contains("publicdomain/zero", ignoreCase = true) &&
                !licenseLabel.startsWith("CC0", ignoreCase = true)
            val sourceUrl = (obj["url"] as? String)?.trim().orEmpty().ifBlank { "https://freesound.org/s/$id/" }
            val previews = obj["previews"] as? Map<String, Any?>
            val previewUrl = (previews?.get("preview-hq-mp3") as? String).orEmpty()
                .ifBlank { (previews?.get("preview-lq-mp3") as? String).orEmpty() }
            if (previewUrl.isBlank()) continue
            val durationSec = ((obj["duration"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
            val tags = (obj["tags"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                ?.take(6)
                .orEmpty()
            results.add(
                FreesoundSampleResult(
                    id = id,
                    name = name,
                    author = author,
                    license = licenseLabel,
                    sourceUrl = sourceUrl,
                    previewUrl = previewUrl,
                    durationSec = durationSec,
                    tags = tags,
                    commercialAllowed = commercialAllowed,
                    attributionRequired = attributionRequired,
                )
            )
        }
        return results
    }

    suspend fun downloadPreviewToCache(
        context: Context,
        item: FreesoundSampleResult,
    ): File? = withContext(Dispatchers.IO) {
        if (!item.previewUrl.startsWith("https://")) return@withContext null
        val dir = cacheDir(context)
        val safeId = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val outFile = File(dir, "fs_${safeId}.mp3")
        val req = Request.Builder().url(item.previewUrl).get().build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body ?: return@withContext null
                val maxBytes = 8 * 1024 * 1024L // 8 MB safety cap per preview
                if (body.contentLength() > maxBytes) return@withContext null
                body.byteStream().use { input ->
                    outFile.outputStream().use { output ->
                        val buf = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n == -1) break
                            total += n
                            if (total > maxBytes) {
                                outFile.delete()
                                return@withContext null
                            }
                            output.write(buf, 0, n)
                        }
                    }
                }
                outFile
            }
        }.getOrNull()
    }

    fun getCacheSizeBytes(context: Context): Long {
        val dir = cacheDir(context)
        return dir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clearCache(context: Context): Int {
        val dir = cacheDir(context)
        var removed = 0
        dir.listFiles()?.forEach { f -> if (f.delete()) removed++ }
        return removed
    }

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, "sample_cache").apply { mkdirs() }

    private fun simplifyLicense(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("zero") || lower.contains("cc0") -> "CC0 (Public Domain)"
            lower.contains("by-nc") || lower.contains("noncommercial") -> "CC BY-NC (Non-Commercial)"
            lower.contains("by/") || lower.contains("attribution") -> "CC BY (Attribution)"
            lower.contains("sampling") -> "CC Sampling+ (Attribution)"
            raw.isBlank() -> "Unknown — verify license"
            else -> raw.take(40)
        }
    }
}
