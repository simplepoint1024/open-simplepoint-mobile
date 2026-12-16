package org.simplepoint.mobile.android.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.R
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.i18n.AppLanguageOption
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.ServerProfile
import org.simplepoint.mobile.core.server.ServerRegistryState

@Composable
fun ServerOnboardingScreen(
    registryState: ServerRegistryState,
    connecting: Boolean,
    errorMessage: String?,
    sessionExpiredNotice: String?,
    languagePreference: String,
    onSelectLanguage: (String) -> Unit,
    onConnectServer: (String) -> Unit,
    onSelectSavedServer: (String) -> Unit,
    onRemoveSavedServer: (String) -> Unit,
    onStartBrowserLogin: () -> Unit,
    onOpenQrScanner: () -> Unit = {}
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var serverUrl by remember(registryState.activeProfile?.baseUrl) {
        mutableStateOf(registryState.activeProfile?.baseUrl ?: "https://")
    }
    var showLanguageMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(sp.workspaceColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header with Official SimplePoint Platform Icon + Quick Language Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp)),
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
                        modifier = Modifier.size(56.dp)
                    )
                }
                Column {
                    Text(
                        text = "SimplePoint",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = sp.onSurfaceColor
                    )
                    Text(
                        text = tr.appBrandTagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                TextButton(onClick = { showLanguageMenu = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = tr.languageQuickLabel,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = tr.languageDisplayName(languagePreference),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                DropdownMenu(
                    expanded = showLanguageMenu,
                    onDismissRequest = { showLanguageMenu = false }
                ) {
                    listOf(
                        AppLanguageOption.SYSTEM.code to tr.settingsLanguageSystem,
                        AppLanguageOption.ZH_CN.code to tr.settingsLanguageZhCn,
                        AppLanguageOption.EN_US.code to tr.settingsLanguageEnUs,
                        AppLanguageOption.JA_JP.code to tr.settingsLanguageJaJp
                    ).forEach { (code, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                showLanguageMenu = false
                                onSelectLanguage(code)
                            }
                        )
                    }
                }
            }
        }

        if (!sessionExpiredNotice.isNullOrBlank()) {
            SimplePointErrorBanner(message = sessionExpiredNotice)
        }
        if (!errorMessage.isNullOrBlank()) {
            SimplePointErrorBanner(message = errorMessage)
        }

        // Server Discovery Card
        SimplePointCard {
            Text(
                text = tr.connectServerTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr.connectServerHint,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr.serverUrlLabel) },
                placeholder = { Text(tr.serverUrlPlaceholder) },
                leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
                singleLine = true,
                shape = sp.inputShape,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!connecting && serverUrl.isNotBlank()) onConnectServer(serverUrl) }
                )
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onConnectServer(serverUrl) },
                enabled = !connecting && serverUrl.isNotBlank(),
                shape = sp.buttonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (connecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = sp.onPrimaryColor
                    )
                } else {
                    Text(tr.connectServerButton)
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenQrScanner,
                enabled = !connecting,
                shape = sp.buttonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(tr.scanQrConnectServer)
            }
        }

        // Active Discovered Server -> OAuth 2.1 PKCE Login Card
        val activeDiscovery: MobileDiscoveryDocument? = registryState.activeDiscovery
        if (activeDiscovery != null) {
            SimplePointCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeDiscovery.serverName.ifBlank { activeDiscovery.apiBaseUrl },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = activeDiscovery.apiBaseUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SimplePointStatusBadge(
                        label = activeDiscovery.deploymentMode.uppercase(),
                        tone = SemanticStatusTone.INFO
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = tr.browserLoginHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onStartBrowserLogin,
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(tr.browserLoginButton)
                }
            }
        }

        // Saved Servers Directory
        if (registryState.profiles.isNotEmpty()) {
            SimplePointSectionHeader(title = tr.savedServersTitle)
            registryState.profiles.forEach { profile: ServerProfile ->
                val isSelected = profile.serverId == registryState.activeServerId
                SimplePointCard(onClick = { onSelectSavedServer(profile.serverId) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    SimplePointStatusBadge(
                                        label = tr.currentBadge,
                                        tone = SemanticStatusTone.PRIMARY
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = profile.baseUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isSelected) {
                            OutlinedButton(
                                onClick = { onSelectSavedServer(profile.serverId) },
                                shape = sp.buttonShape
                            ) {
                                Text(tr.switchAction)
                            }
                        }
                        IconButton(onClick = { onRemoveSavedServer(profile.serverId) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = tr.removeServerCd,
                                tint = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }
        }
    }
}
