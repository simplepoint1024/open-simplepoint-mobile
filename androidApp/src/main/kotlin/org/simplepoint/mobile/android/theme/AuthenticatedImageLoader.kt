package org.simplepoint.mobile.android.theme

import android.graphics.BitmapFactory
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Scope metadata provided by the authenticated shell so every avatar, tenant logo, and form image
 * obeys SimplePoint's 3-layer isolation (`serverId | tenantId`) and can transparently retry once
 * after an OAuth2 401 token refresh.
 */
@Immutable
data class AuthenticatedImageScope(
    val scopeKey: String = "",
    val refreshHeadersProvider: (suspend () -> Map<String, String>)? = null
)

val LocalAuthenticatedImageScope = staticCompositionLocalOf { AuthenticatedImageScope() }

/**
 * Shared authenticated bitmap cache and resilient HTTP image loader used by `UserAvatar`,
 * `TenantMarkBadge`, and `AuthenticatedRemoteImage`.
 */
object AuthenticatedImageLoader {
    private const val MAX_CACHE_ENTRIES = 180
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    fun cacheKey(scopeKey: String, url: String): String =
        if (scopeKey.isBlank()) url else "$scopeKey|$url"

    fun get(scopeKey: String, url: String): ImageBitmap? =
        cache[cacheKey(scopeKey, url)]

    fun put(scopeKey: String, url: String, bitmap: ImageBitmap) {
        if (cache.size >= MAX_CACHE_ENTRIES) {
            cache.clear()
        }
        cache[cacheKey(scopeKey, url)] = bitmap
    }

    fun invalidateUrl(url: String?) {
        if (url.isNullOrBlank()) return
        val keys = cache.keys.filter { it == url || it.endsWith("|$url") }
        keys.forEach { cache.remove(it) }
    }

    /** Clears every cached image immediately on logout, server switch, or tenant switch. */
    fun clearAll() {
        cache.clear()
    }

    /**
     * Fetches and decodes an authenticated image with buffered byte reading, redirect support,
     * and single-shot HTTP 401 token refresh retry.
     */
    suspend fun fetchBitmap(
        urlStr: String,
        scopeKey: String,
        headersProvider: (suspend () -> Map<String, String>)?,
        refreshHeadersProvider: (suspend () -> Map<String, String>)? = null
    ): ImageBitmap? {
        get(scopeKey, urlStr)?.let { return it }
        val loaded = withContext(Dispatchers.IO) {
            val initialHeaders = runCatching { headersProvider?.invoke().orEmpty() }.getOrDefault(emptyMap())
            val first = executeImageGet(urlStr, initialHeaders)
            val bitmap = when {
                first.bitmap != null -> first.bitmap
                first.statusCode == 401 && refreshHeadersProvider != null -> {
                    val refreshedHeaders = runCatching { refreshHeadersProvider.invoke() }.getOrDefault(emptyMap())
                    if (refreshedHeaders.isNotEmpty()) {
                        executeImageGet(urlStr, refreshedHeaders).bitmap
                    } else null
                }
                else -> null
            }
            bitmap
        }
        if (loaded != null) {
            put(scopeKey, urlStr, loaded)
        }
        return loaded
    }

    private data class ImageFetchOutcome(
        val statusCode: Int,
        val bitmap: ImageBitmap?
    )

    private fun executeImageGet(urlStr: String, headers: Map<String, String>): ImageFetchOutcome {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "image/*, */*")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = conn.responseCode
                if (code in 200..299) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val decoded = if (bytes.isNotEmpty()) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    } else null
                    ImageFetchOutcome(code, decoded)
                } else {
                    runCatching { conn.errorStream?.close() }
                    ImageFetchOutcome(code, null)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(ImageFetchOutcome(-1, null))
    }
}
