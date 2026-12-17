package org.simplepoint.mobile.android.ui.profile

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.i18n.MobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.security.AccountSecurityUiState
import org.simplepoint.mobile.feature.security.ExternalIdentityConnectionView
import org.simplepoint.mobile.feature.security.OnlineDeviceSessionView

/**
 * Unified Account & Security screen covering:
 * 1. Online Devices & Sessions (PC Web browsers + Mobile apps) with immediate force-logout;
 * 2. Third-Party External Identity Connections (native view + unbind + Custom Tabs binding handoff);
 * 3. Two-Factor Authentication (2FA) status/setup link and Change Password shortcut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSecurityScreen(
    state: AccountSecurityUiState,
    twoFactorEnabled: Boolean,
    onBack: () -> Unit,
    onRefresh: (silent: Boolean) -> Unit,
    onRevokeSession: (OnlineDeviceSessionView) -> Unit,
    onRevokeOtherSessions: () -> Unit,
    onLinkExternalIdentity: (ExternalIdentityConnectionView) -> Unit,
    onUnlinkExternalIdentity: (ExternalIdentityConnectionView) -> Unit,
    onOpenTwoFactorSetup: () -> Unit,
    onOpenChangePassword: () -> Unit,
    onClearMessages: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var pendingRevokeSession by remember { mutableStateOf<OnlineDeviceSessionView?>(null) }
    var showRevokeOthersConfirm by remember { mutableStateOf(false) }
    var pendingUnlinkProvider by remember { mutableStateOf<ExternalIdentityConnectionView?>(null) }

    // Initial load when opened
    LaunchedEffect(Unit) {
        onRefresh(false)
    }

    // Automatically refresh silently when returning from Chrome Custom Tabs (external bind / 2FA)
    DisposableEffect(lifecycleOwner) {
        var sawPause = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> sawPause = true
                Lifecycle.Event.ON_RESUME -> {
                    if (sawPause) {
                        sawPause = false
                        onRefresh(true)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isRefreshing = state.loadingSessions || state.loadingExternalIdentities

    val formattedStatusMessage = remember(state.statusMessage, tr) {
        val raw = state.statusMessage ?: return@remember null
        when {
            raw == "session_revoked" -> tr.accountSecurityRevokedSuccess
            raw.startsWith("other_sessions_revoked:") -> {
                val count = raw.substringAfter(':').toIntOrNull() ?: 0
                String.format(tr.accountSecurityRevokedOthersSuccessFormat, count)
            }
            raw == "external_unlinked" -> tr.accountSecurityUnlinkedSuccess
            raw == "two_factor_enabled" -> "两步验证（2FA）已开启"
            raw == "two_factor_disabled" -> "两步验证（2FA）已关闭"
            else -> raw
        }
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tr.accountSecurityTitle, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { onRefresh(false) },
                            enabled = !isRefreshing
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
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { onRefresh(false) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status / Error Feedback Banner
                if (!state.errorMessage.isNullOrBlank() || !formattedStatusMessage.isNullOrBlank()) {
                    item(key = "feedback_banner") {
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
                                    text = if (isError) state.errorMessage.orEmpty() else formattedStatusMessage.orEmpty(),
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

                // 1. Online Devices & Sessions Section
                item(key = "sessions_header") {
                    SimplePointSectionHeader(
                        title = tr.accountSecurityDevicesSection,
                        trailing = {
                            if (state.otherSessionCount > 0) {
                                OutlinedButton(
                                    onClick = { showRevokeOthersConfirm = true },
                                    enabled = !state.revokingOthers,
                                    shape = sp.buttonShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, Color(sp.colors.error).copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Color(sp.colors.error)
                                    )
                                ) {
                                    if (state.revokingOthers) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(sp.colors.error)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = tr.accountSecurityRevokeOthersAction,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    )
                    Text(
                        text = tr.accountSecurityDevicesHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (state.loadingSessions && state.sessions.isEmpty()) {
                    item(key = "sessions_loading") {
                        SimplePointCard {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            }
                        }
                    }
                } else if (state.sessions.isEmpty()) {
                    item(key = "sessions_empty") {
                        SimplePointCard {
                            Text(
                                text = tr.accountSecurityDevicesEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                } else {
                    items(state.sessions, key = { it.id }) { session ->
                        OnlineDeviceSessionCard(
                            session = session,
                            revoking = state.revokingSessionId == session.id,
                            onRequestRevoke = { pendingRevokeSession = session }
                        )
                    }
                }

                // 2. Third-Party External Accounts Section
                item(key = "external_header") {
                    Spacer(Modifier.height(4.dp))
                    SimplePointSectionHeader(title = tr.accountSecurityExternalSection)
                    Text(
                        text = tr.accountSecurityExternalHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (state.loadingExternalIdentities && state.externalIdentities.isEmpty()) {
                    item(key = "external_loading") {
                        SimplePointCard {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            }
                        }
                    }
                } else if (state.externalIdentities.isEmpty()) {
                    item(key = "external_empty") {
                        SimplePointCard {
                            Text(
                                text = tr.accountSecurityExternalEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                } else {
                    items(state.externalIdentities, key = { it.registrationId }) { provider ->
                        ExternalIdentityCard(
                            connection = provider,
                            busy = state.busyRegistrationId == provider.registrationId,
                            onLink = { onLinkExternalIdentity(provider) },
                            onRequestUnlink = { pendingUnlinkProvider = provider }
                        )
                    }
                }

                // 3. Two-Factor Authentication & Password
                item(key = "security_2fa_header") {
                    Spacer(Modifier.height(4.dp))
                    SimplePointSectionHeader(title = tr.accountSecurityTwoFactorSection)
                }
                item(key = "security_2fa_card") {
                    SimplePointCard {
                        val twoFactorTone = sp.colors.tones[if (twoFactorEnabled) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING]
                        val twoFactorTint = twoFactorTone?.let { Color(it.foreground) } ?: sp.primaryColor
                        val twoFactorBg = twoFactorTone?.let { Color(it.container) } ?: twoFactorTint.copy(alpha = 0.14f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(twoFactorBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    tint = twoFactorTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = tr.userProfileTwoFactorLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    SimplePointStatusBadge(
                                        label = if (twoFactorEnabled) {
                                            tr.userProfileTwoFactorEnabled
                                        } else {
                                            tr.userProfileTwoFactorDisabled
                                        },
                                        tone = if (twoFactorEnabled) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tr.accountSecurityTwoFactorHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenTwoFactorSetup,
                                shape = sp.buttonShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = tr.accountSecurityManage2faAction,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = sp.outlineVariantColor,
                            thickness = 0.5.dp
                        )

                        Surface(
                            onClick = onOpenChangePassword,
                            color = Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(sp.primaryColor.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LockReset,
                                        contentDescription = null,
                                        tint = sp.primaryColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr.accountSecurityChangePasswordAction,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tr.accountSecurityChangePasswordHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor
                                )
                            }
                        }
                    }
                }
                item(key = "bottom_spacer") { Spacer(Modifier.height(14.dp)) }
            }
        }
    }

    // Confirm Single Device Revocation
    pendingRevokeSession?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRevokeSession = null },
            shape = sp.modalShape,
            title = { Text(tr.accountSecurityRevokeConfirmTitle) },
            text = {
                Text(
                    text = if (target.current) {
                        tr.accountSecurityRevokeCurrentConfirmBody
                    } else {
                        tr.accountSecurityRevokeConfirmBody
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRevokeSession = null
                        onRevokeSession(target)
                    },
                    shape = sp.buttonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(sp.colors.error))
                ) {
                    Text(tr.accountSecurityRevokeAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevokeSession = null }) {
                    Text(tr.cancel)
                }
            }
        )
    }

    // Confirm Revoke All Other Sessions
    if (showRevokeOthersConfirm) {
        AlertDialog(
            onDismissRequest = { showRevokeOthersConfirm = false },
            shape = sp.modalShape,
            title = { Text(tr.accountSecurityRevokeOthersConfirmTitle) },
            text = {
                Text(
                    text = String.format(
                        tr.accountSecurityRevokeOthersConfirmBodyFormat,
                        state.otherSessionCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevokeOthersConfirm = false
                        onRevokeOtherSessions()
                    },
                    shape = sp.buttonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(sp.colors.error))
                ) {
                    Text(tr.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeOthersConfirm = false }) {
                    Text(tr.cancel)
                }
            }
        )
    }

    // Confirm External Identity Unbind
    pendingUnlinkProvider?.let { target ->
        val providerName = target.displayName?.takeIf { it.isNotBlank() } ?: target.registrationId
        AlertDialog(
            onDismissRequest = { pendingUnlinkProvider = null },
            shape = sp.modalShape,
            title = { Text(tr.accountSecurityUnbindConfirmTitle) },
            text = {
                Text(
                    text = String.format(tr.accountSecurityUnbindConfirmBodyFormat, providerName),
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUnlinkProvider = null
                        onUnlinkExternalIdentity(target)
                    },
                    shape = sp.buttonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(sp.colors.error))
                ) {
                    Text(tr.accountSecurityUnbindAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnlinkProvider = null }) {
                    Text(tr.cancel)
                }
            }
        )
    }
}

@Composable
private fun OnlineDeviceSessionCard(
    session: OnlineDeviceSessionView,
    revoking: Boolean,
    onRequestRevoke: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val (icon, tint, clientLabel) = sessionVisuals(session.clientType, tr)
    val title = session.deviceName?.takeIf { it.isNotBlank() } ?: clientLabel
    val metaLine = buildList {
        add(clientLabel)
        session.osName?.takeIf { it.isNotBlank() && !clientLabel.contains(it, ignoreCase = true) }?.let { add(it) }
        session.appVersion?.takeIf { it.isNotBlank() }?.let { add("v$it") }
    }.joinToString(" · ")

    val createdText = TemporalFormatter.formatInstant(session.createdAt)
    val lastActiveText = TemporalFormatter.formatInstant(session.lastActiveAt)

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (session.current) {
                        SimplePointStatusBadge(
                            label = tr.accountSecurityCurrentDeviceBadge,
                            tone = SemanticStatusTone.SUCCESS
                        )
                    }
                }
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                session.ipAddress?.takeIf { it.isNotBlank() }?.let { ip ->
                    Text(
                        text = "${tr.accountSecurityIpPrefix}$ip",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
                if (createdText.isNotBlank() || lastActiveText.isNotBlank()) {
                    val timeParts = buildList {
                        if (lastActiveText.isNotBlank()) add("${tr.accountSecurityLastActivePrefix}$lastActiveText")
                        if (createdText.isNotBlank() && createdText != lastActiveText) {
                            add("${tr.accountSecurityCreatedPrefix}$createdText")
                        }
                    }.joinToString("  ·  ")
                    Text(
                        text = timeParts,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }

            TextButton(
                onClick = onRequestRevoke,
                enabled = !revoking,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                if (revoking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(sp.colors.error)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = Color(sp.colors.error),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tr.accountSecurityRevokeAction,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(sp.colors.error)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalIdentityCard(
    connection: ExternalIdentityConnectionView,
    busy: Boolean,
    onLink: () -> Unit,
    onRequestUnlink: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val name = connection.displayName?.takeIf { it.isNotBlank() } ?: connection.registrationId
    val tint = externalProviderTint(connection.preset, connection.registrationId)
    val lastLoginText = TemporalFormatter.formatInstant(connection.lastLoginAt ?: connection.linkedAt)

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (connection.linked) Icons.Outlined.Link else Icons.Outlined.Key,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    SimplePointStatusBadge(
                        label = if (connection.linked) tr.accountSecurityLinkedBadge else tr.accountSecurityUnlinkedBadge,
                        tone = if (connection.linked) SemanticStatusTone.SUCCESS else SemanticStatusTone.DEFAULT
                    )
                }
                connection.email?.takeIf { it.isNotBlank() }?.let { email ->
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (connection.linked && lastLoginText.isNotBlank()) {
                    Text(
                        text = "${tr.accountSecurityLastLoginPrefix}$lastLoginText",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }

            if (connection.linked) {
                OutlinedButton(
                    onClick = onRequestUnlink,
                    enabled = !busy,
                    shape = sp.buttonShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, Color(sp.colors.error).copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(sp.colors.error))
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr.accountSecurityUnbindAction, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Button(
                    onClick = onLink,
                    enabled = !busy && connection.enabled,
                    shape = sp.buttonShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr.accountSecurityBindAction, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

private fun sessionVisuals(
    clientType: String?,
    tr: MobileStrings
): Triple<ImageVector, Color, String> = when (clientType?.trim()?.uppercase()) {
    "ANDROID" -> Triple(Icons.Outlined.PhoneAndroid, Color(0xFF0F9D58), tr.accountSecurityClientAndroid)
    "IOS" -> Triple(Icons.Outlined.PhoneIphone, Color(0xFF1677FF), tr.accountSecurityClientIos)
    "WEB" -> Triple(Icons.Outlined.LaptopMac, Color(0xFF722ED1), tr.accountSecurityClientWeb)
    else -> Triple(Icons.Outlined.DevicesOther, Color(0xFF0891B2), tr.accountSecurityClientOther)
}

private fun externalProviderTint(preset: String?, registrationId: String): Color {
    val norm = (preset?.ifBlank { null } ?: registrationId).trim().uppercase()
    return when {
        norm.contains("GITHUB") -> Color(0xFF24292F)
        norm.contains("GOOGLE") -> Color(0xFFEA4335)
        norm.contains("MICROSOFT") || norm.contains("AZURE") || norm.contains("ENTRA") -> Color(0xFF0078D4)
        norm.contains("GITLAB") -> Color(0xFFFC6D26)
        norm.contains("WECHAT") || norm.contains("WEIXIN") -> Color(0xFF07C160)
        norm.contains("DINGTALK") -> Color(0xFF007FFF)
        norm.contains("FEISHU") || norm.contains("LARK") -> Color(0xFF3370FF)
        else -> Color(0xFF1677FF)
    }
}
