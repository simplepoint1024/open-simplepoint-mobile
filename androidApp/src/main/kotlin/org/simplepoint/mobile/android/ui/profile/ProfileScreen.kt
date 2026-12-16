package org.simplepoint.mobile.android.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.i18n.resolveServerI18nLabel
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.theme.TenantMarkBadge
import org.simplepoint.mobile.android.theme.UserAvatar
import org.simplepoint.mobile.android.theme.tenantTypeSemanticTone
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.ThemeMode
import org.simplepoint.mobile.core.server.ServerRegistryState
import org.simplepoint.mobile.feature.profile.CurrentUserProfileView
import org.simplepoint.mobile.feature.profile.ProfileOrganizationView
import org.simplepoint.mobile.feature.workspace.CurrentRole
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState

/**
 * Simplified, evenly aligned top-level "Me / 我的" hub:
 * 1. Personal Identity Hero Card (authoritative OSS avatar + name + contact + department + role -> User Profile);
 * 2. Active Workspace & Role Switcher Card;
 * 3. Unified Account & Settings Card (My Permissions, Account Security, Settings — keeping language,
 *    appearance, server switching, push devices, and sign-out strictly inside dedicated Settings).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    serverState: ServerRegistryState,
    workspaceState: WorkspaceUiState,
    profile: CurrentUserProfileView? = null,
    organization: ProfileOrganizationView? = null,
    onlineSessionCount: Int = 0,
    languagePreference: String,
    tenantLogoUrlResolver: (String) -> String?,
    tenantLogoHeadersProvider: suspend () -> Map<String, String>,
    onOpenUserProfile: () -> Unit = {},
    onOpenMyPermissions: () -> Unit = {},
    onOpenAccountSecurity: () -> Unit = {},
    onOpenTenantSwitcher: () -> Unit,
    onSwitchRole: (CurrentRole) -> Unit,
    onOpenSettings: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val user = workspaceState.user
    val appearance = workspaceState.appearance

    val displayName = profile?.nickname?.takeIf { it.isNotBlank() }
        ?: profile?.name?.takeIf { it.isNotBlank() }
        ?: user?.displayName?.takeIf { it.isNotBlank() }
        ?: tr.defaultLoggedInUser
    val effectiveAvatarUrl = profile?.picture?.takeIf { it.isNotBlank() }
        ?: user?.picture?.takeIf { it.isNotBlank() }
    val subtitle = listOfNotNull(
        profile?.email?.takeIf { it.isNotBlank() } ?: user?.email?.takeIf { it.isNotBlank() },
        profile?.phoneNumber?.takeIf { it.isNotBlank() } ?: user?.phoneNumber?.takeIf { it.isNotBlank() }
    ).firstOrNull()
        ?: serverState.activeProfile?.displayName.orEmpty()
    val orgTrail = organization?.path
        ?.map { resolveServerI18nLabel(it, tr.myPermissionsNameUnavailable) }
        ?.filter { it.isNotBlank() }
        ?.takeIf { it.isNotEmpty() }
        ?.joinToString(" / ")
        ?: organization?.name?.takeIf { it.isNotBlank() }?.let { resolveServerI18nLabel(it, tr.myPermissionsNameUnavailable) }

    val themeModeLabel = when (appearance.mode) {
        ThemeMode.DARK -> tr.settingsModeDark
        ThemeMode.SYSTEM -> tr.settingsModeSystem
        ThemeMode.LIGHT -> tr.settingsModeLight
    }
    val settingsSummary = "${tr.languageDisplayName(languagePreference)} · $themeModeLabel"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(sp.workspaceColor),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Personal Identity Hero Card (taps directly into User Profile / Home)
        item(key = "profile_identity_hero") {
            SimplePointCard(onClick = onOpenUserProfile) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UserAvatar(
                        name = displayName,
                        avatarUrl = effectiveAvatarUrl,
                        size = 58.dp,
                        imageUrlResolver = tenantLogoUrlResolver,
                        authHeadersProvider = tenantLogoHeadersProvider
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!orgTrail.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = orgTrail,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        workspaceState.activeRole?.displayName?.takeIf { it.isNotBlank() }?.let { roleName ->
                            Spacer(Modifier.height(6.dp))
                            SimplePointStatusBadge(
                                label = resolveServerI18nLabel(roleName, tr.myPermissionsNameUnavailable),
                                tone = SemanticStatusTone.PRIMARY
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = tr.profileUserHomeEntry,
                        tint = sp.onSurfaceVariantColor
                    )
                }
            }
        }

        // 2. Active Workspace (Tenant Icon + Name + Switcher) & Role Selector
        workspaceState.activeTenant?.let { tenant ->
            item(key = "profile_workspace_header") {
                SimplePointSectionHeader(title = tr.profileCurrentWorkspaceTitle)
            }
            item(key = "profile_workspace_card") {
                val canSwitch = workspaceState.tenants.size > 1
                SimplePointCard(onClick = if (canSwitch) onOpenTenantSwitcher else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TenantMarkBadge(
                            tenantType = tenant.tenantType,
                            tenantLogo = tenant.tenantLogo,
                            size = 42.dp,
                            imageUrlResolver = tenantLogoUrlResolver,
                            authHeadersProvider = tenantLogoHeadersProvider
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.tenantDisplayName(tenant),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            SimplePointStatusBadge(
                                label = tr.tenantTypeLabel(tenant.tenantType),
                                tone = tenantTypeSemanticTone(tenant.tenantType)
                            )
                        }
                        if (canSwitch) {
                            Text(
                                text = tr.switchAction,
                                style = MaterialTheme.typography.labelMedium,
                                color = sp.primaryColor,
                                fontWeight = FontWeight.Medium
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = tr.switchWorkspaceTitle,
                                tint = sp.onSurfaceVariantColor
                            )
                        }
                    }

                    if (workspaceState.roles.size > 1) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = sp.outlineVariantColor,
                            thickness = 0.5.dp
                        )
                        Text(
                            text = tr.profileRoleTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = sp.onSurfaceVariantColor
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            workspaceState.roles.forEach { role ->
                                val roleLabel = resolveServerI18nLabel(role.displayName, tr.myPermissionsNameUnavailable)
                                FilterChip(
                                    selected = role.resolvedRoleId == workspaceState.activeRole?.resolvedRoleId,
                                    onClick = { onSwitchRole(role) },
                                    label = { Text(roleLabel) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Clean Unified Account & Settings Card
        item(key = "profile_menu_group") {
            SimplePointCard {
                ProfileMenuRow(
                    icon = Icons.Outlined.VerifiedUser,
                    iconTint = Color(0xFF1677FF),
                    title = tr.profileMyPermissionsEntry,
                    trailingValue = workspaceState.activeRole?.displayName?.takeIf { it.isNotBlank() }?.let {
                        resolveServerI18nLabel(it, tr.myPermissionsNameUnavailable)
                    }.orEmpty(),
                    onClick = onOpenMyPermissions
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = sp.outlineVariantColor,
                    thickness = 0.5.dp
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.Security,
                    iconTint = Color(0xFF0F9D58),
                    title = tr.profileAccountSecurityEntry,
                    trailingValue = if (onlineSessionCount > 0) {
                        String.format(tr.profileOnlineDevicesFormat, onlineSessionCount)
                    } else {
                        ""
                    },
                    onClick = onOpenAccountSecurity
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = sp.outlineVariantColor,
                    thickness = 0.5.dp
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.Settings,
                    iconTint = sp.onSurfaceVariantColor,
                    title = tr.profileSettingsEntryTitle,
                    trailingValue = settingsSummary,
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    trailingValue: String,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = sp.onSurfaceColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailingValue.isNotBlank()) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.labelMedium,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = sp.onSurfaceVariantColor,
            modifier = Modifier.size(18.dp)
        )
    }
}
