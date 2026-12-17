package org.simplepoint.mobile.android.ui.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import org.simplepoint.mobile.android.platform.ApkDownloadState
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.server.BuildVersionCalculator
import org.simplepoint.mobile.core.server.MobileAppReleaseMetadata
import org.simplepoint.mobile.feature.security.QrLoginPreviewView
import org.simplepoint.mobile.feature.security.TwoFactorSetupChallengeView

/**
 * Prompts the user when a newer mobile release (resolved by highest {@code buildNumber}) is
 * available, supporting direct Android APK download + package installer launch as well as
 * browser fallback.
 */
@Composable
fun AppUpdatePromptDialog(
    release: MobileAppReleaseMetadata,
    currentVersionName: String,
    currentBuildNumber: Long,
    downloadState: ApkDownloadState,
    canDirectDownload: Boolean,
    onStartDirectDownload: () -> Unit,
    onInstallDownloadedApk: () -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val targetLabel = BuildVersionCalculator.formatDisplayVersion(
        release.latestVersion,
        release.latestBuildNumber ?: 0L
    )
    val currentLabel = BuildVersionCalculator.formatDisplayVersion(currentVersionName, currentBuildNumber)

    AlertDialog(
        onDismissRequest = {
            if (!release.forceUpdate && downloadState !is ApkDownloadState.Downloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !release.forceUpdate,
            dismissOnClickOutside = !release.forceUpdate
        ),
        icon = {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = sp.primaryColor
            )
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("发现新版本", fontWeight = FontWeight.SemiBold)
                if (release.forceUpdate) {
                    SimplePointStatusBadge(label = "必须更新", tone = SemanticStatusTone.DANGER)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "最新版本：$targetLabel（当前：$currentLabel）",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = sp.onSurfaceColor
                )
                release.fileSize?.takeIf { it > 0L }?.let { bytes ->
                    val mb = bytes.toDouble() / (1024.0 * 1024.0)
                    Text(
                        text = "安装包大小：%.2f MB".format(mb),
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceVariantColor
                    )
                }
                release.releaseNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                }

                when (downloadState) {
                    is ApkDownloadState.Downloading -> {
                        val progress = downloadState.progress
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = sp.primaryColor
                                )
                                Text(
                                    text = "正在下载安装包… ${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.primaryColor
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = sp.primaryColor
                                )
                                Text(
                                    text = "正在下载安装包…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.primaryColor
                                )
                            }
                        }
                    }
                    is ApkDownloadState.ReadyToInstall -> {
                        Text(
                            text = if (downloadState.needsUnknownSourcePermission) {
                                "安装包已下载完成。请先授予“安装未知应用”权限，然后点击“立即安装”。"
                            } else {
                                "安装包已下载并校验完成，点击“立即安装”即可拉起系统安装器。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.primaryColor
                        )
                    }
                    is ApkDownloadState.Failed -> {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    ApkDownloadState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is ApkDownloadState.Downloading -> {
                    Button(onClick = {}, enabled = false, shape = sp.buttonShape) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("下载中")
                    }
                }
                is ApkDownloadState.ReadyToInstall -> {
                    if (downloadState.needsUnknownSourcePermission) {
                        Button(onClick = onOpenInstallPermissionSettings, shape = sp.buttonShape) {
                            Text("去开启安装权限")
                        }
                    } else {
                        Button(onClick = onInstallDownloadedApk, shape = sp.buttonShape) {
                            Text("立即安装")
                        }
                    }
                }
                else -> {
                    if (canDirectDownload) {
                        Button(onClick = onStartDirectDownload, shape = sp.buttonShape) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("立即下载安装")
                        }
                    } else {
                        Button(onClick = onOpenInBrowser, shape = sp.buttonShape) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("前往下载")
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canDirectDownload && downloadState !is ApkDownloadState.Downloading) {
                    TextButton(onClick = onOpenInBrowser) {
                        Text("浏览器下载")
                    }
                }
                if (downloadState is ApkDownloadState.ReadyToInstall && downloadState.needsUnknownSourcePermission) {
                    TextButton(onClick = onInstallDownloadedApk) {
                        Text("重试安装")
                    }
                }
                if (!release.forceUpdate && downloadState !is ApkDownloadState.Downloading) {
                    TextButton(onClick = onDismiss) {
                        Text("稍后提醒")
                    }
                }
            }
        }
    )
}

