package org.simplepoint.mobile.android.platform

import android.content.Context
import android.net.Uri
import androidx.annotation.ColorInt
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Launches OAuth 2.1 PKCE authorization strictly inside Android Custom Tabs (system browser).
 * Embedded WebView login is intentionally forbidden by SimplePoint Mobile security standards.
 */
object CustomTabsOAuthLauncher {
    fun launch(
        context: Context,
        authorizeUrl: String,
        @ColorInt toolbarColor: Int
    ) {
        val colorScheme = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(toolbarColor)
            .build()
        val intent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorScheme)
            .setShowTitle(true)
            .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
            .build()
        intent.launchUrl(context, Uri.parse(authorizeUrl))
    }
}
