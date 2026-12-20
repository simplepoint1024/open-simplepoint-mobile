package org.simplepoint.mobile.android.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.i18n.MobileStrings
import org.simplepoint.mobile.core.design.AppearancePreference
import org.simplepoint.mobile.core.design.AppearancePreset
import org.simplepoint.mobile.core.design.ResolvedThemeMode
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointColorTokens
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.design.SimplePointShapeTokens

@Immutable
data class SimplePointThemeTokens(
    val preset: AppearancePreset,
    val resolvedMode: ResolvedThemeMode,
    val colors: SimplePointColorTokens,
    val shapes: SimplePointShapeTokens
) {
    val workspaceColor: Color get() = Color(colors.workspace)
    val surfaceColor: Color get() = Color(colors.surface)
    val surfaceContainerColor: Color get() = Color(colors.surfaceContainer)
    val surfaceContainerHighColor: Color get() = Color(colors.surfaceContainerHigh)
    val primaryColor: Color get() = Color(colors.primary)
    val onPrimaryColor: Color get() = Color(colors.onPrimary)
    val selectedColor: Color get() = Color(colors.selected)
    val onSelectedColor: Color get() = Color(colors.onSelected)
    val onSurfaceColor: Color get() = Color(colors.onSurface)
    val onSurfaceVariantColor: Color get() = Color(colors.onSurfaceVariant)
    val outlineColor: Color get() = Color(colors.outline)
    val outlineVariantColor: Color get() = Color(colors.outlineVariant)
    val cardShape: RoundedCornerShape get() = RoundedCornerShape(shapes.cardRadiusDp.dp)
    val inputShape: RoundedCornerShape get() = RoundedCornerShape(shapes.inputRadiusDp.dp)
    val buttonShape: RoundedCornerShape get() = RoundedCornerShape(shapes.buttonRadiusDp.dp)
    val tagShape: RoundedCornerShape get() = RoundedCornerShape(shapes.tagRadiusDp.dp)
    val modalShape: RoundedCornerShape get() = RoundedCornerShape(shapes.modalRadiusDp.dp)
}

val LocalSimplePointTheme = staticCompositionLocalOf {
    SimplePointThemeTokens(
        preset = AppearancePreset.CLASSIC,
        resolvedMode = ResolvedThemeMode.LIGHT,
        colors = SimplePointDesignSystem.colors(AppearancePreset.CLASSIC, ResolvedThemeMode.LIGHT),
        shapes = SimplePointDesignSystem.shapes(AppearancePreset.CLASSIC)
    )
}

/**
 * Applies the exact SimplePoint Web dual visual design system (`classic` Ant/Slate Blue and
 * `google` Material 3, Light & Dark) to Jetpack Compose Material 3 components.
 */
