package org.simplepoint.mobile.android

import android.content.Context
import android.os.Build
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.android.platform.AndroidSecureTokenStore
import org.simplepoint.mobile.android.platform.AndroidServerProfileStore
import java.util.Locale

/**
 * Process-scoped holder for [SimplePointMobileRuntime] so Activity configuration changes
 * (screen rotation, dark-mode toggle, foldable resize, multi-window) preserve the active
 * authenticated workspace and unlocked app-lock session without re-initializing or falsely locking.
 */
object SimplePointRuntimeHolder {
    @Volatile
    private var instance: SimplePointMobileRuntime? = null

    fun getOrCreate(context: Context): SimplePointMobileRuntime {
        return instance ?: synchronized(this) {
            instance ?: buildRuntime(context.applicationContext).also { instance = it }
        }
    }

    private fun buildRuntime(appContext: Context): SimplePointMobileRuntime {
        val secureStore = AndroidSecureTokenStore(appContext)
        return SimplePointMobileRuntime(
            tokenStore = secureStore,
            serverProfileStore = AndroidServerProfileStore(appContext),
            draftVault = secureStore,
            platformTag = "android",
            appVersion = BuildConfig.VERSION_NAME,
            appBuildNumber = BuildConfig.BUILD_NUMBER,
            deviceName = formatAndroidDeviceName(),
            allowInsecureHttp = BuildConfig.DEBUG,
            systemLocale = Locale.getDefault().toLanguageTag()
        )
    }

    private fun formatAndroidDeviceName(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val combined = when {
            model.isEmpty() -> manufacturer.ifEmpty { "Android" }
            manufacturer.isEmpty() || model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
        }
        return combined.take(120)
    }
}
