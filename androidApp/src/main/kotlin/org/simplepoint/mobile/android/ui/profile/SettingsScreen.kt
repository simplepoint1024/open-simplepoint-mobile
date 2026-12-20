package org.simplepoint.mobile.android.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.BuildConfig
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.AppearancePreference
import org.simplepoint.mobile.core.design.AppearancePreset
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.ThemeMode
import org.simplepoint.mobile.core.i18n.AppLanguageOption
import org.simplepoint.mobile.core.push.MobileDeviceView
import org.simplepoint.mobile.core.push.MobilePushChannel
import org.simplepoint.mobile.core.push.PushDeviceRegistrationStatus
import org.simplepoint.mobile.core.push.PushRegistrationMode
import org.simplepoint.mobile.core.push.SseConnectionState
import org.simplepoint.mobile.core.server.MobileAppReleaseMetadata
import org.simplepoint.mobile.core.server.ServerRegistryState
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState

/**
 * Dedicated Settings screen (aligned with SimplePoint Web `SettingsLayout`) housing language/i18n,
 * account-synced appearance preferences, multi-server connections, push devices, version metadata,
 * and confirmed sign-out.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    serverState: ServerRegistryState,
    workspaceState: WorkspaceUiState,
    registeredDevices: List<MobileDeviceView>,
    sseState: SseConnectionState = SseConnectionState.DISCONNECTED,
    deviceRegistrationStatus: PushDeviceRegistrationStatus = PushDeviceRegistrationStatus(),
    notificationPermissionGranted: Boolean = false,
    currentDeviceId: String = "",
    languagePreference: String,
    biometricLockEnabled: Boolean = false,
    biometricLockTimeoutMinutes: Int = 1,
    preventScreenshots: Boolean = false,
    availableAppUpdate: MobileAppReleaseMetadata? = null,
    checkingAppUpdate: Boolean = false,
    appUpdateFeedback: String? = null,
    onBack: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onUpdateAppearance: (AppearancePreference) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onSelectBiometricTimeout: (Int) -> Unit = {},
    onTogglePreventScreenshots: (Boolean) -> Unit = {},
    onCheckForAppUpdate: () -> Unit = {},
    onClearAppUpdateFeedback: () -> Unit = {},
    onOpenUpdateUrl: (String) -> Unit = {},
    onOpenAccountSecurity: () -> Unit = {},
    onOpenServerManager: () -> Unit,
    onSwitchServer: (String) -> Unit,
    onRequestNotificationPermission: () -> Unit = {},
    onOpenSystemNotificationSettings: () -> Unit = {},
    onSyncPushDevice: () -> Unit = {},
    onSendLocalTestNotification: () -> Unit = {},
    onUnregisterDevice: (String) -> Unit,
    onLogout: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val appearance = workspaceState.appearance
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tr.settingsTitle, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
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
            // 1. General · Language / i18n
            item { SimplePointSectionHeader(title = tr.settingsGeneralSection) }
            item {
                SimplePointCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr.settingsLanguageTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.onSurfaceColor
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tr.settingsLanguageHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                    Spacer(Modifier.height(10.dp))
                    val langItems = listOf(
                        AppLanguageOption.SYSTEM.code to tr.settingsLanguageSystem,
                        AppLanguageOption.ZH_CN.code to tr.settingsLanguageZhCn,
                        AppLanguageOption.EN_US.code to tr.settingsLanguageEnUs,
                        AppLanguageOption.JA_JP.code to tr.settingsLanguageJaJp
                    )
                    langItems.forEachIndexed { idx, (code, label) ->
                        val selected = languagePreference.equals(code, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectLanguage(code) }
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) sp.primaryColor else sp.onSurfaceColor
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < langItems.lastIndex) {
                            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                        }
                    }
                }
            }

            // 2. Account-Synced Visual Appearance (`appearance.v1`)
            item {
                SimplePointSectionHeader(
                    title = tr.settingsAppearanceSection,
                    trailing = {
                        if (workspaceState.appearanceSyncPending) {
                            SimplePointStatusBadge(
                                label = tr.settingsAppearanceSyncPending,
                                tone = SemanticStatusTone.WARNING
                            )
                        }
                    }
                )
            }
            item {
                SimplePointCard {
                    Text(
                        text = tr.settingsPresetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceVariantColor
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = appearance.preset == AppearancePreset.CLASSIC,
                            onClick = { onUpdateAppearance(appearance.copy(preset = AppearancePreset.CLASSIC)) },
                            label = { Text(tr.settingsPresetClassic) }
                        )
                        FilterChip(
                            selected = appearance.preset == AppearancePreset.GOOGLE,
                            onClick = { onUpdateAppearance(appearance.copy(preset = AppearancePreset.GOOGLE)) },
                            label = { Text(tr.settingsPresetGoogle) }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = tr.settingsThemeModeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceVariantColor
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            ThemeMode.LIGHT to tr.settingsModeLight,
                            ThemeMode.DARK to tr.settingsModeDark,
                            ThemeMode.SYSTEM to tr.settingsModeSystem
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = appearance.mode == mode,
                                onClick = { onUpdateAppearance(appearance.copy(mode = mode)) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // 2.5 Security & Privacy (Online Devices & Account Security + Biometric Lock + Screenshot Protection)
            item { SimplePointSectionHeader(title = tr.settingsSecuritySection) }
            item {
                SimplePointCard(onClick = onOpenAccountSecurity) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DevicesOther,
                            contentDescription = null,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.profileAccountSecurityEntry,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor
                            )
                            Text(
                                text = tr.profileAccountSecuritySubtitle,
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
            item {
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = null,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.settingsBiometricTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor
                            )
                            Text(
                                text = tr.settingsBiometricSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        Switch(
                            checked = biometricLockEnabled,
                            onCheckedChange = onToggleBiometricLock
                        )
                    }
                    if (biometricLockEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = tr.settingsBiometricTimeoutLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = sp.onSurfaceVariantColor
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                0 to tr.settingsTimeoutImmediate,
                                1 to tr.settingsTimeout1Min,
                                5 to tr.settingsTimeout5Min,
                                15 to tr.settingsTimeout15Min
                            ).forEach { (minutes, label) ->
                                FilterChip(
                                    selected = biometricLockTimeoutMinutes == minutes,
                                    onClick = { onSelectBiometricTimeout(minutes) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.settingsPreventScreenshotsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor
                            )
                            Text(
                                text = tr.settingsPreventScreenshotsSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        Switch(
                            checked = preventScreenshots,
                            onCheckedChange = onTogglePreventScreenshots
                        )
                    }
                }
            }

            // 3. Multi-Server Connections
            item {
                SimplePointSectionHeader(
                    title = tr.settingsServerSection,
                    trailing = {
                        OutlinedButton(onClick = onOpenServerManager, shape = sp.buttonShape) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(tr.settingsManageServersButton)
                        }
                    }
                )
            }
            items(serverState.profiles, key = { it.serverId }) { profile ->
                val active = profile.serverId == serverState.activeServerId
                SimplePointCard(onClick = { if (!active) onSwitchServer(profile.serverId) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = profile.baseUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        SimplePointStatusBadge(
                            label = if (active) tr.settingsServerOnlineBadge else tr.settingsServerSwitchBadge,
                            tone = if (active) SemanticStatusTone.SUCCESS else SemanticStatusTone.DEFAULT
                        )
                    }
                }
            }

            // 4. Push Devices & Notification Delivery Status
            item {
                val isEn = tr.locale.startsWith("en", ignoreCase = true)
                val isJa = tr.locale.startsWith("ja", ignoreCase = true)
                SimplePointSectionHeader(
                    title = tr.settingsPushSection,
                    trailing = {
                        TextButton(onClick = onOpenSystemNotificationSettings) {
                            Text(if (isEn) "OS Settings" else if (isJa) "通知設定" else "系统通知设置")
                        }
                    }
                )
            }
            item {
                val isEn = tr.locale.startsWith("en", ignoreCase = true)
                val isJa = tr.locale.startsWith("ja", ignoreCase = true)
                val sseLabelAndTone = when (sseState) {
                    SseConnectionState.CONNECTED ->
                        (if (isEn) "Connected" else if (isJa) "接続済" else "实时已连接") to SemanticStatusTone.SUCCESS
                    SseConnectionState.CONNECTING ->
                        (if (isEn) "Connecting" else if (isJa) "接続中" else "连接中") to SemanticStatusTone.INFO
                    SseConnectionState.RECONNECTING ->
                        (if (isEn) "Reconnecting" else if (isJa) "再接続中" else "自动重连中") to SemanticStatusTone.WARNING
                    SseConnectionState.DISCONNECTED ->
                        (if (isEn) "Idle" else if (isJa) "未接続" else "未连接") to SemanticStatusTone.DEFAULT
                }
                val regLabelAndTone = when (deviceRegistrationStatus.mode) {
                    PushRegistrationMode.REGISTERED_VENDOR ->
                        (if (isEn) "Vendor Push Bound" else if (isJa) "ベンダー登録済" else "已绑定厂商推送") to SemanticStatusTone.SUCCESS
                    PushRegistrationMode.REGISTERED_SSE ->
                        (if (isEn) "SSE Channel Bound" else if (isJa) "SSE 登録済" else "已绑定实时通道 (SSE)") to SemanticStatusTone.SUCCESS
                    PushRegistrationMode.LOCAL_STREAM_ONLY ->
                        (if (isEn) "Local SSE Active" else if (isJa) "ローカルSSE稼働" else "应用内实时接收中") to SemanticStatusTone.INFO
                    PushRegistrationMode.PERMISSION_REQUIRED ->
                        (if (isEn) "Permission Needed" else if (isJa) "権限が必要" else "需开启通知权限") to SemanticStatusTone.WARNING
                    PushRegistrationMode.FAILED ->
                        (if (isEn) "Sync Failed" else if (isJa) "同期失敗" else "注册同步失败") to SemanticStatusTone.DANGER
                    PushRegistrationMode.UNREGISTERED ->
                        if (registeredDevices.any { it.deviceId == currentDeviceId }) {
                            (if (isEn) "Bound" else if (isJa) "登録済" else "本机已绑定") to SemanticStatusTone.SUCCESS
                        } else {
                            (if (isEn) "Not Bound" else if (isJa) "未登録" else "尚未绑定") to SemanticStatusTone.DEFAULT
                        }
                }

                SimplePointCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (notificationPermissionGranted) {
                                        Icons.Outlined.NotificationsActive
                                    } else {
                                        Icons.Outlined.NotificationsOff
                                    },
                                    contentDescription = null,
                                    tint = if (notificationPermissionGranted) sp.primaryColor else sp.onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isEn) "Notification Permission" else if (isJa) "通知権限" else "系统通知权限",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceColor
                                )
                            }
                            SimplePointStatusBadge(
                                label = if (notificationPermissionGranted) {
                                    if (isEn) "Enabled" else if (isJa) "許可済" else "已开启"
                                } else {
                                    if (isEn) "Disabled" else if (isJa) "未許可" else "未开启"
                                },
                                tone = if (notificationPermissionGranted) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isEn) "Real-Time Stream (SSE)" else if (isJa) "リアルタイム受信 (SSE)" else "应用实时通知流 (SSE)",
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceColor
                            )
                            SimplePointStatusBadge(label = sseLabelAndTone.first, tone = sseLabelAndTone.second)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isEn) "Device Binding" else if (isJa) "端末登録状態" else "本机通道状态",
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceColor
                            )
                            SimplePointStatusBadge(label = regLabelAndTone.first, tone = regLabelAndTone.second)
                        }

                        val hintText = deviceRegistrationStatus.detailMessage?.takeIf { it.isNotBlank() }
                            ?: if (!notificationPermissionGranted) {
                                if (isEn) "Enable system notifications to receive live approval and alert popups."
                                else "开启系统通知权限后，将自动注册本机通道并接收审批与系统通知提醒。"
                            } else {
                                if (isEn) "Real-time SSE notifications are active while running. Offline killed-app vendor push requires FCM/OEM credentials on the server."
                                else "当前已通过 SSE 实时通道接收审批与系统通知；应用被系统强杀后的离线推送需在服务端配置厂商/FCM 中继凭据。"
                            }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelSmall,
                            color = sp.onSurfaceVariantColor
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!notificationPermissionGranted) {
                                Button(
                                    onClick = onRequestNotificationPermission,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    shape = sp.buttonShape
                                ) {
                                    Text(if (isEn) "Enable Notifications" else if (isJa) "通知を許可" else "开启通知权限")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onSyncPushDevice,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    shape = sp.buttonShape
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isEn) "Sync Channel" else if (isJa) "再同期" else "重新同步")
                                }
                                OutlinedButton(
                                    onClick = onSendLocalTestNotification,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    shape = sp.buttonShape
                                ) {
                                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isEn) "Test Alert" else if (isJa) "テスト通知" else "测试通知")
                                }
                            }
                        }
                    }
                }
            }
            if (registeredDevices.isNotEmpty()) {
                items(registeredDevices, key = { it.deviceId }) { device ->
                    val isCurrentDevice = currentDeviceId.isNotBlank() && device.deviceId == currentDeviceId
                    val channelDisplay = when (device.pushChannel) {
                        MobilePushChannel.SSE -> "SSE 实时通道"
                        else -> device.pushChannel.name
                    }
                    SimplePointCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${device.platform.name} ($channelDisplay)" +
                                            (device.osVersion?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isCurrentDevice) {
                                        SimplePointStatusBadge(label = "本机", tone = SemanticStatusTone.PRIMARY)
                                    }
                                }
                                Text(
                                    text = "${tr.settingsTokenPreviewPrefix}${device.tokenPreview.ifBlank { "***" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val seen = TemporalFormatter.formatInstant(device.lastSeenAt)
                                if (seen.isNotBlank()) {
                                    Text(
                                        text = "最近活跃：$seen",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { onUnregisterDevice(device.deviceId) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = tr.settingsUnregisterDeviceCd,
                                    tint = sp.onSurfaceVariantColor
                                )
                            }
                        }
                    }
                }
            }

            // 5. About
            item { SimplePointSectionHeader(title = tr.settingsAboutSection) }
            item {
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tr.settingsVersionLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.BUILD_NUMBER})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = sp.onSurfaceColor
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "应用更新检查",
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceColor
                            )
                            val feedbackText = when {
                                appUpdateFeedback == "up_to_date" -> when {
                                    tr.locale.startsWith("en", ignoreCase = true) -> "You are already on the latest version"
                                    tr.locale.startsWith("ja", ignoreCase = true) -> "現在最新バージョンです"
                                    else -> "当前已是最新版本"
                                }
                                appUpdateFeedback?.startsWith("error:") == true ->
                                    appUpdateFeedback.removePrefix("error:")
                                availableAppUpdate != null ->
                                    "发现新版本 v${availableAppUpdate.latestVersion}" +
                                        (availableAppUpdate.latestBuildNumber?.let { " (Build $it)" } ?: "")
                                else -> "启动时自动检查，也可点击立即手动检查"
                            }
                            Text(
                                text = feedbackText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (appUpdateFeedback?.startsWith("error:") == true) {
                                    MaterialTheme.colorScheme.error
                                } else if (availableAppUpdate != null) {
                                    sp.primaryColor
                                } else {
                                    sp.onSurfaceVariantColor
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onClearAppUpdateFeedback()
                                onCheckForAppUpdate()
                            },
                            enabled = !checkingAppUpdate,
                            shape = sp.buttonShape
                        ) {
                            if (checkingAppUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(if (checkingAppUpdate) "检查中" else "检查更新")
                        }
                    }
                    availableAppUpdate?.let { release ->
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = sp.outlineVariantColor,
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tr.appUpdateTitlePrefix}${release.latestVersion}" +
                                        (release.latestBuildNumber?.let { " (Build $it)" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.primaryColor
                                )
                                release.releaseNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                                    Text(
                                        text = notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            release.resolveDownloadUrl("android")?.takeIf { it.isNotBlank() }?.let { url ->
                                TextButton(onClick = { onOpenUpdateUrl(url) }) {
                                    Text(tr.appUpdateDownloadAction)
                                }
                            }
                        }
                    }
                    serverState.activeDiscovery?.deploymentMode?.takeIf { it.isNotBlank() }?.let { mode ->
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = sp.outlineVariantColor,
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr.settingsDeploymentModeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                            SimplePointStatusBadge(
                                label = mode.uppercase(),
                                tone = SemanticStatusTone.INFO
                            )
                        }
                    }
                }
            }

            // 6. Account Sign Out (guarded by confirmation dialog)
            item { SimplePointSectionHeader(title = tr.settingsAccountSection) }
            item {
                Surface(
                    onClick = { showLogoutConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = sp.cardShape,
                    color = sp.surfaceColor,
                    border = BorderStroke(1.dp, Color(sp.colors.error).copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = Color(sp.colors.error),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = tr.settingsLogoutButton,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = Color(sp.colors.error)
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            shape = sp.modalShape,
            title = { Text(tr.settingsLogoutConfirmTitle) },
            text = {
                Text(
                    text = tr.settingsLogoutConfirmBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                    shape = sp.buttonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(sp.colors.error))
                ) {
                    Text(tr.settingsLogoutConfirmAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(tr.cancel)
                }
            }
        )
    }
}
