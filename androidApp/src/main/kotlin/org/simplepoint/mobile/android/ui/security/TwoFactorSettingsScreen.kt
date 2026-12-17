package org.simplepoint.mobile.android.ui.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.feature.security.AccountSecurityUiState
import org.simplepoint.mobile.feature.security.TwoFactorSetupChallengeView

/** Formats a Base32 TOTP secret into 4-character readable groups (`XXXX XXXX ...`). */
internal fun formatBase32Secret(secret: String): String =
    secret.trim().replace(" ", "").chunked(4).joinToString(" ")

/** Generates a crisp offline QR bitmap from an `otpauth://` URI using ZXing. */
internal fun generateOtpQrBitmap(content: String, sizePx: Int = 512): Bitmap? = runCatching {
    if (content.isBlank()) return@runCatching null
    val hints = mapOf(
        EncodeHintType.MARGIN to 1,
        EncodeHintType.CHARACTER_SET to "UTF-8"
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
        val offset = y * sizePx
        for (x in 0 until sizePx) {
            pixels[offset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    }
}.getOrNull()

/**
 * Dedicated native mobile Two-Factor Authentication (TOTP) management screen.
 * Replaces legacy PC-browser redirects with a mobile-first workflow supporting:
 * 1. One-tap `otpauth://` handoff to local authenticator apps (Google / Microsoft / 1Password);
 * 2. Offline-rendered ZXing QR code (for pairing a second device) and grouped copyable secret;
 * 3. Direct 6-digit TOTP confirmation;
 * 4. Protected password + TOTP disable flow respecting platform `enforceTwoFactor` policy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TwoFactorSettingsScreen(
    state: AccountSecurityUiState,
    fallbackTwoFactorEnabled: Boolean,
    onBack: () -> Unit,
    onRefreshStatus: () -> Unit,
    onStartSetup: () -> Unit,
    onConfirmSetup: (code: String) -> Unit,
    onDisableTwoFactor: (password: String, code: String) -> Unit,
    onOpenAuthenticatorUri: (otpauthUrl: String) -> Unit,
    onClearMessages: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val context = LocalContext.current

    val twoFactorEnabled = state.twoFactorEnabled || fallbackTwoFactorEnabled
    var otpCode by remember { mutableStateOf("") }
    var showDisableDialog by remember { mutableStateOf(false) }
    var disablePassword by remember { mutableStateOf("") }
    var disablePasswordVisible by remember { mutableStateOf(false) }
    var disableCode by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRefreshStatus()
    }

    LaunchedEffect(state.twoFactorEnabled) {
        if (state.twoFactorEnabled) {
            otpCode = ""
        } else {
            showDisableDialog = false
            disablePassword = ""
            disableCode = ""
        }
    }

    val statusText = remember(state.statusMessage) {
        when (state.statusMessage) {
            "two_factor_enabled" -> "两步验证（2FA）已成功开启，您的账号已受到动态口令保护。"
            "two_factor_disabled" -> "两步验证（2FA）已关闭。"
            else -> null
        }
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tr.userProfileTwoFactorLabel, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onRefreshStatus,
                            enabled = !state.twoFactorStatusLoading && !state.twoFactorSetupBusy && !state.twoFactorDisableBusy
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = tr.refresh)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    )
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Feedback banner
            if (!state.errorMessage.isNullOrBlank() || !statusText.isNullOrBlank()) {
                item(key = "2fa_feedback") {
                    val isError = !state.errorMessage.isNullOrBlank()
                    val tonePair = sp.colors.tones[if (isError) SemanticStatusTone.DANGER else SemanticStatusTone.SUCCESS]
                    val accentColor = tonePair?.let { Color(it.foreground) } ?: Color(sp.colors.error)
                    val containerColor = tonePair?.let { Color(it.container) } ?: accentColor.copy(alpha = 0.10f)
                    val borderColor = tonePair?.let { Color(it.border) } ?: accentColor.copy(alpha = 0.30f)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.cardShape,
                        color = containerColor,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isError) state.errorMessage.orEmpty() else statusText.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = accentColor,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearMessages) {
                                Text(tr.formActionClose, color = accentColor)
                            }
                        }
                    }
                }
            }

            // 1. Hero Status Card
            item(key = "2fa_status_card") {
                val tone = if (twoFactorEnabled) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING
                val tonePair = sp.colors.tones[tone]
                val tint = tonePair?.let { Color(it.foreground) } ?: sp.primaryColor
                val iconBg = tonePair?.let { Color(it.container) } ?: tint.copy(alpha = 0.14f)
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (twoFactorEnabled) Icons.Outlined.GppGood else Icons.Outlined.PhonelinkLock,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "TOTP 动态口令保护",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.onSurfaceColor
                                )
                                SimplePointStatusBadge(
                                    label = if (twoFactorEnabled) {
                                        tr.userProfileTwoFactorEnabled
                                    } else {
                                        tr.userProfileTwoFactorDisabled
                                    },
                                    tone = tone
                                )
                            }
                            Text(
                                text = if (twoFactorEnabled) {
                                    "登录新设备或网页端时，除账号密码外还需输入验证器中的 6 位动态码。"
                                } else {
                                    "开启后可通过身份验证器生成每 30 秒刷新的 6 位动态码，有效防止账号盗用。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                            if (state.twoFactorEnforced) {
                                Spacer(Modifier.height(2.dp))
                                SimplePointStatusBadge(
                                    label = "平台安全策略已强制开启",
                                    tone = SemanticStatusTone.INFO
                                )
                            }
                        }
                    }
                }
            }

            // 2. Active Protection & Management OR Mobile Enrollment Flow
            if (state.twoFactorStatusLoading && !twoFactorEnabled && state.twoFactorSetupChallenge == null) {
                item(key = "2fa_loading") {
                    SimplePointCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        }
                    }
                }
            } else if (twoFactorEnabled) {
                item(key = "2fa_enabled_details") {
                    SimplePointSectionHeader(title = "当前保护说明")
                    Spacer(Modifier.height(8.dp))
                    SimplePointCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = sp.colors.tones[SemanticStatusTone.SUCCESS]?.let { Color(it.foreground) }
                                        ?: sp.primaryColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "支持 Google Authenticator、Microsoft Authenticator、1Password、Apple 密码等标准 TOTP 验证器。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "如需更换手机或重置验证器，请先关闭当前两步验证，再重新绑定新验证器。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }

                            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

                            if (state.twoFactorEnforced) {
                                Surface(
                                    color = sp.surfaceContainerColor,
                                    shape = sp.cardShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = sp.onSurfaceVariantColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "管理员已启用“强制用户开启 2FA”策略，当前不允许关闭两步验证。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        onClearMessages()
                                        disablePassword = ""
                                        disableCode = ""
                                        showDisableDialog = true
                                    },
                                    enabled = !state.twoFactorDisableBusy,
                                    shape = sp.buttonShape,
                                    border = BorderStroke(1.dp, Color(sp.colors.error).copy(alpha = 0.5f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(sp.colors.error)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("关闭两步验证")
                                }
                            }
                        }
                    }
                }
            } else {
                val challenge = state.twoFactorSetupChallenge
                if (challenge == null) {
                    item(key = "2fa_start_setup") {
                        SimplePointSectionHeader(title = "快速绑定步骤")
                        Spacer(Modifier.height(8.dp))
                        SimplePointCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                StepRow(number = "1", text = "点击下方按钮生成当前账号专属的 TOTP 安全密钥。")
                                StepRow(number = "2", text = "一键唤起本机身份验证器 App，或复制密钥手动添加，也可使用另一台设备扫码。")
                                StepRow(number = "3", text = "输入验证器中显示的 6 位实时动态验证码即可完成开启。")
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = onStartSetup,
                                    enabled = !state.twoFactorSetupBusy,
                                    shape = sp.buttonShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (state.twoFactorSetupBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("正在生成密钥…")
                                    } else {
                                        Text(if (state.twoFactorPending) "继续完成 2FA 绑定" else "开启两步验证")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item(key = "2fa_setup_challenge") {
                        TwoFactorEnrollmentCard(
                            challenge = challenge,
                            code = otpCode,
                            busy = state.twoFactorSetupBusy,
                            onCodeChange = { input -> otpCode = input.filter { it.isDigit() }.take(6) },
                            onOpenAuthenticatorUri = onOpenAuthenticatorUri,
                            onCopySecret = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("2FA Secret", challenge.secret))
                                Toast.makeText(context, "已复制 TOTP 密钥", Toast.LENGTH_SHORT).show()
                            },
                            onConfirm = { onConfirmSetup(otpCode) }
                        )
                    }
                }
            }

            item(key = "2fa_bottom_spacer") { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showDisableDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.twoFactorDisableBusy) showDisableDialog = false },
            shape = sp.modalShape,
            title = { Text("关闭两步验证", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "为确保账号安全，关闭两步验证需要校验您的当前登录密码和验证器中的 6 位动态验证码。",
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                    OutlinedTextField(
                        value = disablePassword,
                        onValueChange = { disablePassword = it },
                        label = { Text("当前登录密码") },
                        singleLine = true,
                        visualTransformation = if (disablePasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { disablePasswordVisible = !disablePasswordVisible }) {
                                Icon(
                                    imageVector = if (disablePasswordVisible) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = null
                                )
                            }
                        },
                        shape = sp.inputShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = disableCode,
                        onValueChange = { input -> disableCode = input.filter { it.isDigit() }.take(6) },
                        label = { Text("6 位动态验证码") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = sp.inputShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onDisableTwoFactor(disablePassword, disableCode) },
                    enabled = !state.twoFactorDisableBusy && disablePassword.isNotBlank() && disableCode.length == 6,
                    shape = sp.buttonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(sp.colors.error))
                ) {
                    if (state.twoFactorDisableBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onError
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("确认关闭")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDisableDialog = false },
                    enabled = !state.twoFactorDisableBusy
                ) {
                    Text(tr.cancel)
                }
            }
        )
    }
}

/** Reusable mobile-native enrollment body shared by [TwoFactorSettingsScreen] and [MandatoryTwoFactorDialog]. */
@Composable
internal fun TwoFactorEnrollmentCard(
    challenge: TwoFactorSetupChallengeView,
    code: String,
    busy: Boolean,
    onCodeChange: (String) -> Unit,
    onOpenAuthenticatorUri: (String) -> Unit,
    onCopySecret: () -> Unit,
    onConfirm: () -> Unit,
    showConfirmButton: Boolean = true
) {
    val sp = LocalSimplePointTheme.current
    val qrBitmap = remember(challenge.otpauthUrl) { generateOtpQrBitmap(challenge.otpauthUrl, 480) }
    val groupedSecret = remember(challenge.secret) { formatBase32Secret(challenge.secret) }

    SimplePointCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "第 1 步：添加到身份验证器",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            Text(
                text = "在本机直接打开验证器 App 一键添加，或复制密钥手动录入（也可由另一台设备扫码）。",
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )

            // Primary mobile-native one-tap otpauth:// handoff
            Button(
                onClick = { onOpenAuthenticatorUri(challenge.otpauthUrl) },
                enabled = !busy && challenge.otpauthUrl.isNotBlank(),
                shape = sp.buttonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("在本机验证器应用中打开")
            }

            // Native offline ZXing QR Code
            if (qrBitmap != null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, sp.outlineVariantColor),
                        shadowElevation = 1.dp
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "2FA QR Code",
                            modifier = Modifier
                                .padding(12.dp)
                                .size(176.dp)
                        )
                    }
                }
            }

            // Copyable grouped Base32 secret
            Surface(
                color = sp.surfaceContainerColor,
                shape = sp.cardShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "手动输入密钥（TOTP · Base32）",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = groupedSecret,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.primaryColor,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onCopySecret) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("复制")
                        }
                    }
                }
            }

            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

            Text(
                text = "第 2 步：输入 6 位动态验证码",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            OutlinedTextField(
                value = code,
                onValueChange = onCodeChange,
                label = { Text("6 位动态验证码") },
                placeholder = { Text("例如 123456") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = sp.inputShape,
                modifier = Modifier.fillMaxWidth()
            )

            if (showConfirmButton) {
                Button(
                    onClick = onConfirm,
                    enabled = !busy && code.length == 6,
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("验证并开启两步验证")
                }
            }
        }
    }
}

@Composable
private fun StepRow(number: String, text: String) {
    val sp = LocalSimplePointTheme.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(sp.primaryColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = sp.primaryColor,
                textAlign = TextAlign.Center
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor,
            modifier = Modifier.weight(1f)
        )
    }
}
