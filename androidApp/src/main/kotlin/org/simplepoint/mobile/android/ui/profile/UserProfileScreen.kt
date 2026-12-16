package org.simplepoint.mobile.android.ui.profile

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.i18n.resolveServerI18nLabel
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.theme.TenantMarkBadge
import org.simplepoint.mobile.android.theme.UserAvatar
import org.simplepoint.mobile.android.theme.tenantTypeSemanticTone
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.profile.CurrentUserProfileView
import org.simplepoint.mobile.feature.profile.UserProfileUiState
import org.simplepoint.mobile.feature.profile.UserProfileUpdateRequest
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState

/**
 * Full User Profile / Personal Home screen aligned with SimplePoint Web `/profile` (`about`,
 * `organization`, avatar upload, and password change).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserProfileScreen(
    state: UserProfileUiState,
    workspaceState: WorkspaceUiState,
    imageUrlResolver: (String) -> String?,
    authHeadersProvider: suspend () -> Map<String, String>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onPickAvatarFromGallery: () -> Unit,
    onCaptureAvatarFromCamera: () -> Unit,
    onSaveProfile: (UserProfileUpdateRequest) -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, confirmPassword: String) -> Unit,
    onSendEmailVerificationCode: () -> Unit = {},
    onConfirmEmailVerificationCode: (String) -> Unit = {},
    onClearFeedback: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val context = LocalContext.current
    val profile = state.profile

    var showAvatarSheet by remember { mutableStateOf(false) }
    var showPasswordSheet by remember { mutableStateOf(false) }
    var showVerifyEmailSheet by remember { mutableStateOf(false) }

    // Editable draft synced when profile refreshes
    var nickname by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.nickname.orEmpty()) }
    var fullName by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.name.orEmpty()) }
    var gender by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.gender.orEmpty()) }
    var familyName by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.familyName.orEmpty()) }
    var givenName by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.givenName.orEmpty()) }
    val originalBirthdateDate = remember(profile?.birthdate) { extractCalendarDate(profile?.birthdate) }
    var birthdate by remember(profile?.id, profile?.updatedAt) { mutableStateOf(originalBirthdateDate) }
    var email by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.email.orEmpty()) }
    var phoneNumber by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.phoneNumber.orEmpty()) }
    var address by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.address.orEmpty()) }
    var website by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.website.orEmpty()) }
    var bio by remember(profile?.id, profile?.updatedAt) { mutableStateOf(profile?.profile.orEmpty()) }

    val isDirty = remember(
        profile, nickname, fullName, gender, familyName, givenName,
        birthdate, email, phoneNumber, address, website, bio
    ) {
        profile != null && (
            nickname.trim() != profile.nickname.orEmpty().trim() ||
                fullName.trim() != profile.name.orEmpty().trim() ||
                gender.trim() != profile.gender.orEmpty().trim() ||
                familyName.trim() != profile.familyName.orEmpty().trim() ||
                givenName.trim() != profile.givenName.orEmpty().trim() ||
                birthdate.trim() != originalBirthdateDate ||
                email.trim() != profile.email.orEmpty().trim() ||
                phoneNumber.trim() != profile.phoneNumber.orEmpty().trim() ||
                address.trim() != profile.address.orEmpty().trim() ||
                website.trim() != profile.website.orEmpty().trim() ||
                bio.trim() != profile.profile.orEmpty().trim()
            )
    }

    LaunchedEffect(state.statusMessage) {
        val code = state.statusMessage ?: return@LaunchedEffect
        val text = when (code) {
            "profile_saved" -> tr.userProfileSaveSuccess
            "avatar_updated" -> tr.userProfileAvatarUpdated
            "password_changed" -> {
                showPasswordSheet = false
                tr.userProfilePasswordChanged
            }
            "email_verification_sent" -> "邮箱验证码已发送，请查收邮件"
            "email_verified" -> {
                showVerifyEmailSheet = false
                "邮箱已验证"
            }
            else -> code
        }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        onClearFeedback()
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tr.userProfileTitle, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        IconButton(onClick = onRefresh, enabled = !state.loadingProfile) {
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
            if (state.loadingProfile || state.savingProfile || state.uploadingAvatar) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = sp.primaryColor
                    )
                }
            }

            state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                item { SimplePointErrorBanner(message = err) }
            }

            // 1. Editable Avatar & Identity Hero Card
            item {
                val displayName = profile?.displayName?.ifBlank { null }
                    ?: workspaceState.user?.displayName?.ifBlank { null }
                    ?: tr.defaultLoggedInUser
                val avatarUrl = profile?.picture ?: workspaceState.user?.picture
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clickable(enabled = !state.uploadingAvatar) { showAvatarSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatar(
                                name = displayName,
                                avatarUrl = avatarUrl,
                                size = 76.dp,
                                imageUrlResolver = imageUrlResolver,
                                authHeadersProvider = authHeadersProvider
                            )
                            if (state.uploadingAvatar) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(sp.primaryColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = tr.userProfileChangeAvatar,
                                        tint = sp.onPrimaryColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(
                                profile?.email?.takeIf { it.isNotBlank() } ?: workspaceState.user?.email?.takeIf { it.isNotBlank() },
                                profile?.phoneNumber?.takeIf { it.isNotBlank() } ?: workspaceState.user?.phoneNumber?.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = profile?.profile?.takeIf { it.isNotBlank() } ?: tr.userProfileBioEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (workspaceState.roles.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    workspaceState.roles.take(4).forEach { role ->
                                        SimplePointStatusBadge(
                                            label = resolveServerI18nLabel(role.displayName, tr.myPermissionsNameUnavailable),
                                            tone = if (role.resolvedRoleId == workspaceState.activeRole?.resolvedRoleId) {
                                                SemanticStatusTone.PRIMARY
                                            } else {
                                                SemanticStatusTone.DEFAULT
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Organization & Workspaces Section
            item { SimplePointSectionHeader(title = tr.userProfileOrgSection) }
            item {
                val isPlatform = workspaceState.workspaceContext?.scopeType == WorkspaceScopeType.PLATFORM ||
                    workspaceState.workspaceContext?.scopeType == WorkspaceScopeType.SYSTEM
                val org = state.organization
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(sp.selectedColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Apartment,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.userProfileDepartmentLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = sp.onSurfaceVariantColor
                            )
                            val resolvedOrgPath = org?.path
                                ?.map { resolveServerI18nLabel(it, tr.myPermissionsNameUnavailable) }
                                ?.filter { it.isNotBlank() }
                                .orEmpty()
                            val deptTitle = when {
                                isPlatform -> tr.userProfilePlatformNoDepartment
                                org != null && (!org.name.isNullOrBlank() || resolvedOrgPath.isNotEmpty()) -> {
                                    org.name?.takeIf { it.isNotBlank() }
                                        ?.let { resolveServerI18nLabel(it, tr.myPermissionsNameUnavailable) }
                                        ?: resolvedOrgPath.last()
                                }
                                else -> tr.userProfileDepartmentUnassigned
                            }
                            Text(
                                text = deptTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor
                            )
                            if (!isPlatform && resolvedOrgPath.size > 1) {
                                Text(
                                    text = resolvedOrgPath.joinToString(" / "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                        }
                    }

                    if (workspaceState.tenants.isNotEmpty()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = sp.outlineVariantColor,
                            thickness = 0.5.dp
                        )
                        Text(
                            text = tr.userProfileWorkspacesLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = sp.onSurfaceVariantColor
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            workspaceState.tenants.forEach { tenant ->
                                val isCurrent = tenant.tenantId == workspaceState.activeTenant?.tenantId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TenantMarkBadge(
                                        tenantType = tenant.tenantType,
                                        tenantLogo = tenant.tenantLogo,
                                        size = 32.dp,
                                        imageUrlResolver = imageUrlResolver,
                                        authHeadersProvider = authHeadersProvider
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tr.tenantDisplayName(tenant),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                            color = sp.onSurfaceColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tr.tenantTypeLabel(tenant.tenantType),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    }
                                    if (isCurrent) {
                                        SimplePointStatusBadge(
                                            label = tr.currentBadge,
                                            tone = tenantTypeSemanticTone(tenant.tenantType)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Account Overview & Change Password
            item { SimplePointSectionHeader(title = tr.userProfileAccountInfoSection) }
            item {
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = if (profile?.twoFactorEnabled == true) Color(0xFF0F9D58) else sp.onSurfaceVariantColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tr.userProfileTwoFactorLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = sp.onSurfaceColor
                            )
                        }
                        SimplePointStatusBadge(
                            label = if (profile?.twoFactorEnabled == true) {
                                tr.userProfileTwoFactorEnabled
                            } else {
                                tr.userProfileTwoFactorDisabled
                            },
                            tone = if (profile?.twoFactorEnabled == true) {
                                SemanticStatusTone.SUCCESS
                            } else {
                                SemanticStatusTone.DEFAULT
                            }
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp
                    )
                    AccountMetaRow(
                        label = tr.userProfileJoinedAtLabel,
                        value = profile?.createdAt?.let { TemporalFormatter.formatInstant(it) } ?: tr.emptyDash
                    )
                    Spacer(Modifier.height(6.dp))
                    AccountMetaRow(
                        label = tr.userProfileUpdatedAtLabel,
                        value = profile?.updatedAt?.let { TemporalFormatter.formatInstant(it) } ?: tr.emptyDash
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showPasswordSheet = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tr.userProfileChangePasswordTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor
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

            // 4. Editable Detailed Profile Form
            item { SimplePointSectionHeader(title = tr.userProfileEditSection) }
            item {
                SimplePointCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = nickname,
                            onValueChange = { nickname = it },
                            label = { Text(tr.userProfileNicknameLabel) },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text(tr.userProfileFullNameLabel) },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = tr.userProfileGenderLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = sp.onSurfaceVariantColor
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "" to tr.userProfileGenderUnset,
                                "male" to tr.userProfileGenderMale,
                                "female" to tr.userProfileGenderFemale,
                                "other" to tr.userProfileGenderOther
                            ).forEach { (value, label) ->
                                FilterChip(
                                    selected = gender.equals(value, ignoreCase = true),
                                    onClick = { gender = value },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = familyName,
                                onValueChange = { familyName = it },
                                label = { Text(tr.userProfileFamilyNameLabel) },
                                singleLine = true,
                                shape = sp.inputShape,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = givenName,
                                onValueChange = { givenName = it },
                                label = { Text(tr.userProfileGivenNameLabel) },
                                singleLine = true,
                                shape = sp.inputShape,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = birthdate,
                            onValueChange = { birthdate = it },
                            label = { Text(tr.userProfileBirthdateLabel) },
                            placeholder = { Text("1995-06-15") },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text(tr.userProfileEmailLabel) },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val savedEmail = profile?.email?.trim().orEmpty()
                        if (savedEmail.isNotEmpty()) {
                            val isEmailVerified = profile?.emailVerified == true
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "邮箱验证状态",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = sp.onSurfaceVariantColor
                                    )
                                    SimplePointStatusBadge(
                                        label = if (isEmailVerified) "已验证" else "未验证",
                                        tone = if (isEmailVerified) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING
                                    )
                                }
                                if (!isEmailVerified && email.trim().equals(savedEmail, ignoreCase = true)) {
                                    OutlinedButton(
                                        onClick = { showVerifyEmailSheet = true },
                                        shape = sp.buttonShape
                                    ) {
                                        Text("验证邮箱")
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text(tr.userProfilePhoneLabel) },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text(tr.userProfileAddressLabel) },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = website,
                            onValueChange = { website = it },
                            label = { Text(tr.userProfileWebsiteLabel) },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = { Text(tr.userProfileBioLabel) },
                            minLines = 3,
                            maxLines = 5,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                val resolvedBirthdate = when {
                                    birthdate.trim() == originalBirthdateDate -> profile?.birthdate
                                    birthdate.trim().isEmpty() -> null
                                    birthdate.trim().length == 10 -> "${birthdate.trim()}T00:00:00Z"
                                    else -> birthdate.trim()
                                }
                                onSaveProfile(
                                    UserProfileUpdateRequest(
                                        name = fullName.trim().ifEmpty { null },
                                        nickname = nickname.trim(),
                                        email = email.trim().ifEmpty { null },
                                        phoneNumber = phoneNumber.trim().ifEmpty { null },
                                        picture = profile?.picture,
                                        address = address.trim().ifEmpty { null },
                                        birthdate = resolvedBirthdate,
                                        familyName = familyName.trim().ifEmpty { null },
                                        givenName = givenName.trim().ifEmpty { null },
                                        middleName = profile?.middleName,
                                        gender = gender.trim().ifEmpty { null },
                                        profile = bio.trim().ifEmpty { null },
                                        website = website.trim().ifEmpty { null },
                                        locale = profile?.locale,
                                        zoneinfo = profile?.zoneinfo
                                    )
                                )
                            },
                            enabled = isDirty && nickname.trim().isNotEmpty() && !state.savingProfile,
                            shape = sp.buttonShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (state.savingProfile) tr.formSubmittingLabel else tr.save)
                        }
                    }
                }
            }
        }
    }

    // Avatar Source Picker Sheet
    if (showAvatarSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarSheet = false },
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr.userProfileChangeAvatar,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                Surface(
                    onClick = {
                        showAvatarSheet = false
                        onPickAvatarFromGallery()
                    },
                    shape = sp.cardShape,
                    color = sp.surfaceContainerColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = sp.primaryColor)
                        Text(tr.userProfileAvatarGallery, style = MaterialTheme.typography.bodyLarge, color = sp.onSurfaceColor)
                    }
                }
                Surface(
                    onClick = {
                        showAvatarSheet = false
                        onCaptureAvatarFromCamera()
                    },
                    shape = sp.cardShape,
                    color = sp.surfaceContainerColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = sp.primaryColor)
                        Text(tr.userProfileAvatarCamera, style = MaterialTheme.typography.bodyLarge, color = sp.onSurfaceColor)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Change Password Sheet
    if (showPasswordSheet) {
        ChangePasswordSheet(
            submitting = state.changingPassword,
            onDismiss = { showPasswordSheet = false },
            onSubmit = onChangePassword
        )
    }

    // Verify Email Sheet
    if (showVerifyEmailSheet) {
        var verifyCode by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showVerifyEmailSheet = false },
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "验证邮箱地址",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                Text(
                    text = "当前绑定邮箱：${profile?.email.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
                if (state.emailVerificationStatus?.mailConfigured == false) {
                    SimplePointErrorBanner(message = "系统尚未配置邮件服务，请联系管理员在系统设置中配置发信邮箱")
                }
                OutlinedButton(
                    onClick = onSendEmailVerificationCode,
                    enabled = !state.sendingEmailCode,
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.sendingEmailCode) "正在发送验证码…" else "发送 6 位邮箱验证码")
                }
                OutlinedTextField(
                    value = verifyCode,
                    onValueChange = { input -> verifyCode = input.filter { it.isDigit() }.take(6) },
                    label = { Text("输入 6 位验证码") },
                    singleLine = true,
                    shape = sp.inputShape,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onConfirmEmailVerificationCode(verifyCode) },
                    enabled = verifyCode.length == 6 && !state.confirmingEmailCode,
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.confirmingEmailCode) "正在验证…" else "确认验证")
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePasswordSheet(
    submitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPassword: String, newPassword: String, confirmPassword: String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var currentPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sp.surfaceColor,
        shape = sp.modalShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = tr.userProfileChangePasswordTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            localError?.let { SimplePointErrorBanner(message = it) }

            val transformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation()
            val toggleIcon: @Composable () -> Unit = {
                IconButton(onClick = { showPwd = !showPwd }) {
                    Icon(
                        imageVector = if (showPwd) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = null
                    )
                }
            }

            OutlinedTextField(
                value = currentPwd,
                onValueChange = {
                    currentPwd = it
                    localError = null
                },
                label = { Text(tr.userProfileCurrentPasswordLabel) },
                singleLine = true,
                visualTransformation = transformation,
                trailingIcon = toggleIcon,
                shape = sp.inputShape,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newPwd,
                onValueChange = {
                    newPwd = it
                    localError = null
                },
                label = { Text(tr.userProfileNewPasswordLabel) },
                singleLine = true,
                visualTransformation = transformation,
                shape = sp.inputShape,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = confirmPwd,
                onValueChange = {
                    confirmPwd = it
                    localError = null
                },
                label = { Text(tr.userProfileConfirmPasswordLabel) },
                singleLine = true,
                visualTransformation = transformation,
                shape = sp.inputShape,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !submitting,
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) { Text(tr.cancel) }
                Button(
                    onClick = {
                        when {
                            newPwd.length < 6 -> localError = tr.userProfilePasswordTooShort
                            newPwd != confirmPwd -> localError = tr.userProfilePasswordMismatch
                            else -> onSubmit(currentPwd, newPwd, confirmPwd)
                        }
                    },
                    enabled = !submitting && currentPwd.isNotEmpty() && newPwd.isNotEmpty() && confirmPwd.isNotEmpty(),
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) { Text(if (submitting) tr.formSubmittingLabel else tr.confirm) }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AccountMetaRow(label: String, value: String) {
    val sp = LocalSimplePointTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = sp.onSurfaceColor
        )
    }
}

private fun extractCalendarDate(iso: String?): String {
    val raw = iso?.trim().orEmpty()
    if (raw.length >= 10 && raw[4] == '-' && raw[7] == '-') {
        return raw.substring(0, 10)
    }
    return ""
}
