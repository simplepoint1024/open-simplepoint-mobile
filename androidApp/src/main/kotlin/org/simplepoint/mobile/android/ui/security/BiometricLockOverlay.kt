package org.simplepoint.mobile.android.ui.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.simplepoint.mobile.android.R
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.MobileErrorFormatter

/** Helper wrapping AndroidX BiometricPrompt with seamless fallback to device PIN/pattern/password. */
object DeviceBiometricHelper {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun canAuthenticate(activity: FragmentActivity): Boolean {
        val status = BiometricManager.from(activity).canAuthenticate(ALLOWED_AUTHENTICATORS)
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canAuthenticate(activity)) {
            onSuccess()
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(friendlyBiometricError(errorCode, errString.toString()))
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }

    internal fun friendlyBiometricError(errorCode: Int, rawError: String): String = when (errorCode) {
        BiometricPrompt.ERROR_LOCKOUT -> "验证失败次数过多，请稍后再试或使用设备锁屏密码解锁"
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> "生物识别已暂时锁定，请使用设备锁屏密码解锁"
        BiometricPrompt.ERROR_NO_BIOMETRICS,
        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> "当前设备尚未设置生物识别或锁屏密码"
        BiometricPrompt.ERROR_HW_UNAVAILABLE,
        BiometricPrompt.ERROR_HW_NOT_PRESENT -> "当前设备生物识别功能暂不可用，请稍后重试"
        BiometricPrompt.ERROR_TIMEOUT -> "验证超时，请重新点击解锁"
        else -> MobileErrorFormatter.formatRawText(
            raw = rawError,
            catalog = MessageCatalog(),
            context = MobileErrorContext.BIOMETRIC
        )
    }
}

/**
 * Full-screen enterprise lock shield rendered over the entire UI whenever the app lock triggers.
 * Prevents sensitive business data from flashing behind the biometric prompt.
 */
@Composable
fun BiometricLockOverlay(
    errorMessage: String?,
    onRequestUnlock: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    LaunchedEffect(Unit) {
        onRequestUnlock()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(sp.workspaceColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_background),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "SimplePoint",
                    modifier = Modifier.size(76.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr.biometricLockTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                textAlign = TextAlign.Center
            )
            Text(
                text = tr.biometricLockSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = sp.onSurfaceVariantColor,
                textAlign = TextAlign.Center
            )
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color(sp.colors.error),
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onRequestUnlock,
                shape = sp.buttonShape
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(tr.biometricUnlockButton)
            }
        }
    }
}