/** Confirmation modal shown after scanning a Web authorization-server login QR code. */
@Composable
fun QrLoginConfirmDialog(
    preview: QrLoginPreviewView,
    serverName: String,
    submitting: Boolean,
    errorMessage: String?,
    onConfirm: () -> Unit,
    onReject: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    AlertDialog(
        onDismissRequest = { if (!submitting) onReject() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.LaptopMac,
                contentDescription = null,
                tint = sp.primaryColor
            )
        },
        title = { Text("确认登录网页端", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "请确认是否为本人操作，确认后将在目标浏览器登录当前账号：",
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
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
                            text = "服务器：$serverName",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = sp.onSurfaceColor
                        )
                        preview.deviceSummary?.takeIf { it.isNotBlank() }?.let { device ->
                            Text(
                                text = "目标设备：$device",
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceColor
                            )
                        }
                        preview.clientIp?.takeIf { it.isNotBlank() }?.let { ip ->
                            Text(
                                text = "IP 地址：$ip",
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
                errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = !submitting, shape = sp.buttonShape) {
                if (submitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("确认登录")
            }
        },
        dismissButton = {
            TextButton(onClick = onReject, enabled = !submitting) {
                Text("取消 / 拒绝")
            }
        }
    )
}

/**
 * Non-dismissible blocking modal shown when system setting {@code auth.security.enforce_2fa}
 * is enabled and the logged-in user has not yet enabled TOTP two-factor authentication.
 */
@Composable
fun MandatoryTwoFactorDialog(
    challenge: TwoFactorSetupChallengeView?,
    busy: Boolean,
    confirmedRequiresRelogin: Boolean,
    errorMessage: String?,
    onStartInlineSetup: () -> Unit,
    onConfirmInlineCode: (String) -> Unit,
    onOpenAuthenticatorUri: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    onLogout: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (challenge == null && !busy && !confirmedRequiresRelogin) {
            onStartInlineSetup()
        }
    }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        icon = {
            Icon(
                imageVector = Icons.Outlined.Security,
                contentDescription = null,
                tint = sp.primaryColor
            )
        },
        title = { Text("必须开启两步验证（2FA）", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (confirmedRequiresRelogin) {
                    Text(
                        text = "两步验证（2FA）已成功开启！为确保当前会话受两步验证保护，请重新登录账号。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = sp.onSurfaceColor
                    )
                } else {
                    Text(
                        text = "系统已开启“强制用户开启 2FA”安全策略。请立即在应用内绑定身份验证器以继续使用系统。",
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )

                    if (challenge != null) {
                        val qrBitmap = remember(challenge.otpauthUrl) {
                            generateOtpQrBitmap(challenge.otpauthUrl, 400)
                        }
                        val groupedSecret = remember(challenge.secret) {
                            formatBase32Secret(challenge.secret)
                        }
                        Button(
                            onClick = { onOpenAuthenticatorUri(challenge.otpauthUrl) },
                            enabled = !busy && challenge.otpauthUrl.isNotBlank(),
                            shape = sp.buttonShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("在本机验证器应用中打开")
                        }
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, sp.outlineVariantColor)
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "2FA QR Code",
                                        modifier = Modifier
                                            .padding(10.dp)
                                            .size(152.dp)
                                    )
                                }
                            }
                        }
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
                                    text = "或复制密钥手动添加（TOTP）",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor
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
                                    TextButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("2FA Secret", challenge.secret))
                                            Toast.makeText(context, "已复制密钥", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制")
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        OutlinedTextField(
                            value = code,
                            onValueChange = { input -> code = input.filter { it.isDigit() }.take(6) },
                            label = { Text("输入 6 位动态验证码") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedButton(
                            onClick = onStartInlineSetup,
                            enabled = !busy,
                            shape = sp.buttonShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("正在生成安全密钥…")
                            } else {
                                Text("重新获取 2FA 绑定密钥")
                            }
                        }
                    }
                }

                errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (confirmedRequiresRelogin) {
                Button(onClick = onLogout, shape = sp.buttonShape) {
                    Text("重新登录")
                }
            } else if (challenge != null) {
                Button(
                    onClick = { onConfirmInlineCode(code) },
                    enabled = !busy && code.length == 6,
                    shape = sp.buttonShape
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("确认并开启")
                }
            } else {
                Button(onClick = onRefreshStatus, enabled = !busy, shape = sp.buttonShape) {
                    Text("刷新状态")
                }
            }
        },
        dismissButton = {
            if (!confirmedRequiresRelogin) {
                TextButton(onClick = onLogout, enabled = !busy) {
                    Text("退出登录")
                }
            }
        }
    )
}
