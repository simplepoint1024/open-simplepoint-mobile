package org.simplepoint.mobile.android.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/** Backward-compatible facade over {@link AuthenticatedImageLoader} for avatar cache invalidation. */
object UserAvatarBitmapCache {
    fun get(url: String): ImageBitmap? = AuthenticatedImageLoader.get("", url)

    fun put(url: String, bitmap: ImageBitmap) = AuthenticatedImageLoader.put("", url, bitmap)

    fun invalidate(url: String?) = AuthenticatedImageLoader.invalidateUrl(url)

    fun clearAll() = AuthenticatedImageLoader.clearAll()
}

private val FEISHU_AVATAR_PALETTE = listOf(
    Color(0xFF3370FF), // Lark Blue
    Color(0xFF5B5CE6), // Indigo
    Color(0xFF00A6A6), // Teal
    Color(0xFF00B365), // Emerald
    Color(0xFFEA8C00), // Amber
    Color(0xFFE84C64)  // Rose
)

/**
 * Formats Feishu/DingTalk-style avatar monogram:
 * - CJK names of 2-4 characters take the last 2 characters ("张小明" -> "小明", "李华" -> "李华");
 * - Multi-word Latin names take first letters of the first two words ("Alice Wang" -> "AW");
 * - Single tokens take up to 2 leading uppercase characters.
 */
fun formatAvatarMonogram(rawName: String): String {
    val clean = rawName.trim()
    if (clean.isEmpty()) return "?"
    val hasCjk = clean.any { ch ->
        val code = ch.code
        code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF
    }
    if (hasCjk) {
        val letters = clean.filter { !it.isWhitespace() }
        return when {
            letters.length <= 2 -> letters
            letters.length <= 4 -> letters.takeLast(2)
            else -> letters.take(2)
        }
    }
    val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (words.size >= 2) {
        "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
    } else {
        clean.take(2).uppercase()
    }
}

fun avatarBackgroundColor(seed: String): Color {
    val hash = seed.trim().ifEmpty { "?" }.hashCode()
    return FEISHU_AVATAR_PALETTE[abs(hash) % FEISHU_AVATAR_PALETTE.size]
}

/**
 * Reusable Feishu/DingTalk-style circular user avatar with authenticated OSS photo loading,
 * 401 refresh retry, scope-isolated bitmap caching, and deterministic tinted monogram fallback.
 */
@Composable
fun UserAvatar(
    name: String,
    avatarUrl: String? = null,
    size: Dp = 44.dp,
    imageUrlResolver: ((String) -> String?)? = null,
    authHeadersProvider: (suspend () -> Map<String, String>)? = null,
    modifier: Modifier = Modifier
) {
    val imageScope = LocalAuthenticatedImageScope.current
    val resolvedUrl = remember(avatarUrl, imageUrlResolver, imageScope.scopeKey) {
        val raw = avatarUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return@remember null
        imageUrlResolver?.invoke(raw) ?: raw.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }
    var bitmap by remember(resolvedUrl, imageScope.scopeKey) {
        mutableStateOf(resolvedUrl?.let { AuthenticatedImageLoader.get(imageScope.scopeKey, it) })
    }

    LaunchedEffect(resolvedUrl, imageScope.scopeKey) {
        val urlStr = resolvedUrl ?: return@LaunchedEffect
        if (bitmap != null) return@LaunchedEffect
        val loaded = AuthenticatedImageLoader.fetchBitmap(
            urlStr = urlStr,
            scopeKey = imageScope.scopeKey,
            headersProvider = authHeadersProvider,
            refreshHeadersProvider = imageScope.refreshHeadersProvider
        )
        if (loaded != null) {
            bitmap = loaded
        }
    }

    val monogram = remember(name) { formatAvatarMonogram(name) }
    val bgColor = remember(name) { avatarBackgroundColor(name) }
    val fontSizeSp = remember(size, monogram.length) {
        val base = size.value * 0.36f
        if (monogram.length >= 2) (base * 0.88f).coerceIn(11f, 26f) else base.coerceIn(12f, 28f)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = monogram,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
