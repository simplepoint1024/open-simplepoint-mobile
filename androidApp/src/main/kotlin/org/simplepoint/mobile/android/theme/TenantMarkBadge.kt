package org.simplepoint.mobile.android.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.core.design.ResolvedThemeMode
import org.simplepoint.mobile.core.design.SemanticStatusTone

/**
 * Shared tenant visual mark mirroring SimplePoint Web's `TenantMark` (`Identity.tsx`):
 * displays the tenant's uploaded logo via authenticated proxy when configured, or falls back to
 * crisp semantic icons (`Public` for PLATFORM, `Home` for PERSONAL, `Apartment` for ORGANIZATION).
 */
@Composable
fun TenantMarkBadge(
    tenantType: String?,
    tenantLogo: String? = null,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    imageUrlResolver: ((String) -> String?)? = null,
    authHeadersProvider: (suspend () -> Map<String, String>)? = null
) {
    val sp = LocalSimplePointTheme.current
    val imageScope = LocalAuthenticatedImageScope.current
    val isDark = sp.resolvedMode == ResolvedThemeMode.DARK
    val normalizedType = tenantType?.trim()?.uppercase().orEmpty()

    val (icon, tint, bg, border) = when (normalizedType) {
        "SYSTEM" -> if (isDark) {
            Quad(Icons.Outlined.AdminPanelSettings, Color(0xFFFF7A45), Color(0xFF3A1D12), Color(0xFF6E331B))
        } else {
            Quad(Icons.Outlined.AdminPanelSettings, Color(0xFFD4380D), Color(0xFFFFF2E8), Color(0xFFFFBB96))
        }
        "PLATFORM" -> if (isDark) {
            Quad(Icons.Outlined.Public, Color(0xFFC084FC), Color(0xFF2B1B42), Color(0xFF4C2B78))
        } else {
            Quad(Icons.Outlined.Public, Color(0xFF722ED1), Color(0xFFF3E8FF), Color(0xFFD8B4FE))
        }
        "PERSONAL" -> if (isDark) {
            Quad(Icons.Outlined.Home, Color(0xFF69B1FF), Color(0xFF132A45), Color(0xFF1E4470))
        } else {
            Quad(Icons.Outlined.Home, Color(0xFF1677FF), Color(0xFFEAF3FF), Color(0xFFBAD7FF))
        }
        else -> if (isDark) {
            Quad(Icons.Outlined.Apartment, Color(0xFF5CD693), Color(0xFF133322), Color(0xFF1E5236))
        } else {
            Quad(Icons.Outlined.Apartment, Color(0xFF0F9D58), Color(0xFFE7F6EE), Color(0xFFB7E6CB))
        }
    }

    val resolvedUrl = remember(tenantLogo, imageUrlResolver, imageScope.scopeKey) {
        val raw = tenantLogo?.trim()?.takeIf { it.isNotEmpty() } ?: return@remember null
        imageUrlResolver?.invoke(raw) ?: raw.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }

    var loadedBitmap by remember(resolvedUrl, imageScope.scopeKey) {
        mutableStateOf(resolvedUrl?.let { AuthenticatedImageLoader.get(imageScope.scopeKey, it) })
    }

    LaunchedEffect(resolvedUrl, imageScope.scopeKey) {
        val urlStr = resolvedUrl ?: return@LaunchedEffect
        if (loadedBitmap != null) return@LaunchedEffect
        val bitmap = AuthenticatedImageLoader.fetchBitmap(
            urlStr = urlStr,
            scopeKey = imageScope.scopeKey,
            headersProvider = authHeadersProvider,
            refreshHeadersProvider = imageScope.refreshHeadersProvider
        )
        if (bitmap != null) {
            loadedBitmap = bitmap
        }
    }

    val cornerRadius = if (size <= 30.dp) 7.dp else 10.dp
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape),
        contentAlignment = Alignment.Center
    ) {
        val img = loadedBitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(shape)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

fun tenantTypeSemanticTone(tenantType: String?): SemanticStatusTone =
    when (tenantType?.trim()?.uppercase()) {
        "SYSTEM" -> SemanticStatusTone.WARNING
        "PLATFORM" -> SemanticStatusTone.PRIMARY
        "PERSONAL" -> SemanticStatusTone.INFO
        else -> SemanticStatusTone.SUCCESS
    }

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