@Composable
fun SimplePointTheme(
    appearance: AppearancePreference,
    locale: String = "zh-CN",
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val resolvedMode = appearance.resolveMode(systemDark)
    val colorTokens = SimplePointDesignSystem.colors(appearance.preset, resolvedMode)
    val shapeTokens = SimplePointDesignSystem.shapes(appearance.preset)
    val themeTokens = SimplePointThemeTokens(
        preset = appearance.preset,
        resolvedMode = resolvedMode,
        colors = colorTokens,
        shapes = shapeTokens
    )
    val mobileStrings = MobileStrings.forLocale(locale)

    val colorScheme = if (resolvedMode == ResolvedThemeMode.DARK) {
        darkColorScheme(
            primary = Color(colorTokens.primary),
            onPrimary = Color(colorTokens.onPrimary),
            primaryContainer = Color(colorTokens.selected),
            onPrimaryContainer = Color(colorTokens.onSelected),
            secondary = Color(colorTokens.primaryHover),
            onSecondary = Color(colorTokens.onPrimary),
            secondaryContainer = Color(colorTokens.selected),
            onSecondaryContainer = Color(colorTokens.onSelected),
            background = Color(colorTokens.workspace),
            onBackground = Color(colorTokens.onSurface),
            surface = Color(colorTokens.surface),
            onSurface = Color(colorTokens.onSurface),
            surfaceVariant = Color(colorTokens.surfaceContainer),
            onSurfaceVariant = Color(colorTokens.onSurfaceVariant),
            surfaceContainerLowest = Color(colorTokens.workspace),
            surfaceContainerLow = Color(colorTokens.surface),
            surfaceContainer = Color(colorTokens.surfaceContainer),
            surfaceContainerHigh = Color(colorTokens.surfaceContainerHigh),
            outline = Color(colorTokens.outline),
            outlineVariant = Color(colorTokens.outlineVariant),
            error = Color(colorTokens.error),
            onError = Color(colorTokens.onError)
        )
    } else {
        lightColorScheme(
            primary = Color(colorTokens.primary),
            onPrimary = Color(colorTokens.onPrimary),
            primaryContainer = Color(colorTokens.selected),
            onPrimaryContainer = Color(colorTokens.onSelected),
            secondary = Color(colorTokens.primaryHover),
            onSecondary = Color(colorTokens.onPrimary),
            secondaryContainer = Color(colorTokens.selected),
            onSecondaryContainer = Color(colorTokens.onSelected),
            background = Color(colorTokens.workspace),
            onBackground = Color(colorTokens.onSurface),
            surface = Color(colorTokens.surface),
            onSurface = Color(colorTokens.onSurface),
            surfaceVariant = Color(colorTokens.surfaceContainer),
            onSurfaceVariant = Color(colorTokens.onSurfaceVariant),
            surfaceContainerLowest = Color(colorTokens.surface),
            surfaceContainerLow = Color(colorTokens.workspace),
            surfaceContainer = Color(colorTokens.surfaceContainer),
            surfaceContainerHigh = Color(colorTokens.surfaceContainerHigh),
            outline = Color(colorTokens.outline),
            outlineVariant = Color(colorTokens.outlineVariant),
            error = Color(colorTokens.error),
            onError = Color(colorTokens.onError)
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(shapeTokens.inputRadiusDp.dp),
        small = RoundedCornerShape(shapeTokens.tagRadiusDp.dp),
        medium = RoundedCornerShape(shapeTokens.cardRadiusDp.dp),
        large = RoundedCornerShape(shapeTokens.modalRadiusDp.dp)
    )

    CompositionLocalProvider(
        LocalSimplePointTheme provides themeTokens,
        LocalMobileStrings provides mobileStrings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            content = content
        )
    }
}

/** Platform enterprise surface card with subtle outline border aligned to SimplePoint Web. */
@Composable
fun SimplePointCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val border = BorderStroke(1.dp, sp.outlineVariantColor)
    val colors = CardDefaults.cardColors(containerColor = sp.surfaceColor)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = sp.cardShape,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), content = content)
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = sp.cardShape,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), content = content)
        }
    }
}

/** Semantic status pill aligned with platform status tone rules (unknown/terminal never looks running). */
@Composable
fun SimplePointStatusBadge(
    label: String,
    tone: SemanticStatusTone,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    val pair = sp.colors.tones[tone] ?: sp.colors.tones.getValue(SemanticStatusTone.DEFAULT)
    Surface(
        modifier = modifier,
        shape = sp.tagShape,
        color = Color(pair.container),
        border = BorderStroke(1.dp, Color(pair.border))
    ) {
        Text(
            text = label,
            color = Color(pair.foreground),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SimplePointSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = sp.onSurfaceColor
        )
        trailing?.invoke()
    }
}

@Composable
fun SimplePointMetricTile(
    label: String,
    value: String,
    tone: SemanticStatusTone = SemanticStatusTone.DEFAULT,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val pair = sp.colors.tones[tone] ?: sp.colors.tones.getValue(SemanticStatusTone.DEFAULT)
    val baseMod = modifier
        .clip(sp.cardShape)
        .background(sp.surfaceColor, sp.cardShape)
        .border(1.dp, sp.outlineVariantColor, sp.cardShape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(14.dp)
    Column(
        modifier = baseMod,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onClick != null) {
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleMedium,
                    color = sp.onSurfaceVariantColor
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (tone == SemanticStatusTone.DEFAULT) sp.onSurfaceColor else Color(pair.foreground),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SimplePointErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val pair = sp.colors.tones.getValue(SemanticStatusTone.DANGER)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(pair.container), sp.cardShape)
            .border(1.dp, Color(pair.border), sp.cardShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = Color(pair.foreground),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Color(pair.foreground),
            modifier = Modifier.weight(1f)
        )
        if (onRetry != null) {
            val tr = LocalMobileStrings.current
            val retryLabel = when {
                tr.locale.startsWith("en", ignoreCase = true) -> "Retry"
                tr.locale.startsWith("ja", ignoreCase = true) -> "再試行"
                else -> "重试"
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = retryLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(pair.foreground),
                modifier = Modifier
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun SimplePointEmptyState(
    title: String,
    subtitle: String? = null,
    icon: ImageVector = Icons.Outlined.Inbox,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(sp.surfaceContainerHighColor, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = sp.onSurfaceVariantColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = sp.onSurfaceColor
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
        }
    }
}
