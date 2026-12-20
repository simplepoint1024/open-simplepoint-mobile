package org.simplepoint.mobile.android.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.feature.attendance.PunchResultStatus
import org.simplepoint.mobile.feature.workspace.CurrentTenant

/**
 * Complete reactive UI string bundle for SimplePoint Mobile supporting Simplified Chinese (`zh-CN`),
 * English (`en-US`), and Japanese (`ja-JP`). Switches instantaneously across all screens without
 * recreating the Activity while keeping server `Accept-Language` and `@LocalizedField` in sync.
 */
@Immutable
interface MobileStrings {
    val locale: String
    // Common
    val appBrandTagline: String
    val restoringSession: String
    val back: String
    val refresh: String
    val cancel: String
    val confirm: String
    val save: String
    val delete: String
    val edit: String
    val clearSearch: String
    val currentBadge: String
    val switchAction: String
    val selectAction: String
    val loadMore: String
    val yesLabel: String
    val noLabel: String
    val emptyDash: String
    val unknownLabel: String

    // Bottom Navigation Tabs
    val tabHome: String
    val tabWorkflow: String
    val tabApps: String
    val tabContacts: String
    val tabProfile: String

    // Onboarding / Server Connection
    val connectServerTitle: String
    val connectServerHint: String
    val serverUrlLabel: String
    val serverUrlPlaceholder: String
    val connectServerButton: String
    val browserLoginHint: String
    val browserLoginButton: String
    val savedServersTitle: String
    val removeServerCd: String
    val upgradeRequiredPrefix: String
    val upgradeRequiredSuffix: String
    val selectValidServerError: String
    val sessionExpiredPrefix: String
    val sessionExpiredSuffix: String
    val languageQuickLabel: String

    // Top Bar & Tenant / Workspace Switcher
    val workspaceFallback: String
    val switchWorkspaceTitle: String
    val switchWorkspaceSubtitle: String
    val tenantTypeSystem: String
    val tenantTypePlatform: String
    val tenantTypeOrganization: String
    val tenantTypePersonal: String
    val tenantSystemSpaceName: String
    val tenantPersonalSpaceName: String
    val tenantPlatformSpaceName: String

    // Home / Workbench
    val homeOverviewTitle: String
    val kpiActiveItems: String
    val kpiOverdueItems: String
    val kpiPendingTodos: String
    val kpiUnreadNotifications: String
    val attendanceEntryTitle: String
    val attendanceEntrySubtitle: String
    val analyticsEntryTitle: String
    val analyticsEntrySubtitle: String
    val recentTodosTitle: String
    val duePrefix: String
    val notificationsTitle: String
    val markAllRead: String
    val notificationsEmptyTitle: String
    val notificationsEmptySubtitle: String
    val unreadBadge: String

    // Enterprise Portal
    val portalDefaultBadge: String
    val portalActiveBadge: String
    val portalDockExpand: String
    val portalDockCollapse: String
    val portalDockSwitch: String
    val portalSwitcherSheetTitle: String
    val portalCustomizeAction: String
    val portalCustomizeTitle: String
    val portalCustomizeSubtitle: String
    val portalLockedBadge: String
    val portalResetDefault: String
    val portalSaveLayout: String
    val portalOpenFullCockpit: String
    val portalOpenFormLedger: String

    // Workflow & Approval
    val workflowTabPending: String
    val workflowTabCompleted: String
    val workflowTabStarted: String
    val workflowTabCopied: String
    val workflowSearchPlaceholder: String
    val workflowEmptyPendingTitle: String
    val workflowEmptyCompletedTitle: String
    val workflowEmptyStartedTitle: String
    val workflowEmptyCopiedTitle: String
    val workflowEmptySubtitle: String
    val workflowBadgeCompleted: String
    val workflowBadgeClaimable: String
    val workflowBadgePending: String
    val businessKeyPrefix: String
    val workflowDetailTitle: String
    val workflowProcessName: String
    val workflowStarter: String
    val workflowBusinessKey: String
    val workflowStartedAt: String
    val workflowFormSummaryTitle: String
    val workflowProtectedFieldValue: String
    val workflowAuditTrailTitle: String
    val workflowAuditEmpty: String
    val workflowActorPrefix: String
    val workflowSystemActor: String
    val workflowClaimButton: String
    val workflowRejectButton: String
    val workflowApproveButton: String
    val workflowWithdrawButton: String
    val workflowApproveDialogTitle: String
    val workflowRejectDialogTitle: String
    val workflowWithdrawDialogTitle: String
    val workflowReasonRequiredHint: String
    val workflowCommentOptionalHint: String
    val workflowReasonPlaceholder: String
    val workflowApprovePlaceholder: String
    val confirmSubmit: String

    // Apps Directory & Low-Code Form Runtime
    val appsDefaultGroup: String
    val appsSearchPlaceholder: String
    val appsEmptyTitle: String
    val appsEmptySubtitle: String
    val appsNoMatchTitle: String
    val appsNoMatchSubtitle: String
    val recordsFallbackTitle: String
    val recordsTotalFormat: String
    val recordsSearchPlaceholder: String
    val recordsEmptyTitle: String
    val recordsEmptyCreateHint: String
    val recordsEmptyReadOnlyHint: String
    val recordsCreateButton: String
    val recordStateSubmitted: String
    val recordStateDraft: String
    val formViewTitle: String
    val formCreatePrefix: String
    val formEditPrefix: String
    val formPreviewFormulaCd: String
    val formSaveDraftButton: String
    val formSubmitButton: String
    val formSubmittingLabel: String
    val formOfflineDraftBadge: String
    val formOfflineDraftHint: String
    val formReadOnlyBadge: String
    val formRequiredMarkerHint: String
    val formSelectPlaceholder: String
    val formDatePlaceholder: String
    val formTimePlaceholder: String
    val formDateTimePlaceholder: String
    val formReferencePlaceholder: String
    val formReferenceSheetTitle: String
    val formReferenceSearchPlaceholder: String
    val formLocationHint: String
    val formLocationCapture: String
    val formLocationRelocate: String
    val formLocationMockBadge: String
    val formAttachmentHint: String
    val formAttachmentCaptureOnly: String
    val formAttachmentWatermarkPrefix: String
    val formSerialAutoBadge: String
    val formScheduleEmpty: String
    val formDetailRowCountFormat: String
    val formDetailAddRow: String
    val formDetailEmpty: String
    val formDetailNewRowTitle: String
    val formDetailRowIndexFormat: String
    val formDetailApplyButton: String
    val formUnsupportedNoticeFormat: String
    val formValidationSummaryFormat: String
    // PC-parity form components, jumps, attachments, relations & workflow start
    val formUserPlaceholder: String
    val formRolePlaceholder: String
    val formOrgPlaceholder: String
    val formTenantPlaceholder: String
    val formIdentitySearchPlaceholder: String
    val formCascaderTitle: String
    val formTransferTitle: String
    val formAttachmentUploadFile: String
    val formAttachmentTakePhoto: String
    val formAttachmentUploading: String
    val formAttachmentDownloadOpen: String
    val formAttachmentEmpty: String
    val formScheduleEditButton: String
    val formScheduleModeOnce: String
    val formScheduleModeCron: String
    val formScheduleModeInterval: String
    val formReferenceDrillThrough: String
    val formReferenceMappingTitle: String
    val formReferenceMappingSubtitle: String
    val formReferenceMappingApply: String
    val formReferenceMappingSnapshotBadge: String
    val formReferenceMappingDefaultBadge: String
    val formReferenceRefreshMapping: String
    val formRelatedRecordsTitle: String
    val formRelatedRecordsEmpty: String
    val formSystemMetadataTitle: String
    val formMetaTenant: String
    val formMetaDept: String
    val formMetaCreator: String
    val formMetaCreatedAt: String
    val formMetaUpdater: String
    val formMetaUpdatedAt: String
    val recordActionView: String
    val recordActionDelete: String
    val recordDeleteConfirmTitle: String
    val recordDeleteConfirmBody: String
    val recordActionStartApproval: String
    val workflowStartTitle: String
    val workflowStartSelectProcess: String
    val workflowStartNoProcess: String
    val workflowStartTitleLabel: String
    val workflowStartSubmitButton: String
    val workflowStartAcceptedTitle: String
    val workflowStartGoToApprovals: String
    val formActionReset: String
    val formActionApply: String
    val formActionClose: String
    val formActionOpenDialog: String
    val formActionOpenDrawer: String
    val formCalculatedAutoBadge: String
    val formLiveReferenceBadge: String

    // Attendance
    val attendanceTitle: String
    val attendanceSyncingGroup: String
    val attendanceSyncingShift: String
    val attendanceShiftFormat: String
    val attendanceTodayFallback: String
    val attendanceCheckInLabel: String
    val attendanceCheckOutLabel: String
    val attendanceMockDisabled: String
    val attendanceLocateAndPunch: String
    val attendanceFieldWorkPunch: String
    val attendanceServerClockTag: String
    val attendanceMockBlockedBadge: String
    val attendanceWifiVerifiedBadge: String
    val attendanceInGeofenceBadge: String
    val attendanceOutOfRangeBadge: String
    val attendancePendingLocationBadge: String
    val attendanceLocatingButton: String
    val attendanceRefreshLocationButton: String
    val attendanceTodayRecordsTitle: String
    val attendanceTodayEmptyTitle: String
    val attendanceTodayEmptySubtitle: String
    val attendanceMonthlyTitle: String
    val attendanceLoadMonthly: String
    val attendanceRefreshMonthly: String
    val attendanceDaysLabel: String
    val attendanceNormalLabel: String
    val attendanceLateEarlyLabel: String
    val attendanceFieldWorkLabel: String
    val attendancePrivacyTitle: String
    val attendancePrivacyBody: String
    val attendancePrivacyContinue: String
    val attendanceFieldWorkDialogTitle: String
    val attendanceFieldWorkReasonLabel: String
    val attendanceFieldWorkReasonPlaceholder: String
    val attendanceFieldWorkPhotoLabel: String
    val attendanceFieldWorkPhotoPlaceholder: String
    val attendanceFieldWorkPhotoBadge: String
    val attendanceFieldWorkSubmit: String
    val attendanceServerTimePrefix: String
    val attendanceFieldWorkReasonPrefix: String
    val attendancePermissionDenied: String

    // Analytics
    val analyticsTitle: String
    val analyticsEmptyTitle: String
    val analyticsEmptySubtitle: String
    val analyticsTruncatedBadge: String
    val analyticsNoBreakdownData: String
    val analyticsNoAlertRows: String
    val analyticsRowsCountFormat: String
    val analyticsFailClosedFallback: String
    val analyticsDateRangeAll: String
    val analyticsDateRangeLast7: String
    val analyticsDateRangeLast30: String
    val analyticsDateRangeThisMonth: String
    val analyticsDateRangeThisQuarter: String
    val analyticsDateRangeThisYear: String
    val analyticsNoTrendData: String
    val analyticsTargetFormat: String
    val analyticsUnsupportedWidget: String
    val pickerNoResults: String
    val pickerClearSelection: String
    val workflowCcUsersLabel: String
    val workflowStartVariablesTitle: String

    // Profile & Settings
    val defaultLoggedInUser: String
    val profileCurrentWorkspaceTitle: String
    val profileRoleTitle: String
    val profilePreferencesGroupTitle: String
    val profileSettingsEntryTitle: String
    val profileSettingsEntrySubtitle: String
    val profileAppearanceEntryTitle: String
    val profileLanguageEntryTitle: String
    val profileServersEntryTitle: String
    val profileDevicesEntryTitle: String
    val profileDevicesBoundFormat: String
    val profileDevicesUnbound: String
    val settingsTitle: String
    val settingsGeneralSection: String
    val settingsLanguageTitle: String
    val settingsLanguageHint: String
    val settingsLanguageSystem: String
    val settingsLanguageZhCn: String
    val settingsLanguageEnUs: String
    val settingsLanguageJaJp: String
    val settingsAppearanceSection: String
    val settingsAppearanceSyncPending: String
    val settingsPresetLabel: String
    val settingsPresetClassic: String
    val settingsPresetGoogle: String
    val settingsThemeModeLabel: String
    val settingsModeLight: String
    val settingsModeDark: String
    val settingsModeSystem: String
    val settingsServerSection: String
    val settingsManageServersButton: String
    val settingsServerOnlineBadge: String
    val settingsServerSwitchBadge: String
    val settingsPushSection: String
    val settingsPushEmpty: String
    val settingsTokenPreviewPrefix: String
    val settingsUnregisterDeviceCd: String
    val settingsAboutSection: String
    val settingsVersionLabel: String
    val settingsDeploymentModeLabel: String
    val settingsAccountSection: String
    val settingsLogoutButton: String
    val settingsLogoutConfirmTitle: String
    val settingsLogoutConfirmBody: String
    val settingsLogoutConfirmAction: String

    // Contacts
    val contactsTitle: String
    val contactsTabOrg: String
    val contactsTabExternal: String
    val contactsTabPersonal: String
    val contactsTabFavorites: String
    val contactsSearchMemberHint: String
    val contactsSearchExternalHint: String
    val contactsAllMembers: String
    val contactsMyDepartment: String
    val contactsIncludeSubOrgs: String
    val contactsFavoritesOnly: String
    val contactsLeaderBadge: String
    val contactsSelfBadge: String
    val contactsHiddenValue: String
    val contactsMaskedBadge: String
    val contactsMyProfileButton: String
    val contactsMyProfileTitle: String
    val contactsPrivacyHint: String
    val contactsPhoneVisibilityLabel: String
    val contactsEmailVisibilityLabel: String
    val contactsVisibilityVisible: String
    val contactsVisibilityMasked: String
    val contactsVisibilityHidden: String
    val contactsJobTitleLabel: String
    val contactsEmployeeNoLabel: String
    val contactsWorkPhoneLabel: String
    val contactsWorkEmailLabel: String
    val contactsWorkLocationLabel: String
    val contactsDepartmentLabel: String
    val contactsLeaderLabel: String
    val contactsPhoneLabel: String
    val contactsEmailLabel: String
    val contactsCompanyLabel: String
    val contactsGroupLabel: String
    val contactsAddressLabel: String
    val contactsRemarkLabel: String
    val contactsScopeLabel: String
    val contactsScopeAll: String
    val contactsScopePersonal: String
    val contactsScopeShared: String
    val contactsAllGroups: String
    val contactsNewExternal: String
    val contactsEditExternal: String
    val contactsNameLabel: String
    val contactsCallAction: String
    val contactsSmsAction: String
    val contactsEmailAction: String
    val contactsCopyAction: String
    val contactsSaveToPhoneAction: String
    val contactsStarAction: String
    val contactsUnstarAction: String
    val contactsCopiedToast: String
    val contactsEmptyMembers: String
    val contactsEmptyExternal: String
    val contactsEmptyFavorites: String
    val contactsDeleteConfirmTitle: String
    val contactsDeleteConfirmBody: String
    val contactsSubDepartments: String
    val contactsMemberCountSuffix: String

    // P0/P1 Security, Scanner, Search, Offline, Todos, Signature, Batch Approval, Release Update
    val moreActions: String
    val scanQrAction: String
    val close: String
    val scanQrConnectServer: String
    val scanQrTitle: String
    val scanQrHint: String
    val scanQrTorchOn: String
    val scanQrTorchOff: String
    val scanQrInvalidServer: String
    val scanQrResultTitle: String
    val scanQrCopyAction: String
    val globalSearchPlaceholder: String
    val globalSearchTitle: String
    val globalSearchEmpty: String
    val globalSearchSectionApps: String
    val globalSearchSectionContacts: String
    val globalSearchSectionWorkflows: String
    val globalSearchSectionTodos: String
    val pinnedAppsTitle: String
    val pinnedAppsManage: String
    val pinnedAppsDone: String
    val pinnedAppsHint: String
    val offlineBannerTitle: String
    val offlineBannerSubtitle: String
    val offlineCachedBadge: String
    val appUpdateTitlePrefix: String
    val appUpdateForceBadge: String
    val appUpdateDownloadAction: String
    val appUpdateDismissAction: String
    val todoNewAction: String
    val todoCreateTitle: String
    val todoTitleLabel: String
    val todoContentLabel: String
    val todoPriorityLabel: String
    val todoPriorityLow: String
    val todoPriorityNormal: String
    val todoPriorityHigh: String
    val todoPriorityUrgent: String
    val todoCreateSubmit: String
    val todoDeleteConfirmTitle: String
    val todoDeleteConfirmBody: String
    val todoEmptyTitle: String
    val workflowBatchModeAction: String
    val workflowBatchCancelAction: String
    val workflowBatchApproveAction: String
    val workflowBatchSelectedPrefix: String
    val workflowQuickPhrasesLabel: String
    val workflowQuickApprove1: String
    val workflowQuickApprove2: String
    val workflowQuickApprove3: String
    val workflowQuickReject1: String
    val workflowQuickReject2: String
    val workflowQuickReject3: String
    val settingsSecuritySection: String
    val settingsBiometricTitle: String
    val settingsBiometricSubtitle: String
    val settingsBiometricTimeoutLabel: String
    val settingsTimeoutImmediate: String
    val settingsTimeout1Min: String
    val settingsTimeout5Min: String
    val settingsTimeout15Min: String
    val settingsPreventScreenshotsTitle: String
    val settingsPreventScreenshotsSubtitle: String
    val biometricLockTitle: String
    val biometricLockSubtitle: String
    val biometricUnlockButton: String
    val biometricPromptTitle: String
    val biometricPromptSubtitle: String
    val formSignatureAction: String
    val formSignatureTitle: String
    val formSignatureHint: String
    val formSignatureClear: String
    val formSignatureConfirm: String
    val formImagePreviewTitle: String
    val formImageDownloadOpen: String
    val formScanFieldCd: String
    val viewColleagueCardHint: String

    // Phase 1: Attendance Auto-Refresh
    val attendanceAutoRefreshActive: String
    val attendanceJustUpdated: String
    val attendanceUpdatedSecondsAgoFormat: String
    val attendanceGrantLocationAction: String
    val attendanceAutoLocatingHint: String
    val attendancePermissionRequiredHint: String

    // Phase 1: Feishu/DingTalk Contacts Redesign
    val contactsOrgStructureEntry: String
    val contactsOrgStructureSubtitle: String
    val contactsMyDepartmentSubtitle: String
    val contactsStarredEntryTitle: String
    val contactsStarredEntrySubtitle: String
    val contactsExternalEntrySubtitle: String
    val contactsMyCardSubtitle: String
    val contactsFrequentTitle: String
    val contactsTopDepartmentsTitle: String
    val contactsSearchAllPlaceholder: String
    val contactsBackToHome: String

    // Phase 1: User Profile & My Permissions
    val profileUserHomeEntry: String
    val profileUserHomeSubtitle: String
    val profileMyPermissionsEntry: String
    val profileMyPermissionsSubtitle: String
    val userProfileTitle: String
    val userProfileChangeAvatar: String
    val userProfileAvatarGallery: String
    val userProfileAvatarCamera: String
    val userProfileAvatarUpdated: String
    val userProfileOrgSection: String
    val userProfileDepartmentLabel: String
    val userProfileDepartmentUnassigned: String
    val userProfilePlatformNoDepartment: String
    val userProfileWorkspacesLabel: String
    val userProfileAccountInfoSection: String
    val userProfileTwoFactorLabel: String
    val userProfileTwoFactorEnabled: String
    val userProfileTwoFactorDisabled: String
    val userProfileJoinedAtLabel: String
    val userProfileUpdatedAtLabel: String
    val userProfileEditSection: String
    val userProfileNicknameLabel: String
    val userProfileFullNameLabel: String
    val userProfileGenderLabel: String
    val userProfileGenderUnset: String
    val userProfileGenderMale: String
    val userProfileGenderFemale: String
    val userProfileGenderOther: String
    val userProfileFamilyNameLabel: String
    val userProfileGivenNameLabel: String
    val userProfileBirthdateLabel: String
    val userProfileEmailLabel: String
    val userProfilePhoneLabel: String
    val userProfileAddressLabel: String
    val userProfileWebsiteLabel: String
    val userProfileBioLabel: String
    val userProfileBioEmpty: String
    val userProfileSaveSuccess: String
    val userProfileChangePasswordTitle: String
    val userProfileCurrentPasswordLabel: String
    val userProfileNewPasswordLabel: String
    val userProfileConfirmPasswordLabel: String
    val userProfilePasswordMismatch: String
    val userProfilePasswordTooShort: String
    val userProfilePasswordChanged: String
    val myPermissionsTitle: String
    val myPermissionsEffectiveTab: String
    val myPermissionsEffectiveHint: String
    val myPermissionsRoleHint: String
    val myPermissionsSearchPlaceholder: String
    val myPermissionsTotalCountFormat: String
    val myPermissionsRootDirectory: String
    val myPermissionsActiveBadge: String
    val myPermissionsInactiveBadge: String
    val myPermissionsEmptyTitle: String
    val myPermissionsEmptySubtitle: String
    val myPermissionsDetailTitle: String
    val myPermissionsOperationsSection: String
    val myPermissionsNoOperations: String
    val myPermissionsDataSection: String
    val myPermissionsFieldsSection: String
    val myPermissionsPolicySupported: String
    val myPermissionsPolicyPending: String
    val myPermissionsNameUnavailable: String
    fun permissionResourceTypeLabel(type: String?): String

    // Phase 2: Account Security (Online Devices, Third-Party Accounts & 2FA)
    val profileAccountSecurityEntry: String
    val profileAccountSecuritySubtitle: String
    val profileOnlineDevicesFormat: String
    val accountSecurityTitle: String
    val accountSecurityDevicesSection: String
    val accountSecurityDevicesHint: String
    val accountSecurityRevokeOthersAction: String
    val accountSecurityRevokeAction: String
    val accountSecurityCurrentDeviceBadge: String
    val accountSecurityClientAndroid: String
    val accountSecurityClientIos: String
    val accountSecurityClientWeb: String
    val accountSecurityClientOther: String
    val accountSecurityIpPrefix: String
    val accountSecurityCreatedPrefix: String
    val accountSecurityLastActivePrefix: String
    val accountSecurityDevicesEmpty: String
    val accountSecurityRevokeConfirmTitle: String
    val accountSecurityRevokeConfirmBody: String
    val accountSecurityRevokeCurrentConfirmBody: String
    val accountSecurityRevokeOthersConfirmTitle: String
    val accountSecurityRevokeOthersConfirmBodyFormat: String
    val accountSecurityRevokedSuccess: String
    val accountSecurityRevokedOthersSuccessFormat: String
    val accountSecurityExternalSection: String
    val accountSecurityExternalHint: String
    val accountSecurityExternalEmpty: String
    val accountSecurityLinkedBadge: String
    val accountSecurityUnlinkedBadge: String
    val accountSecurityBindAction: String
    val accountSecurityUnbindAction: String
    val accountSecurityUnbindConfirmTitle: String
    val accountSecurityUnbindConfirmBodyFormat: String
    val accountSecurityUnlinkedSuccess: String
    val accountSecurityLastLoginPrefix: String
    val accountSecurityTwoFactorSection: String
    val accountSecurityTwoFactorHint: String
    val accountSecurityManage2faAction: String
    val accountSecurityChangePasswordAction: String
    val accountSecurityChangePasswordHint: String

    // Invoice Management & field.invoice@1
    val invoiceEntryTitle: String
    val invoiceEntrySubtitle: String
    val invoiceWalletTitle: String
    val invoiceTabMine: String
    val invoiceTabShared: String
    val invoiceTabPool: String
    val invoiceSearchPlaceholder: String
    val invoiceSummaryAvailableCount: String
    val invoiceSummaryAvailableGross: String
    val invoiceSummarySharedWithMe: String
    val invoiceActionUploadOrPhoto: String
    val invoiceActionImportFile: String
    val invoiceActionTakePhoto: String
    val invoiceActionManualEntry: String
    val invoiceActionVerify: String
    val invoiceActionShare: String
    val invoiceActionTrace: String
    val invoiceEmptyTitle: String
    val invoiceEmptySubtitle: String
    val invoicePickerTitle: String
    val invoicePickerPlaceholder: String
    val invoicePickerSelectAction: String
    val invoiceSplitFull: String
    val invoiceSplitByLine: String
    val invoiceSplitByAmount: String
    val invoiceShareSheetTitle: String
    val invoiceTraceSheetTitle: String
    val invoiceManualSheetTitle: String

    fun tenantTypeLabel(rawType: String?): String = when (rawType?.trim()?.uppercase()) {
        "SYSTEM" -> tenantTypeSystem
        "PLATFORM" -> tenantTypePlatform
        "PERSONAL" -> tenantTypePersonal
        else -> tenantTypeOrganization
    }

    fun tenantDisplayName(tenant: CurrentTenant?): String {
        if (tenant == null) return workspaceFallback
        return when (tenant.tenantType.trim().uppercase()) {
            "SYSTEM" -> tenant.tenantName.takeIf { it.isNotBlank() } ?: tenantSystemSpaceName
            "PERSONAL" -> tenant.tenantName.takeIf { it.isNotBlank() } ?: tenantPersonalSpaceName
            "PLATFORM" -> tenant.tenantName.takeIf { it.isNotBlank() } ?: tenantPlatformSpaceName
            else -> tenant.tenantName.takeIf { it.isNotBlank() } ?: tenant.tenantId
        }
    }

    fun languageDisplayName(preferenceCode: String): String = when (preferenceCode.lowercase()) {
        "zh-cn" -> settingsLanguageZhCn
        "en-us" -> settingsLanguageEnUs
        "ja-jp" -> settingsLanguageJaJp
        else -> settingsLanguageSystem
    }

    fun workflowStatusLabel(rawStatus: String?): String {
        val norm = rawStatus?.trim()?.uppercase().orEmpty()
        return when {
            locale.startsWith("en", ignoreCase = true) -> when (norm) {
                "PENDING", "TODO", "WAITING" -> "Pending"
                "RUNNING", "ACTIVE", "IN_PROGRESS", "PROCESSING" -> "In Review"
                "COMPLETED", "APPROVED", "PASSED", "FINISHED", "DONE" -> "Approved"
                "REJECTED", "DENIED", "FAILED" -> "Rejected"
                "WITHDRAWN", "RECALLED", "CANCELED", "CANCELLED" -> "Withdrawn"
                "TERMINATED", "STOPPED" -> "Terminated"
                "SUSPENDED", "PAUSED" -> "Suspended"
                "DRAFT" -> "Draft"
                "SUBMIT", "SUBMITTED", "START", "STARTED" -> "Submitted"
                "CLAIM", "CLAIMED" -> "Claimed"
                "APPROVE", "COMPLETE" -> "Approved"
                "REJECT" -> "Rejected"
                "WITHDRAW" -> "Withdrawn"
                "TRANSFER", "DELEGATE" -> "Transferred"
                "COMMENT" -> "Comment"
                else -> rawStatus?.takeIf { it.isNotBlank() } ?: unknownLabel
            }
            locale.startsWith("ja", ignoreCase = true) -> when (norm) {
                "PENDING", "TODO", "WAITING" -> "承認待ち"
                "RUNNING", "ACTIVE", "IN_PROGRESS", "PROCESSING" -> "承認中"
                "COMPLETED", "APPROVED", "PASSED", "FINISHED", "DONE" -> "承認済"
                "REJECTED", "DENIED", "FAILED" -> "差戻し"
                "WITHDRAWN", "RECALLED", "CANCELED", "CANCELLED" -> "取下げ"
                "TERMINATED", "STOPPED" -> "終了"
                "SUSPENDED", "PAUSED" -> "一時停止"
                "DRAFT" -> "下書き"
                "SUBMIT", "SUBMITTED", "START", "STARTED" -> "申請"
                "CLAIM", "CLAIMED" -> "受領"
                "APPROVE", "COMPLETE" -> "承認"
                "REJECT" -> "却下"
                "WITHDRAW" -> "取下げ"
                "TRANSFER", "DELEGATE" -> "委任"
                "COMMENT" -> "コメント"
                else -> rawStatus?.takeIf { it.isNotBlank() } ?: unknownLabel
            }
            else -> when (norm) {
                "PENDING", "TODO", "WAITING" -> "待审批"
                "RUNNING", "ACTIVE", "IN_PROGRESS", "PROCESSING" -> "审批中"
                "COMPLETED", "APPROVED", "PASSED", "FINISHED", "DONE" -> "已通过"
                "REJECTED", "DENIED", "FAILED" -> "已驳回"
                "WITHDRAWN", "RECALLED", "CANCELED", "CANCELLED" -> "已撤回"
                "TERMINATED", "STOPPED" -> "已终止"
                "SUSPENDED", "PAUSED" -> "已挂起"
                "DRAFT" -> "草稿"
                "SUBMIT", "SUBMITTED", "START", "STARTED" -> "发起申请"
                "CLAIM", "CLAIMED" -> "已认领"
                "APPROVE", "COMPLETE" -> "同意"
                "REJECT" -> "驳回"
                "WITHDRAW" -> "撤回"
                "TRANSFER", "DELEGATE" -> "转交"
                "COMMENT" -> "评论"
                else -> rawStatus?.takeIf { it.isNotBlank() } ?: unknownLabel
            }
        }
    }

    fun attendanceStatusLabel(status: PunchResultStatus): String = when {
        locale.startsWith("en", ignoreCase = true) -> when (status) {
            PunchResultStatus.NORMAL -> "Normal"
            PunchResultStatus.LATE -> "Late"
            PunchResultStatus.EARLY_LEAVE -> "Early Leave"
            PunchResultStatus.OUTSIDE_FIELD -> "Field Work"
            PunchResultStatus.SUSPECTED_MOCK -> "Mock Blocked"
        }
        locale.startsWith("ja", ignoreCase = true) -> when (status) {
            PunchResultStatus.NORMAL -> "正常"
            PunchResultStatus.LATE -> "遅刻"
            PunchResultStatus.EARLY_LEAVE -> "早退"
            PunchResultStatus.OUTSIDE_FIELD -> "外勤"
            PunchResultStatus.SUSPECTED_MOCK -> "擬似位置"
        }
        else -> when (status) {
            PunchResultStatus.NORMAL -> "正常"
            PunchResultStatus.LATE -> "迟到"
            PunchResultStatus.EARLY_LEAVE -> "早退"
            PunchResultStatus.OUTSIDE_FIELD -> "外勤"
            PunchResultStatus.SUSPECTED_MOCK -> "疑似模拟定位"
        }
    }

    companion object {
        fun forLocale(locale: String): MobileStrings {
            val norm = locale.trim().lowercase()
            return when {
                norm.startsWith("en") -> EN_US
                norm.startsWith("ja") -> JA_JP
                else -> ZH_CN
            }
        }

        val ZH_CN: MobileStrings = object : MobileStrings {
            override val locale: String = "zh-CN"
            override val appBrandTagline: String = "企业级自托管移动工作台"
            override val restoringSession: String = "正在进入工作空间"
            override val back: String = "返回"
            override val refresh: String = "刷新"
            override val cancel: String = "取消"
            override val confirm: String = "确定"
            override val save: String = "保存"
            override val delete: String = "删除"
            override val edit: String = "编辑"
            override val clearSearch: String = "清除搜索"
            override val currentBadge: String = "当前"
            override val switchAction: String = "切换"
            override val selectAction: String = "选择"
            override val loadMore: String = "加载更多"
            override val yesLabel: String = "是"
            override val noLabel: String = "否"
            override val emptyDash: String = "—"
            override val unknownLabel: String = "未知"
            override val tabHome: String = "工作台"
            override val tabWorkflow: String = "审批"
            override val tabApps: String = "应用"
            override val tabContacts: String = "通讯录"
            override val tabProfile: String = "我的"
            override val connectServerTitle: String = "连接服务器"
            override val connectServerHint: String = "输入您的 SimplePoint 域名或网关地址，系统将自动探测 /.well-known/simplepoint-mobile 契约。"
            override val serverUrlLabel: String = "服务器地址"
            override val serverUrlPlaceholder: String = "https://portal.example.com"
            override val connectServerButton: String = "探测并连接服务器"
            override val browserLoginHint: String = "将通过系统浏览器安全完成 OAuth 2.1 PKCE 登录，不经由内嵌 WebView 接触您的密码。"
            override val browserLoginButton: String = "使用浏览器登录此服务器"
            override val savedServersTitle: String = "已保存的服务器"
            override val removeServerCd: String = "移除服务器"
            override val upgradeRequiredPrefix: String = "该服务器要求客户端版本不低于 "
            override val upgradeRequiredSuffix: String = "，请升级 App 后重试。"
            override val selectValidServerError: String = "请先连接有效的 SimplePoint 服务器"
            override val sessionExpiredPrefix: String = "登录凭证已过期（"
            override val sessionExpiredSuffix: String = "），请通过系统浏览器重新认证。"
            override val languageQuickLabel: String = "语言"
            override val workspaceFallback: String = "工作空间"
            override val switchWorkspaceTitle: String = "切换工作空间 / 租户"
            override val switchWorkspaceSubtitle: String = "切换后将自动同步对应空间的菜单、权限与业务数据"
            override val tenantTypeSystem: String = "系统"
            override val tenantTypePlatform: String = "平台"
            override val tenantTypeOrganization: String = "组织"
            override val tenantTypePersonal: String = "个人"
            override val tenantSystemSpaceName: String = "系统工作台"
            override val tenantPersonalSpaceName: String = "我的空间"
            override val tenantPlatformSpaceName: String = "平台工作台"
            override val homeOverviewTitle: String = "工作台概览"
            override val kpiActiveItems: String = "进行中事项"
            override val kpiOverdueItems: String = "已逾期事项"
            override val kpiPendingTodos: String = "待处理待办"
            override val kpiUnreadNotifications: String = "未读通知"
            override val attendanceEntryTitle: String = "考勤打卡"
            override val attendanceEntrySubtitle: String = "服务端授时 · GPS 围栏 / 企业 Wi-Fi 打卡与月度统计"
            override val analyticsEntryTitle: String = "跨应用数据驾驶舱"
            override val analyticsEntrySubtitle: String = "查看已授权 KPI 指标、分布图表与预警列表"
            override val recentTodosTitle: String = "近期个人待办"
            override val duePrefix: String = "截止："
            override val notificationsTitle: String = "系统消息通知"
            override val markAllRead: String = "全部已读"
            override val notificationsEmptyTitle: String = "暂无系统通知"
            override val notificationsEmptySubtitle: String = "流程审批和业务提醒到达后会显示在这里"
            override val unreadBadge: String = "未读"
            override val portalDefaultBadge: String = "默认"
            override val portalActiveBadge: String = "当前"
            override val portalDockExpand: String = "展开门户操作"
            override val portalDockCollapse: String = "收起门户操作"
            override val portalDockSwitch: String = "切换门户"
            override val portalSwitcherSheetTitle: String = "切换工作台门户"
            override val portalCustomizeAction: String = "自定义"
            override val portalCustomizeTitle: String = "自定义我的门户"
            override val portalCustomizeSubtitle: String = "可调整区块顺序并隐藏非锁定区块；带锁区块由管理员锁定保护"
            override val portalLockedBadge: String = "管理员锁定"
            override val portalResetDefault: String = "恢复默认"
            override val portalSaveLayout: String = "保存布局"
            override val portalOpenFullCockpit: String = "完整驾驶舱"
            override val portalOpenFormLedger: String = "进入台账"
            override val workflowTabPending: String = "待审批"
            override val workflowTabCompleted: String = "已处理"
            override val workflowTabStarted: String = "我发起"
            override val workflowTabCopied: String = "抄送我"
            override val workflowSearchPlaceholder: String = "搜索标题、流程名称或单号"
            override val workflowEmptyPendingTitle: String = "当前无待审批任务"
            override val workflowEmptyCompletedTitle: String = "暂无已处理记录"
            override val workflowEmptyStartedTitle: String = "暂无我发起的事项"
            override val workflowEmptyCopiedTitle: String = "暂无抄送事项"
            override val workflowEmptySubtitle: String = "点击右上角刷新或切换分类查看其他审批事项"
            override val workflowBadgeCompleted: String = "已处理"
            override val workflowBadgeClaimable: String = "待认领"
            override val workflowBadgePending: String = "待审批"
            override val businessKeyPrefix: String = "单号："
            override val workflowDetailTitle: String = "审批详情"
            override val workflowProcessName: String = "流程名称"
            override val workflowStarter: String = "发起人"
            override val workflowBusinessKey: String = "业务单号"
            override val workflowStartedAt: String = "发起时间"
            override val workflowFormSummaryTitle: String = "业务表单摘要"
            override val workflowProtectedFieldValue: String = "•••（受权限保护）"
            override val workflowAuditTrailTitle: String = "审批操作记录"
            override val workflowAuditEmpty: String = "暂无审批操作记录"
            override val workflowActorPrefix: String = "操作人："
            override val workflowSystemActor: String = "系统"
            override val workflowClaimButton: String = "认领任务"
            override val workflowRejectButton: String = "驳回"
            override val workflowApproveButton: String = "同意通过"
            override val workflowWithdrawButton: String = "撤回申请"
            override val workflowApproveDialogTitle: String = "确认同意通过"
            override val workflowRejectDialogTitle: String = "确认驳回审批"
            override val workflowWithdrawDialogTitle: String = "确认撤回流程"
            override val workflowReasonRequiredHint: String = "请填写原因（将记入不可篡改审批日志）"
            override val workflowCommentOptionalHint: String = "可填写审批意见（选填）"
            override val workflowReasonPlaceholder: String = "请输入原因..."
            override val workflowApprovePlaceholder: String = "同意"
            override val confirmSubmit: String = "确认提交"
            override val appsDefaultGroup: String = "业务应用"
            override val appsSearchPlaceholder: String = "搜索应用名称或菜单分组"
            override val appsEmptyTitle: String = "当前空间暂无已发布移动业务应用"
            override val appsEmptySubtitle: String = "所有 PC 端管理与设计菜单已按平台规范自动隐藏"
            override val appsNoMatchTitle: String = "未找到匹配的应用"
            override val appsNoMatchSubtitle: String = "请尝试其他应用名称或分组关键词"
            override val recordsFallbackTitle: String = "业务单据"
            override val recordsTotalFormat: String = "共 %d 条记录"
            override val recordsSearchPlaceholder: String = "按关键词搜索单据"
            override val recordsEmptyTitle: String = "暂无业务单据记录"
            override val recordsEmptyCreateHint: String = "点击右下角「新建」按钮录入第一条记录"
            override val recordsEmptyReadOnlyHint: String = "当前筛选条件下没有可查看的数据"
            override val recordsCreateButton: String = "新建"
            override val recordStateSubmitted: String = "已提交"
            override val recordStateDraft: String = "草稿"
            override val formViewTitle: String = "单据详情"
            override val formCreatePrefix: String = "新建 · "
            override val formEditPrefix: String = "编辑 · "
            override val formPreviewFormulaCd: String = "试算公式"
            override val formSaveDraftButton: String = "保存草稿"
            override val formSubmitButton: String = "确认提交"
            override val formSubmittingLabel: String = "提交中..."
            override val formOfflineDraftBadge: String = "本地加密草稿"
            override val formOfflineDraftHint: String = "已自动恢复本机上次未提交的填写内容"
            override val formReadOnlyBadge: String = "只读查看"
            override val formRequiredMarkerHint: String = "标有 * 的为必填项"
            override val formSelectPlaceholder: String = "请选择"
            override val formDatePlaceholder: String = "选择日期"
            override val formTimePlaceholder: String = "选择时间"
            override val formDateTimePlaceholder: String = "选择日期与时间"
            override val formReferencePlaceholder: String = "点击选择关联记录"
            override val formReferenceSheetTitle: String = "选择关联记录"
            override val formReferenceSearchPlaceholder: String = "输入编码或名称检索"
            override val formLocationHint: String = "点击右侧按钮按需采集当前位置"
            override val formLocationCapture: String = "获取定位"
            override val formLocationRelocate: String = "重新定位"
            override val formLocationMockBadge: String = "模拟定位"
            override val formAttachmentHint: String = "通过服务端安全代理通道上传与预览"
            override val formAttachmentCaptureOnly: String = "仅限现场拍摄"
            override val formAttachmentWatermarkPrefix: String = "水印："
            override val formSerialAutoBadge: String = "提交后自动生成"
            override val formScheduleEmpty: String = "未配置调度规则（复杂 Cron 请在桌面端编辑）"
            override val formDetailRowCountFormat: String = "%d 行"
            override val formDetailAddRow: String = "添加明细"
            override val formDetailEmpty: String = "暂无明细行，点击右上角添加"
            override val formDetailNewRowTitle: String = "新增明细行"
            override val formDetailRowIndexFormat: String = "第 %d 行"
            override val formDetailApplyButton: String = "确定保存"
            override val formUnsupportedNoticeFormat: String = "组件 %s 暂仅支持只读预览，请在桌面端编辑此字段。"
            override val formValidationSummaryFormat: String = "请修正表单中的 %d 项校验提示后再提交"
            override val formUserPlaceholder: String = "选择用户"
            override val formRolePlaceholder: String = "选择角色"
            override val formOrgPlaceholder: String = "选择组织 / 部门"
            override val formTenantPlaceholder: String = "选择租户 / 空间"
            override val formIdentitySearchPlaceholder: String = "输入名称或编号搜索"
            override val formCascaderTitle: String = "级联选择"
            override val formTransferTitle: String = "多项选择"
            override val formAttachmentUploadFile: String = "选择文件"
            override val formAttachmentTakePhoto: String = "现场拍照"
            override val formAttachmentUploading: String = "上传中..."
            override val formAttachmentDownloadOpen: String = "预览 / 下载"
            override val formAttachmentEmpty: String = "暂未上传附件"
            override val formScheduleEditButton: String = "配置调度规则"
            override val formScheduleModeOnce: String = "单次执行"
            override val formScheduleModeCron: String = "周期 Cron"
            override val formScheduleModeInterval: String = "固定间隔"
            override val formReferenceDrillThrough: String = "查看详情"
            override val formReferenceMappingTitle: String = "确认关联带出值"
            override val formReferenceMappingSubtitle: String = "勾选需要自动填充的建议值；快照字段由服务端自动同步"
            override val formReferenceMappingApply: String = "确认带入"
            override val formReferenceMappingSnapshotBadge: String = "自动快照"
            override val formReferenceMappingDefaultBadge: String = "建议填充"
            override val formReferenceRefreshMapping: String = "重新带入"
            override val formRelatedRecordsTitle: String = "关联业务记录"
            override val formRelatedRecordsEmpty: String = "暂无关联记录"
            override val formSystemMetadataTitle: String = "系统审计信息"
            override val formMetaTenant: String = "所属租户"
            override val formMetaDept: String = "创建部门"
            override val formMetaCreator: String = "创建人"
            override val formMetaCreatedAt: String = "创建时间"
            override val formMetaUpdater: String = "更新人"
            override val formMetaUpdatedAt: String = "更新时间"
            override val recordActionView: String = "详情"
            override val recordActionDelete: String = "删除"
            override val recordDeleteConfirmTitle: String = "确认删除此单据？"
            override val recordDeleteConfirmBody: String = "删除后记录将从业务列表中移除，此操作不可撤销。"
            override val recordActionStartApproval: String = "发起审批"
            override val workflowStartTitle: String = "提交审批流程"
            override val workflowStartSelectProcess: String = "选择审批流程"
            override val workflowStartNoProcess: String = "当前表单未绑定可用的已发布审批流程"
            override val workflowStartTitleLabel: String = "审批事项标题"
            override val workflowStartSubmitButton: String = "确认发起审批"
            override val workflowStartAcceptedTitle: String = "审批已提交受理"
            override val workflowStartGoToApprovals: String = "前往审批中心"
            override val formActionReset: String = "重置表单"
            override val formActionApply: String = "确认应用"
            override val formActionClose: String = "关闭"
            override val formActionOpenDialog: String = "打开弹窗"
            override val formActionOpenDrawer: String = "打开抽屉"
            override val formCalculatedAutoBadge: String = "自动计算"
            override val formLiveReferenceBadge: String = "实时关联"
            override val attendanceTitle: String = "考勤打卡"
            override val attendanceSyncingGroup: String = "考勤组同步中..."
            override val attendanceSyncingShift: String = "正在拉取服务端班次与围栏规则"
            override val attendanceShiftFormat: String = "班次 %s - %s · 宽限 %d 分钟"
            override val attendanceTodayFallback: String = "今日"
            override val attendanceCheckInLabel: String = "上班打卡"
            override val attendanceCheckOutLabel: String = "下班打卡"
            override val attendanceMockDisabled: String = "模拟定位禁用"
            override val attendanceLocateAndPunch: String = "定位并打卡"
            override val attendanceFieldWorkPunch: String = "外勤打卡"
            override val attendanceServerClockTag: String = "服务端授时"
            override val attendanceMockBlockedBadge: String = "虚拟定位拦截"
            override val attendanceWifiVerifiedBadge: String = "企业 Wi-Fi 已验证"
            override val attendanceInGeofenceBadge: String = "已进入考勤围栏"
            override val attendanceOutOfRangeBadge: String = "当前超出考勤范围"
            override val attendancePendingLocationBadge: String = "待按需获取位置"
            override val attendanceLocatingButton: String = "定位中"
            override val attendanceRefreshLocationButton: String = "刷新定位"
            override val attendanceTodayRecordsTitle: String = "今日打卡记录"
            override val attendanceTodayEmptyTitle: String = "今日暂无打卡记录"
            override val attendanceTodayEmptySubtitle: String = "点击上方圆环按需获取定位并完成打卡"
            override val attendanceMonthlyTitle: String = "月度考勤统计"
            override val attendanceLoadMonthly: String = "加载本月统计"
            override val attendanceRefreshMonthly: String = "刷新统计"
            override val attendanceDaysLabel: String = "出勤天数"
            override val attendanceNormalLabel: String = "正常打卡"
            override val attendanceLateEarlyLabel: String = "迟到 / 早退"
            override val attendanceFieldWorkLabel: String = "外勤打卡"
            override val attendancePrivacyTitle: String = "按需获取前台定位与 Wi-Fi 说明"
            override val attendancePrivacyBody: String = "SimplePoint 仅在您主动点击「刷新定位」或「打卡」时采集一次前台位置与当前连接的企业 Wi-Fi 脱敏摘要（BSSID 经本机 SHA-256 哈希，不上传原始 MAC，不进行后台定位或静默扫描）。"
            override val attendancePrivacyContinue: String = "继续获取定位"
            override val attendanceFieldWorkDialogTitle: String = "外勤打卡申报"
            override val attendanceFieldWorkReasonLabel: String = "外勤事由 *"
            override val attendanceFieldWorkReasonPlaceholder: String = "例如：拜访客户 / 现场巡检"
            override val attendanceFieldWorkPhotoLabel: String = "现场防翻拍照片附件编号 *"
            override val attendanceFieldWorkPhotoPlaceholder: String = "通过代理接口上传后返回的附件 ID"
            override val attendanceFieldWorkPhotoBadge: String = "仅限现场拍摄 + 时间/位置水印防翻拍"
            override val attendanceFieldWorkSubmit: String = "提交外勤打卡"
            override val attendanceServerTimePrefix: String = "服务端时间："
            override val attendanceFieldWorkReasonPrefix: String = "外勤事由："
            override val attendancePermissionDenied: String = "未授予前台定位权限，请在系统设置中允许定位后重试"
            override val analyticsTitle: String = "跨应用数据驾驶舱"
            override val analyticsEmptyTitle: String = "暂无可查看的驾驶舱"
            override val analyticsEmptySubtitle: String = "请联系业务管理员在 PC 端发布并授权跨应用驾驶舱"
            override val analyticsTruncatedBadge: String = "仅展示前列"
            override val analyticsNoBreakdownData: String = "暂无分组数据"
            override val analyticsNoAlertRows: String = "当前无预警记录"
            override val analyticsRowsCountFormat: String = "%d 条"
            override val analyticsFailClosedFallback: String = "无权限查看此组件数据"
            override val analyticsDateRangeAll: String = "全部"
            override val analyticsDateRangeLast7: String = "近 7 天"
            override val analyticsDateRangeLast30: String = "近 30 天"
            override val analyticsDateRangeThisMonth: String = "本月"
            override val analyticsDateRangeThisQuarter: String = "本季度"
            override val analyticsDateRangeThisYear: String = "今年"
            override val analyticsNoTrendData: String = "暂无趋势数据"
            override val analyticsTargetFormat: String = "目标 %s"
            override val analyticsUnsupportedWidget: String = "当前客户端暂不支持该组件类型"
            override val pickerNoResults: String = "未找到匹配选项"
            override val pickerClearSelection: String = "清空选择"
            override val workflowCcUsersLabel: String = "抄送人员"
            override val workflowStartVariablesTitle: String = "流程参数"
            override val defaultLoggedInUser: String = "已登录用户"
            override val profileCurrentWorkspaceTitle: String = "当前工作空间"
            override val profileRoleTitle: String = "当前租户角色"
            override val profilePreferencesGroupTitle: String = "功能与管理"
            override val profileSettingsEntryTitle: String = "设置"
            override val profileSettingsEntrySubtitle: String = "多语言、外观主题、服务器管理与退出登录"
            override val profileAppearanceEntryTitle: String = "外观风格"
            override val profileLanguageEntryTitle: String = "多语言设置"
            override val profileServersEntryTitle: String = "多服务器切换"
            override val profileDevicesEntryTitle: String = "推送设备绑定"
            override val profileDevicesBoundFormat: String = "已绑定 %d 台设备"
            override val profileDevicesUnbound: String = "未绑定"
            override val settingsTitle: String = "设置"
            override val settingsGeneralSection: String = "通用"
            override val settingsLanguageTitle: String = "显示语言"
            override val settingsLanguageHint: String = "切换后即时生效，并自动同步接口语言与动态表单本地化标签"
            override val settingsLanguageSystem: String = "跟随系统"
            override val settingsLanguageZhCn: String = "简体中文"
            override val settingsLanguageEnUs: String = "English"
            override val settingsLanguageJaJp: String = "日本語"
            override val settingsAppearanceSection: String = "外观风格（与 Web 账号同步）"
            override val settingsAppearanceSyncPending: String = "本地已保留·待同步"
            override val settingsPresetLabel: String = "视觉预设"
            override val settingsPresetClassic: String = "经典企业蓝"
            override val settingsPresetGoogle: String = "Google Material 3"
            override val settingsThemeModeLabel: String = "明暗模式"
            override val settingsModeLight: String = "浅色"
            override val settingsModeDark: String = "深色"
            override val settingsModeSystem: String = "跟随系统"
            override val settingsServerSection: String = "服务器与连接"
            override val settingsManageServersButton: String = "添加 / 管理"
            override val settingsServerOnlineBadge: String = "当前在线"
            override val settingsServerSwitchBadge: String = "点击切换"
            override val settingsPushSection: String = "推送设备管理"
            override val settingsPushEmpty: String = "尚未注册厂商推送通道，开启通知权限后自动绑定。"
            override val settingsTokenPreviewPrefix: String = "Token 摘要："
            override val settingsUnregisterDeviceCd: String = "解绑推送设备"
            override val settingsAboutSection: String = "关于 SimplePoint"
            override val settingsVersionLabel: String = "应用版本"
            override val settingsDeploymentModeLabel: String = "服务端模式"
            override val settingsAccountSection: String = "账号与安全"
            override val settingsLogoutButton: String = "退出当前服务器登录"
            override val settingsLogoutConfirmTitle: String = "确认退出登录"
            override val settingsLogoutConfirmBody: String = "退出后将吊销本机当前服务器的登录凭证并解绑推送通道，下次需重新通过浏览器登录。"
            override val settingsLogoutConfirmAction: String = "确认退出"
            override val contactsTitle: String = "通讯录"
            override val contactsTabOrg: String = "企业通讯录"
            override val contactsTabExternal: String = "外部联系人"
            override val contactsTabPersonal: String = "我的联系人"
            override val contactsTabFavorites: String = "常用"
            override val contactsSearchMemberHint: String = "搜索姓名、职位、工号、部门或可见手机号/邮箱"
            override val contactsSearchExternalHint: String = "搜索姓名、公司、分组、手机号或备注"
            override val contactsAllMembers: String = "全部"
            override val contactsMyDepartment: String = "我的部门"
            override val contactsIncludeSubOrgs: String = "含子部门"
            override val contactsFavoritesOnly: String = "仅看常用"
            override val contactsLeaderBadge: String = "负责人"
            override val contactsSelfBadge: String = "本人"
            override val contactsHiddenValue: String = "已隐藏"
            override val contactsMaskedBadge: String = "已脱敏"
            override val contactsMyProfileButton: String = "我的名片"
            override val contactsMyProfileTitle: String = "我的企业名片与隐私"
            override val contactsPrivacyHint: String = "手机号和邮箱默认显示，您可随时设为脱敏或隐藏；隐藏/脱敏后他人无法通过搜索反查。"
            override val contactsPhoneVisibilityLabel: String = "手机号可见性"
            override val contactsEmailVisibilityLabel: String = "邮箱可见性"
            override val contactsVisibilityVisible: String = "公开显示"
            override val contactsVisibilityMasked: String = "脱敏显示"
            override val contactsVisibilityHidden: String = "完全隐藏"
            override val contactsJobTitleLabel: String = "职位"
            override val contactsEmployeeNoLabel: String = "工号"
            override val contactsWorkPhoneLabel: String = "工作电话"
            override val contactsWorkEmailLabel: String = "工作邮箱"
            override val contactsWorkLocationLabel: String = "办公地点"
            override val contactsDepartmentLabel: String = "所属部门"
            override val contactsLeaderLabel: String = "部门负责人"
            override val contactsPhoneLabel: String = "手机号"
            override val contactsEmailLabel: String = "邮箱"
            override val contactsCompanyLabel: String = "公司 / 单位"
            override val contactsGroupLabel: String = "分组标签"
            override val contactsAddressLabel: String = "联系地址"
            override val contactsRemarkLabel: String = "备注"
            override val contactsScopeLabel: String = "可见范围"
            override val contactsScopeAll: String = "全部"
            override val contactsScopePersonal: String = "个人私有"
            override val contactsScopeShared: String = "企业共享"
            override val contactsAllGroups: String = "全部分组"
            override val contactsNewExternal: String = "新建联系人"
            override val contactsEditExternal: String = "编辑联系人"
            override val contactsNameLabel: String = "姓名"
            override val contactsCallAction: String = "拨号"
            override val contactsSmsAction: String = "短信"
            override val contactsEmailAction: String = "邮件"
            override val contactsCopyAction: String = "复制"
            override val contactsSaveToPhoneAction: String = "存入手机通讯录"
            override val contactsStarAction: String = "设为常用"
            override val contactsUnstarAction: String = "取消常用"
            override val contactsCopiedToast: String = "已复制到剪贴板"
            override val contactsEmptyMembers: String = "暂无符合条件的组织成员"
            override val contactsEmptyExternal: String = "暂无联系人，点击右上角新建"
            override val contactsEmptyFavorites: String = "暂无常用联系人"
            override val contactsDeleteConfirmTitle: String = "删除联系人"
            override val contactsDeleteConfirmBody: String = "确定删除该联系人吗？删除后将同步从常用联系人移除。"
            override val contactsSubDepartments: String = "组织架构"
            override val contactsMemberCountSuffix: String = "人"

            override val moreActions: String = "更多操作"
            override val scanQrAction: String = "扫一扫"
            override val close: String = "关闭"
            override val scanQrConnectServer: String = "扫码连接服务器"
            override val scanQrTitle: String = "扫描二维码 / 条形码"
            override val scanQrHint: String = "将二维码或条形码放入框内，系统将自动识别"
            override val scanQrTorchOn: String = "打开手电筒"
            override val scanQrTorchOff: String = "关闭手电筒"
            override val scanQrInvalidServer: String = "未识别到有效的 SimplePoint 服务器地址"
            override val scanQrResultTitle: String = "扫码结果"
            override val scanQrCopyAction: String = "复制内容"
            override val globalSearchPlaceholder: String = "搜索应用、同事、审批、待办…"
            override val globalSearchTitle: String = "全局搜索"
            override val globalSearchEmpty: String = "未找到匹配的内容"
            override val globalSearchSectionApps: String = "业务应用"
            override val globalSearchSectionContacts: String = "通讯录"
            override val globalSearchSectionWorkflows: String = "审批与流程"
            override val globalSearchSectionTodos: String = "个人待办"
            override val pinnedAppsTitle: String = "常用应用"
            override val pinnedAppsManage: String = "置顶常用"
            override val pinnedAppsDone: String = "完成"
            override val pinnedAppsHint: String = "点击应用卡片即可置顶或取消置顶到首页"
            override val offlineBannerTitle: String = "当前处于离线模式"
            override val offlineBannerSubtitle: String = "正在显示本地只读缓存，恢复网络后将自动同步"
            override val offlineCachedBadge: String = "离线缓存"
            override val appUpdateTitlePrefix: String = "发现新版本 v"
            override val appUpdateForceBadge: String = "必须更新"
            override val appUpdateDownloadAction: String = "立即更新"
            override val appUpdateDismissAction: String = "稍后"
            override val todoNewAction: String = "新建待办"
            override val todoCreateTitle: String = "新建个人待办"
            override val todoTitleLabel: String = "待办标题"
            override val todoContentLabel: String = "补充说明（可选）"
            override val todoPriorityLabel: String = "优先级"
            override val todoPriorityLow: String = "低"
            override val todoPriorityNormal: String = "普通"
            override val todoPriorityHigh: String = "高"
            override val todoPriorityUrgent: String = "紧急"
            override val todoCreateSubmit: String = "创建待办"
            override val todoDeleteConfirmTitle: String = "删除待办"
            override val todoDeleteConfirmBody: String = "确认永久删除该个人待办吗？"
            override val todoEmptyTitle: String = "暂无个人待办，点击右上角快速新建"
            override val workflowBatchModeAction: String = "批量审批"
            override val workflowBatchCancelAction: String = "退出批量"
            override val workflowBatchApproveAction: String = "批量同意"
            override val workflowBatchSelectedPrefix: String = "已选 "
            override val workflowQuickPhrasesLabel: String = "常用审批意见"
            override val workflowQuickApprove1: String = "同意"
            override val workflowQuickApprove2: String = "已阅同意"
            override val workflowQuickApprove3: String = "情况属实，同意办理"
            override val workflowQuickReject1: String = "请补充相关材料"
            override val workflowQuickReject2: String = "信息填写有误，请修改后重提"
            override val workflowQuickReject3: String = "不符合规定，暂不通过"
            override val settingsSecuritySection: String = "安全与隐私"
            override val settingsBiometricTitle: String = "应用锁（指纹 / 面容 / 密码）"
            override val settingsBiometricSubtitle: String = "切换至后台超时后自动锁定，保护企业数据安全"
            override val settingsBiometricTimeoutLabel: String = "后台自动锁定时长"
            override val settingsTimeoutImmediate: String = "立即"
            override val settingsTimeout1Min: String = "1 分钟"
            override val settingsTimeout5Min: String = "5 分钟"
            override val settingsTimeout15Min: String = "15 分钟"
            override val settingsPreventScreenshotsTitle: String = "防截屏 / 防录屏保护"
            override val settingsPreventScreenshotsSubtitle: String = "开启后系统将禁止截图、录屏并在多任务视图中隐藏预览"
            override val biometricLockTitle: String = "SimplePoint 已锁定"
            override val biometricLockSubtitle: String = "请验证身份以继续访问工作空间"
            override val biometricUnlockButton: String = "验证身份解锁"
            override val biometricPromptTitle: String = "解锁 SimplePoint"
            override val biometricPromptSubtitle: String = "使用生物识别或设备密码继续"
            override val formSignatureAction: String = "手写签名"
            override val formSignatureTitle: String = "手写电子签名"
            override val formSignatureHint: String = "请在下方区域书写签名，确认后将以高清图片上传"
            override val formSignatureClear: String = "重写"
            override val formSignatureConfirm: String = "确认并上传"
            override val formImagePreviewTitle: String = "图片预览"
            override val formImageDownloadOpen: String = "下载 / 打开"
            override val formScanFieldCd: String = "扫码填入"
            override val viewColleagueCardHint: String = "查看名片"
            override val attendanceAutoRefreshActive: String = "自动刷新"
            override val attendanceJustUpdated: String = "刚刚更新"
            override val attendanceUpdatedSecondsAgoFormat: String = "%d秒前更新"
            override val attendanceGrantLocationAction: String = "开启定位"
            override val attendanceAutoLocatingHint: String = "正在自动获取定位与 Wi-Fi..."
            override val attendancePermissionRequiredHint: String = "开启定位权限后将自动识别考勤范围"
            override val contactsOrgStructureEntry: String = "组织架构"
            override val contactsOrgStructureSubtitle: String = "按部门层级浏览企业成员"
            override val contactsMyDepartmentSubtitle: String = "快速查看所在部门同事"
            override val contactsStarredEntryTitle: String = "星标联系人"
            override val contactsStarredEntrySubtitle: String = "常用同事与重要外部联系人"
            override val contactsExternalEntrySubtitle: String = "个人名片夹与企业共享联系人"
            override val contactsMyCardSubtitle: String = "设置职位及手机号、邮箱可见范围"
            override val contactsFrequentTitle: String = "常用联系人"
            override val contactsTopDepartmentsTitle: String = "直属部门"
            override val contactsSearchAllPlaceholder: String = "搜索姓名、部门、岗位、手机号"
            override val contactsBackToHome: String = "通讯录"
            override val profileUserHomeEntry: String = "个人主页"
            override val profileUserHomeSubtitle: String = "资料编辑、头像、组织与改密"
            override val profileMyPermissionsEntry: String = "我的权限"
            override val profileMyPermissionsSubtitle: String = "当前生效与各角色授权范围"
            override val userProfileTitle: String = "个人主页"
            override val userProfileChangeAvatar: String = "更换头像"
            override val userProfileAvatarGallery: String = "从相册选择"
            override val userProfileAvatarCamera: String = "拍照上传"
            override val userProfileAvatarUpdated: String = "头像已更新"
            override val userProfileOrgSection: String = "组织与工作空间"
            override val userProfileDepartmentLabel: String = "所属部门"
            override val userProfileDepartmentUnassigned: String = "当前工作空间尚未分配部门"
            override val userProfilePlatformNoDepartment: String = "平台工作空间不关联租户部门"
            override val userProfileWorkspacesLabel: String = "可访问工作空间"
            override val userProfileAccountInfoSection: String = "账号概览"
            override val userProfileTwoFactorLabel: String = "两步认证（2FA）"
            override val userProfileTwoFactorEnabled: String = "已开启"
            override val userProfileTwoFactorDisabled: String = "未开启"
            override val userProfileJoinedAtLabel: String = "加入时间"
            override val userProfileUpdatedAtLabel: String = "最近更新"
            override val userProfileEditSection: String = "编辑详细资料"
            override val userProfileNicknameLabel: String = "昵称 *"
            override val userProfileFullNameLabel: String = "姓名"
            override val userProfileGenderLabel: String = "性别"
            override val userProfileGenderUnset: String = "未设置"
            override val userProfileGenderMale: String = "男"
            override val userProfileGenderFemale: String = "女"
            override val userProfileGenderOther: String = "其他"
            override val userProfileFamilyNameLabel: String = "姓氏"
            override val userProfileGivenNameLabel: String = "名字"
            override val userProfileBirthdateLabel: String = "出生日期（YYYY-MM-DD）"
            override val userProfileEmailLabel: String = "邮箱"
            override val userProfilePhoneLabel: String = "手机号"
            override val userProfileAddressLabel: String = "联系地址"
            override val userProfileWebsiteLabel: String = "个人网站"
            override val userProfileBioLabel: String = "个人简介"
            override val userProfileBioEmpty: String = "还没有填写个人简介"
            override val userProfileSaveSuccess: String = "个人资料已保存"
            override val userProfileChangePasswordTitle: String = "修改密码"
            override val userProfileCurrentPasswordLabel: String = "当前密码"
            override val userProfileNewPasswordLabel: String = "新密码（至少 6 位）"
            override val userProfileConfirmPasswordLabel: String = "确认新密码"
            override val userProfilePasswordMismatch: String = "两次输入的新密码不一致"
            override val userProfilePasswordTooShort: String = "新密码长度不能少于 6 位"
            override val userProfilePasswordChanged: String = "密码修改成功"
            override val myPermissionsTitle: String = "我的权限"
            override val myPermissionsEffectiveTab: String = "当前生效"
            override val myPermissionsEffectiveHint: String = "包含角色、公共资源和平台身份在当前工作空间形成的全部页面权限。"
            override val myPermissionsRoleHint: String = "展示该角色配置的授权；标签会说明是否在当前会话生效。"
            override val myPermissionsSearchPlaceholder: String = "搜索页面名称或权限编码"
            override val myPermissionsTotalCountFormat: String = "共 %d 项"
            override val myPermissionsRootDirectory: String = "顶级页面"
            override val myPermissionsActiveBadge: String = "当前会话生效"
            override val myPermissionsInactiveBadge: String = "当前会话未生效"
            override val myPermissionsEmptyTitle: String = "暂无匹配的页面权限"
            override val myPermissionsEmptySubtitle: String = "可调整搜索词或切换角色查看"
            override val myPermissionsDetailTitle: String = "页面权限详情"
            override val myPermissionsOperationsSection: String = "操作权限"
            override val myPermissionsNoOperations: String = "该页面没有已授权的独立操作资源"
            override val myPermissionsDataSection: String = "数据权限"
            override val myPermissionsFieldsSection: String = "字段权限"
            override val myPermissionsPolicySupported: String = "支持规则级数据/字段权限控制"
            override val myPermissionsPolicyPending: String = "当前页面未启用独立规则控制"
            override val myPermissionsNameUnavailable: String = "名称暂不可用"
            override fun permissionResourceTypeLabel(type: String?): String = when (type?.trim()?.uppercase()) {
                "GROUP" -> "目录"
                "MODULE" -> "模块"
                "PAGE" -> "页面"
                "FEATURE" -> "资源"
                "ACTION" -> "操作"
                "API" -> "接口"
                else -> "其他权限"
            }
            override val profileAccountSecurityEntry: String = "账号与安全"
            override val profileAccountSecuritySubtitle: String = "在线设备管理 · 第三方账号 · 两步认证"
            override val profileOnlineDevicesFormat: String = "%d 台设备在线"
            override val accountSecurityTitle: String = "账号与安全"
            override val accountSecurityDevicesSection: String = "在线设备与登录会话"
            override val accountSecurityDevicesHint: String = "包含 PC 网页端与移动端活跃会话，下线后对应设备将立即失效"
            override val accountSecurityRevokeOthersAction: String = "下线其他全部设备"
            override val accountSecurityRevokeAction: String = "强制下线"
            override val accountSecurityCurrentDeviceBadge: String = "当前设备"
            override val accountSecurityClientAndroid: String = "Android 客户端"
            override val accountSecurityClientIos: String = "iOS 客户端"
            override val accountSecurityClientWeb: String = "PC 浏览器"
            override val accountSecurityClientOther: String = "授权应用"
            override val accountSecurityIpPrefix: String = "IP："
            override val accountSecurityCreatedPrefix: String = "登录："
            override val accountSecurityLastActivePrefix: String = "活跃："
            override val accountSecurityDevicesEmpty: String = "暂无活跃登录设备"
            override val accountSecurityRevokeConfirmTitle: String = "确认下线该设备？"
            override val accountSecurityRevokeConfirmBody: String = "移除后该设备将立即失效并需要重新登录。"
            override val accountSecurityRevokeCurrentConfirmBody: String = "您正在下线当前使用的设备，确认后将立即退出登录。"
            override val accountSecurityRevokeOthersConfirmTitle: String = "下线其他全部设备？"
            override val accountSecurityRevokeOthersConfirmBodyFormat: String = "将立即下线除当前设备外的 %d 台在线设备（含 PC 网页端与移动端）。"
            override val accountSecurityRevokedSuccess: String = "设备已强制下线"
            override val accountSecurityRevokedOthersSuccessFormat: String = "已下线 %d 台其他设备"
            override val accountSecurityExternalSection: String = "第三方账号关联"
            override val accountSecurityExternalHint: String = "绑定后可使用第三方身份快速登录，授权将在系统安全浏览器中完成"
            override val accountSecurityExternalEmpty: String = "当前服务器尚未配置可用的第三方登录方式"
            override val accountSecurityLinkedBadge: String = "已绑定"
            override val accountSecurityUnlinkedBadge: String = "未绑定"
            override val accountSecurityBindAction: String = "去绑定"
            override val accountSecurityUnbindAction: String = "解除绑定"
            override val accountSecurityUnbindConfirmTitle: String = "确认解除第三方账号绑定？"
            override val accountSecurityUnbindConfirmBodyFormat: String = "解除与 %s 的绑定后，将无法继续使用该账号直接登录。"
            override val accountSecurityUnlinkedSuccess: String = "已解除第三方账号绑定"
            override val accountSecurityLastLoginPrefix: String = "最近登录："
            override val accountSecurityTwoFactorSection: String = "密码与两步认证"
            override val accountSecurityTwoFactorHint: String = "在应用内绑定和管理 TOTP 动态验证码，保障账号登录安全"
            override val accountSecurityManage2faAction: String = "管理 2FA"
            override val accountSecurityChangePasswordAction: String = "修改密码"
            override val accountSecurityChangePasswordHint: String = "前往个人主页更新当前账号登录密码"
            override val invoiceEntryTitle: String = "我的票夹"
            override val invoiceEntrySubtitle: String = "数电 PDF/XML/OFD 导入 · 拍照收票 · 同事共享与拆票报销"
            override val invoiceWalletTitle: String = "我的票夹"
            override val invoiceTabMine: String = "我的票夹"
            override val invoiceTabShared: String = "同事共享"
            override val invoiceTabPool: String = "企业池"
            override val invoiceSearchPlaceholder: String = "搜索票号、销方名称或备注"
            override val invoiceSummaryAvailableCount: String = "可用票数"
            override val invoiceSummaryAvailableGross: String = "剩余可报销总额"
            override val invoiceSummarySharedWithMe: String = "他人共享"
            override val invoiceActionUploadOrPhoto: String = "导入文件/拍照"
            override val invoiceActionImportFile: String = "导入电子发票 (PDF/XML/OFD/图)"
            override val invoiceActionTakePhoto: String = "拍照收票"
            override val invoiceActionManualEntry: String = "手工录票"
            override val invoiceActionVerify: String = "验真"
            override val invoiceActionShare: String = "分享给同事"
            override val invoiceActionTrace: String = "整票去向溯源"
            override val invoiceEmptyTitle: String = "暂无可用发票"
            override val invoiceEmptySubtitle: String = "点击上方“导入文件/拍照”或“手工录票”快速收票入夹"
            override val invoicePickerTitle: String = "从票夹选票与拆票"
            override val invoicePickerPlaceholder: String = "点击从票夹选择发票或现场上传"
            override val invoicePickerSelectAction: String = "选票 / 拆票"
            override val invoiceSplitFull: String = "整票报销"
            override val invoiceSplitByLine: String = "按明细行勾选"
            override val invoiceSplitByAmount: String = "仅报销部分金额"
            override val invoiceShareSheetTitle: String = "分享发票给同事 / 部门"
            override val invoiceTraceSheetTitle: String = "整票去向与账目溯源"
            override val invoiceManualSheetTitle: String = "手工录入发票"
        }

        val EN_US: MobileStrings = object : MobileStrings {
            override val locale: String = "en-US"
            override val appBrandTagline: String = "Enterprise Self-Hosted Mobile Workspace"
            override val restoringSession: String = "Opening your workspace"
            override val back: String = "Back"
            override val refresh: String = "Refresh"
            override val cancel: String = "Cancel"
            override val confirm: String = "Confirm"
            override val save: String = "Save"
            override val delete: String = "Delete"
            override val edit: String = "Edit"
            override val clearSearch: String = "Clear search"
            override val currentBadge: String = "Active"
            override val switchAction: String = "Switch"
            override val selectAction: String = "Select"
            override val loadMore: String = "Load More"
            override val yesLabel: String = "Yes"
            override val noLabel: String = "No"
            override val emptyDash: String = "—"
            override val unknownLabel: String = "Unknown"
            override val tabHome: String = "Home"
            override val tabWorkflow: String = "Approvals"
            override val tabApps: String = "Apps"
            override val tabContacts: String = "Contacts"
            override val tabProfile: String = "Me"
            override val connectServerTitle: String = "Connect Server"
            override val connectServerHint: String = "Enter your SimplePoint domain or gateway URL to auto-discover /.well-known/simplepoint-mobile."
            override val serverUrlLabel: String = "Server URL"
            override val serverUrlPlaceholder: String = "https://portal.example.com"
            override val connectServerButton: String = "Discover & Connect"
            override val browserLoginHint: String = "Sign in securely via system browser using OAuth 2.1 PKCE without exposing passwords to embedded WebViews."
            override val browserLoginButton: String = "Sign In with Browser"
            override val savedServersTitle: String = "Saved Servers"
            override val removeServerCd: String = "Remove server"
            override val upgradeRequiredPrefix: String = "This server requires app version "
            override val upgradeRequiredSuffix: String = " or newer. Please update the app."
            override val selectValidServerError: String = "Please connect to a valid SimplePoint server first"
            override val sessionExpiredPrefix: String = "Session expired ("
            override val sessionExpiredSuffix: String = "). Please sign in again via browser."
            override val languageQuickLabel: String = "Language"
            override val workspaceFallback: String = "Workspace"
            override val switchWorkspaceTitle: String = "Switch Workspace / Tenant"
            override val switchWorkspaceSubtitle: String = "Menus, permissions, and records automatically sync for the selected workspace"
            override val tenantTypeSystem: String = "System"
            override val tenantTypePlatform: String = "Platform"
            override val tenantTypeOrganization: String = "Organization"
            override val tenantTypePersonal: String = "Personal"
            override val tenantSystemSpaceName: String = "System Workbench"
            override val tenantPersonalSpaceName: String = "My Space"
            override val tenantPlatformSpaceName: String = "Platform Workbench"
            override val homeOverviewTitle: String = "Overview"
            override val kpiActiveItems: String = "Active Items"
            override val kpiOverdueItems: String = "Overdue"
            override val kpiPendingTodos: String = "Pending Todos"
            override val kpiUnreadNotifications: String = "Unread Alerts"
            override val attendanceEntryTitle: String = "Attendance Check-In"
            override val attendanceEntrySubtitle: String = "Server clock · GPS geofence / Corporate Wi-Fi & monthly summary"
            override val analyticsEntryTitle: String = "Analytics Cockpit"
            override val analyticsEntrySubtitle: String = "Authorized KPI metrics, breakdowns, and alert lists"
            override val recentTodosTitle: String = "Recent Personal Todos"
            override val duePrefix: String = "Due: "
            override val notificationsTitle: String = "Notifications"
            override val markAllRead: String = "Mark all read"
            override val notificationsEmptyTitle: String = "No Notifications"
            override val notificationsEmptySubtitle: String = "Workflow approvals and business reminders will appear here"
            override val unreadBadge: String = "Unread"
            override val portalDefaultBadge: String = "Default"
            override val portalActiveBadge: String = "Active"
            override val portalDockExpand: String = "Portal actions"
            override val portalDockCollapse: String = "Collapse actions"
            override val portalDockSwitch: String = "Switch Portal"
            override val portalSwitcherSheetTitle: String = "Switch Workspace Portal"
            override val portalCustomizeAction: String = "Customize"
            override val portalCustomizeTitle: String = "Customize My Portal"
            override val portalCustomizeSubtitle: String = "Reorder or hide unlocked blocks; locked blocks are protected by your admin"
            override val portalLockedBadge: String = "Locked by admin"
            override val portalResetDefault: String = "Reset"
            override val portalSaveLayout: String = "Save"
            override val portalOpenFullCockpit: String = "Full Cockpit"
            override val portalOpenFormLedger: String = "Open Ledger"
            override val workflowTabPending: String = "Pending"
            override val workflowTabCompleted: String = "Done"
            override val workflowTabStarted: String = "Started"
            override val workflowTabCopied: String = "CC Me"
            override val workflowSearchPlaceholder: String = "Search title, workflow, or business key"
            override val workflowEmptyPendingTitle: String = "No Pending Approvals"
            override val workflowEmptyCompletedTitle: String = "No Completed Tasks"
            override val workflowEmptyStartedTitle: String = "No Started Workflows"
            override val workflowEmptyCopiedTitle: String = "No Copied Items"
            override val workflowEmptySubtitle: String = "Tap refresh or switch tabs to view other items"
            override val workflowBadgeCompleted: String = "Done"
            override val workflowBadgeClaimable: String = "Claimable"
            override val workflowBadgePending: String = "Pending"
            override val businessKeyPrefix: String = "No.: "
            override val workflowDetailTitle: String = "Approval Detail"
            override val workflowProcessName: String = "Workflow"
            override val workflowStarter: String = "Requester"
            override val workflowBusinessKey: String = "Business Key"
            override val workflowStartedAt: String = "Submitted At"
            override val workflowFormSummaryTitle: String = "Form Summary"
            override val workflowProtectedFieldValue: String = "••• (Protected)"
            override val workflowAuditTrailTitle: String = "Approval Timeline"
            override val workflowAuditEmpty: String = "No approval history yet"
            override val workflowActorPrefix: String = "Actor: "
            override val workflowSystemActor: String = "System"
            override val workflowClaimButton: String = "Claim Task"
            override val workflowRejectButton: String = "Reject"
            override val workflowApproveButton: String = "Approve"
            override val workflowWithdrawButton: String = "Withdraw"
            override val workflowApproveDialogTitle: String = "Confirm Approval"
            override val workflowRejectDialogTitle: String = "Confirm Rejection"
            override val workflowWithdrawDialogTitle: String = "Confirm Withdrawal"
            override val workflowReasonRequiredHint: String = "Please enter a reason (recorded in immutable audit log)"
            override val workflowCommentOptionalHint: String = "Optional approval comment"
            override val workflowReasonPlaceholder: String = "Enter reason..."
            override val workflowApprovePlaceholder: String = "Approved"
            override val confirmSubmit: String = "Submit"
            override val appsDefaultGroup: String = "Business Apps"
            override val appsSearchPlaceholder: String = "Search apps or menu groups"
            override val appsEmptyTitle: String = "No Published Mobile Apps"
            override val appsEmptySubtitle: String = "PC administration and designer menus are automatically hidden"
            override val appsNoMatchTitle: String = "No Matching Apps"
            override val appsNoMatchSubtitle: String = "Try another app name or menu group keyword"
            override val recordsFallbackTitle: String = "Records"
            override val recordsTotalFormat: String = "%d records"
            override val recordsSearchPlaceholder: String = "Search records"
            override val recordsEmptyTitle: String = "No Records Yet"
            override val recordsEmptyCreateHint: String = "Tap the New button below to create your first record"
            override val recordsEmptyReadOnlyHint: String = "No records match the current filter"
            override val recordsCreateButton: String = "New"
            override val recordStateSubmitted: String = "Submitted"
            override val recordStateDraft: String = "Draft"
            override val formViewTitle: String = "Record Detail"
            override val formCreatePrefix: String = "New · "
            override val formEditPrefix: String = "Edit · "
            override val formPreviewFormulaCd: String = "Recalculate formulas"
            override val formSaveDraftButton: String = "Save Draft"
            override val formSubmitButton: String = "Submit"
            override val formSubmittingLabel: String = "Submitting..."
            override val formOfflineDraftBadge: String = "Encrypted Local Draft"
            override val formOfflineDraftHint: String = "Restored your uncommitted changes from local encrypted cache"
            override val formReadOnlyBadge: String = "Read Only"
            override val formRequiredMarkerHint: String = "Fields marked with * are required"
            override val formSelectPlaceholder: String = "Select an option"
            override val formDatePlaceholder: String = "Select date"
            override val formTimePlaceholder: String = "Select time"
            override val formDateTimePlaceholder: String = "Select date & time"
            override val formReferencePlaceholder: String = "Tap to select related record"
            override val formReferenceSheetTitle: String = "Select Related Record"
            override val formReferenceSearchPlaceholder: String = "Search by code or name"
            override val formLocationHint: String = "Tap button to capture current location on demand"
            override val formLocationCapture: String = "Locate"
            override val formLocationRelocate: String = "Relocate"
            override val formLocationMockBadge: String = "Mock GPS"
            override val formAttachmentHint: String = "Uploaded and previewed via secure server proxy"
            override val formAttachmentCaptureOnly: String = "Live Camera Only"
            override val formAttachmentWatermarkPrefix: String = "Watermark: "
            override val formSerialAutoBadge: String = "Auto-generated on submit"
            override val formScheduleEmpty: String = "No schedule rule configured (edit complex Cron on desktop)"
            override val formDetailRowCountFormat: String = "%d rows"
            override val formDetailAddRow: String = "Add Row"
            override val formDetailEmpty: String = "No detail rows yet. Tap Add Row above."
            override val formDetailNewRowTitle: String = "Add Detail Row"
            override val formDetailRowIndexFormat: String = "Row #%d"
            override val formDetailApplyButton: String = "Apply Row"
            override val formUnsupportedNoticeFormat: String = "Component %s is preview-only on mobile. Please edit on desktop."
            override val formValidationSummaryFormat: String = "Please fix %d validation issue(s) before submitting"
            override val formUserPlaceholder: String = "Select user"
            override val formRolePlaceholder: String = "Select role"
            override val formOrgPlaceholder: String = "Select organization"
            override val formTenantPlaceholder: String = "Select workspace / tenant"
            override val formIdentitySearchPlaceholder: String = "Search by name or code"
            override val formCascaderTitle: String = "Cascading Select"
            override val formTransferTitle: String = "Multi Select"
            override val formAttachmentUploadFile: String = "Upload File"
            override val formAttachmentTakePhoto: String = "Take Photo"
            override val formAttachmentUploading: String = "Uploading..."
            override val formAttachmentDownloadOpen: String = "Open / Download"
            override val formAttachmentEmpty: String = "No attachments yet"
            override val formScheduleEditButton: String = "Configure Schedule"
            override val formScheduleModeOnce: String = "Once"
            override val formScheduleModeCron: String = "Cron"
            override val formScheduleModeInterval: String = "Interval"
            override val formReferenceDrillThrough: String = "View Detail"
            override val formReferenceMappingTitle: String = "Confirm Linked Values"
            override val formReferenceMappingSubtitle: String = "Choose suggested values to auto-fill; snapshots sync on server"
            override val formReferenceMappingApply: String = "Apply Values"
            override val formReferenceMappingSnapshotBadge: String = "Snapshot"
            override val formReferenceMappingDefaultBadge: String = "Suggested"
            override val formReferenceRefreshMapping: String = "Re-sync"
            override val formRelatedRecordsTitle: String = "Related Records"
            override val formRelatedRecordsEmpty: String = "No related records"
            override val formSystemMetadataTitle: String = "System Audit Info"
            override val formMetaTenant: String = "Tenant"
            override val formMetaDept: String = "Department"
            override val formMetaCreator: String = "Created By"
            override val formMetaCreatedAt: String = "Created At"
            override val formMetaUpdater: String = "Updated By"
            override val formMetaUpdatedAt: String = "Updated At"
            override val recordActionView: String = "Detail"
            override val recordActionDelete: String = "Delete"
            override val recordDeleteConfirmTitle: String = "Delete this record?"
            override val recordDeleteConfirmBody: String = "This record will be removed from the list."
            override val recordActionStartApproval: String = "Start Approval"
            override val workflowStartTitle: String = "Submit for Approval"
            override val workflowStartSelectProcess: String = "Select Approval Workflow"
            override val workflowStartNoProcess: String = "No published approval workflow is bound to this form"
            override val workflowStartTitleLabel: String = "Approval Title"
            override val workflowStartSubmitButton: String = "Start Approval"
            override val workflowStartAcceptedTitle: String = "Approval Submitted"
            override val workflowStartGoToApprovals: String = "Open Approvals"
            override val formActionReset: String = "Reset"
            override val formActionApply: String = "Apply"
            override val formActionClose: String = "Close"
            override val formActionOpenDialog: String = "Open Dialog"
            override val formActionOpenDrawer: String = "Open Drawer"
            override val formCalculatedAutoBadge: String = "Calculated"
            override val formLiveReferenceBadge: String = "Live Link"
            override val attendanceTitle: String = "Attendance"
            override val attendanceSyncingGroup: String = "Syncing shift group..."
            override val attendanceSyncingShift: String = "Loading server shift and geofence rules"
            override val attendanceShiftFormat: String = "Shift %s - %s · Grace %d min"
            override val attendanceTodayFallback: String = "Today"
            override val attendanceCheckInLabel: String = "Check In"
            override val attendanceCheckOutLabel: String = "Check Out"
            override val attendanceMockDisabled: String = "Mock Blocked"
            override val attendanceLocateAndPunch: String = "Locate & Punch"
            override val attendanceFieldWorkPunch: String = "Field Punch"
            override val attendanceServerClockTag: String = "Server Time"
            override val attendanceMockBlockedBadge: String = "Mock Location Blocked"
            override val attendanceWifiVerifiedBadge: String = "Corporate Wi-Fi Verified"
            override val attendanceInGeofenceBadge: String = "Inside Geofence"
            override val attendanceOutOfRangeBadge: String = "Outside Office Range"
            override val attendancePendingLocationBadge: String = "Location Needed"
            override val attendanceLocatingButton: String = "Locating"
            override val attendanceRefreshLocationButton: String = "Refresh GPS"
            override val attendanceTodayRecordsTitle: String = "Today's Punches"
            override val attendanceTodayEmptyTitle: String = "No Punches Today"
            override val attendanceTodayEmptySubtitle: String = "Tap the button above to capture location and check in"
            override val attendanceMonthlyTitle: String = "Monthly Summary"
            override val attendanceLoadMonthly: String = "Load Monthly Stats"
            override val attendanceRefreshMonthly: String = "Refresh Stats"
            override val attendanceDaysLabel: String = "Attendance Days"
            override val attendanceNormalLabel: String = "Normal"
            override val attendanceLateEarlyLabel: String = "Late / Early"
            override val attendanceFieldWorkLabel: String = "Field Work"
            override val attendancePrivacyTitle: String = "On-Demand Location & Wi-Fi Disclosure"
            override val attendancePrivacyBody: String = "SimplePoint captures foreground location and SHA-256 hashed corporate Wi-Fi BSSID strictly when you tap Locate or Punch. No background tracking or raw MAC upload."
            override val attendancePrivacyContinue: String = "Continue"
            override val attendanceFieldWorkDialogTitle: String = "Field-Work Declaration"
            override val attendanceFieldWorkReasonLabel: String = "Reason *"
            override val attendanceFieldWorkReasonPlaceholder: String = "e.g., Client visit / On-site inspection"
            override val attendanceFieldWorkPhotoLabel: String = "Live Photo Attachment ID *"
            override val attendanceFieldWorkPhotoPlaceholder: String = "Attachment ID returned by proxy upload"
            override val attendanceFieldWorkPhotoBadge: String = "Live Camera Only + Time/Location Watermark"
            override val attendanceFieldWorkSubmit: String = "Submit Field Punch"
            override val attendanceServerTimePrefix: String = "Server Time: "
            override val attendanceFieldWorkReasonPrefix: String = "Reason: "
            override val attendancePermissionDenied: String = "Location permission was denied. Please enable it in system settings."
            override val analyticsTitle: String = "Analytics Cockpit"
            override val analyticsEmptyTitle: String = "No Authorized Dashboards"
            override val analyticsEmptySubtitle: String = "Ask your workspace admin to publish and grant analytics dashboards"
            override val analyticsTruncatedBadge: String = "Top Only"
            override val analyticsNoBreakdownData: String = "No breakdown data"
            override val analyticsNoAlertRows: String = "No alert rows"
            override val analyticsRowsCountFormat: String = "%d rows"
            override val analyticsFailClosedFallback: String = "No permission to view this widget"
            override val analyticsDateRangeAll: String = "All"
            override val analyticsDateRangeLast7: String = "Last 7d"
            override val analyticsDateRangeLast30: String = "Last 30d"
            override val analyticsDateRangeThisMonth: String = "This Month"
            override val analyticsDateRangeThisQuarter: String = "This Quarter"
            override val analyticsDateRangeThisYear: String = "This Year"
            override val analyticsNoTrendData: String = "No trend data"
            override val analyticsTargetFormat: String = "Target %s"
            override val analyticsUnsupportedWidget: String = "Widget type not supported on this client version"
            override val pickerNoResults: String = "No matching items"
            override val pickerClearSelection: String = "Clear selection"
            override val workflowCcUsersLabel: String = "CC Recipients"
            override val workflowStartVariablesTitle: String = "Process Variables"
            override val defaultLoggedInUser: String = "Signed-in User"
            override val profileCurrentWorkspaceTitle: String = "Current Workspace"
            override val profileRoleTitle: String = "Workspace Role"
            override val profilePreferencesGroupTitle: String = "Preferences & Account"
            override val profileSettingsEntryTitle: String = "Settings"
            override val profileSettingsEntrySubtitle: String = "Language, theme, server switching & sign out"
            override val profileAppearanceEntryTitle: String = "Appearance"
            override val profileLanguageEntryTitle: String = "Language"
            override val profileServersEntryTitle: String = "Servers"
            override val profileDevicesEntryTitle: String = "Push Devices"
            override val profileDevicesBoundFormat: String = "%d bound"
            override val profileDevicesUnbound: String = "Not bound"
            override val settingsTitle: String = "Settings"
            override val settingsGeneralSection: String = "General"
            override val settingsLanguageTitle: String = "Display Language"
            override val settingsLanguageHint: String = "Applies immediately and syncs Accept-Language & localized form fields"
            override val settingsLanguageSystem: String = "Follow System"
            override val settingsLanguageZhCn: String = "简体中文"
            override val settingsLanguageEnUs: String = "English"
            override val settingsLanguageJaJp: String = "日本語"
            override val settingsAppearanceSection: String = "Appearance (Synced with Web)"
            override val settingsAppearanceSyncPending: String = "Saved locally · Pending sync"
            override val settingsPresetLabel: String = "Visual Preset"
            override val settingsPresetClassic: String = "Classic Blue"
            override val settingsPresetGoogle: String = "Google Material 3"
            override val settingsThemeModeLabel: String = "Theme Mode"
            override val settingsModeLight: String = "Light"
            override val settingsModeDark: String = "Dark"
            override val settingsModeSystem: String = "System"
            override val settingsServerSection: String = "Servers & Connection"
            override val settingsManageServersButton: String = "Add / Manage"
            override val settingsServerOnlineBadge: String = "Active"
            override val settingsServerSwitchBadge: String = "Switch"
            override val settingsPushSection: String = "Push Devices"
            override val settingsPushEmpty: String = "No vendor push channel registered yet."
            override val settingsTokenPreviewPrefix: String = "Token: "
            override val settingsUnregisterDeviceCd: String = "Unbind device"
            override val settingsAboutSection: String = "About SimplePoint"
            override val settingsVersionLabel: String = "App Version"
            override val settingsDeploymentModeLabel: String = "Deployment Mode"
            override val settingsAccountSection: String = "Account & Security"
            override val settingsLogoutButton: String = "Sign Out of Current Server"
            override val settingsLogoutConfirmTitle: String = "Sign Out"
            override val settingsLogoutConfirmBody: String = "This revokes your session tokens on this server and unregisters push notifications."
            override val settingsLogoutConfirmAction: String = "Sign Out"
            override val contactsTitle: String = "Contacts"
            override val contactsTabOrg: String = "Directory"
            override val contactsTabExternal: String = "External"
            override val contactsTabPersonal: String = "My Contacts"
            override val contactsTabFavorites: String = "Starred"
            override val contactsSearchMemberHint: String = "Search name, title, dept, or visible phone/email"
            override val contactsSearchExternalHint: String = "Search name, company, group, phone, or remark"
            override val contactsAllMembers: String = "All"
            override val contactsMyDepartment: String = "My Dept"
            override val contactsIncludeSubOrgs: String = "Sub-depts"
            override val contactsFavoritesOnly: String = "Starred"
            override val contactsLeaderBadge: String = "Lead"
            override val contactsSelfBadge: String = "You"
            override val contactsHiddenValue: String = "Hidden"
            override val contactsMaskedBadge: String = "Masked"
            override val contactsMyProfileButton: String = "My Card"
            override val contactsMyProfileTitle: String = "My Work Card & Privacy"
            override val contactsPrivacyHint: String = "Phone and email are visible by default. Masked or hidden fields cannot be searched by others."
            override val contactsPhoneVisibilityLabel: String = "Phone Visibility"
            override val contactsEmailVisibilityLabel: String = "Email Visibility"
            override val contactsVisibilityVisible: String = "Visible"
            override val contactsVisibilityMasked: String = "Masked"
            override val contactsVisibilityHidden: String = "Hidden"
            override val contactsJobTitleLabel: String = "Job Title"
            override val contactsEmployeeNoLabel: String = "Employee No."
            override val contactsWorkPhoneLabel: String = "Work Phone"
            override val contactsWorkEmailLabel: String = "Work Email"
            override val contactsWorkLocationLabel: String = "Work Location"
            override val contactsDepartmentLabel: String = "Department"
            override val contactsLeaderLabel: String = "Department Lead"
            override val contactsPhoneLabel: String = "Phone"
            override val contactsEmailLabel: String = "Email"
            override val contactsCompanyLabel: String = "Company"
            override val contactsGroupLabel: String = "Group"
            override val contactsAddressLabel: String = "Address"
            override val contactsRemarkLabel: String = "Remark"
            override val contactsScopeLabel: String = "Scope"
            override val contactsScopeAll: String = "All"
            override val contactsScopePersonal: String = "Personal"
            override val contactsScopeShared: String = "Shared"
            override val contactsAllGroups: String = "All Groups"
            override val contactsNewExternal: String = "New Contact"
            override val contactsEditExternal: String = "Edit Contact"
            override val contactsNameLabel: String = "Name"
            override val contactsCallAction: String = "Call"
            override val contactsSmsAction: String = "SMS"
            override val contactsEmailAction: String = "Email"
            override val contactsCopyAction: String = "Copy"
            override val contactsSaveToPhoneAction: String = "Save to Phone"
            override val contactsStarAction: String = "Star"
            override val contactsUnstarAction: String = "Unstar"
            override val contactsCopiedToast: String = "Copied to clipboard"
            override val contactsEmptyMembers: String = "No matching members"
            override val contactsEmptyExternal: String = "No contacts yet"
            override val contactsEmptyFavorites: String = "No starred contacts yet"
            override val contactsDeleteConfirmTitle: String = "Delete Contact"
            override val contactsDeleteConfirmBody: String = "Delete this contact? It will also be removed from favorites."
            override val contactsSubDepartments: String = "Departments"
            override val contactsMemberCountSuffix: String = ""

            override val moreActions: String = "More"
            override val scanQrAction: String = "Scan"
            override val close: String = "Close"
            override val scanQrConnectServer: String = "Scan Server QR"
            override val scanQrTitle: String = "Scan QR / Barcode"
            override val scanQrHint: String = "Align QR code or barcode inside the frame"
            override val scanQrTorchOn: String = "Turn on flashlight"
            override val scanQrTorchOff: String = "Turn off flashlight"
            override val scanQrInvalidServer: String = "No valid SimplePoint server URL found in QR code"
            override val scanQrResultTitle: String = "Scan Result"
            override val scanQrCopyAction: String = "Copy"
            override val globalSearchPlaceholder: String = "Search apps, colleagues, approvals, todos…"
            override val globalSearchTitle: String = "Global Search"
            override val globalSearchEmpty: String = "No matching results"
            override val globalSearchSectionApps: String = "Business Apps"
            override val globalSearchSectionContacts: String = "Contacts"
            override val globalSearchSectionWorkflows: String = "Workflows"
            override val globalSearchSectionTodos: String = "Personal Todos"
            override val pinnedAppsTitle: String = "Pinned Apps"
            override val pinnedAppsManage: String = "Pin Apps"
            override val pinnedAppsDone: String = "Done"
            override val pinnedAppsHint: String = "Tap any app tile to pin or unpin it on Home"
            override val offlineBannerTitle: String = "You are offline"
            override val offlineBannerSubtitle: String = "Showing read-only cached data. Changes will sync once online."
            override val offlineCachedBadge: String = "Cached"
            override val appUpdateTitlePrefix: String = "New version v"
            override val appUpdateForceBadge: String = "Required"
            override val appUpdateDownloadAction: String = "Update"
            override val appUpdateDismissAction: String = "Later"
            override val todoNewAction: String = "New Todo"
            override val todoCreateTitle: String = "Create Personal Todo"
            override val todoTitleLabel: String = "Title"
            override val todoContentLabel: String = "Notes (optional)"
            override val todoPriorityLabel: String = "Priority"
            override val todoPriorityLow: String = "Low"
            override val todoPriorityNormal: String = "Normal"
            override val todoPriorityHigh: String = "High"
            override val todoPriorityUrgent: String = "Urgent"
            override val todoCreateSubmit: String = "Create"
            override val todoDeleteConfirmTitle: String = "Delete Todo"
            override val todoDeleteConfirmBody: String = "Permanently delete this personal todo?"
            override val todoEmptyTitle: String = "No todos yet. Tap New Todo to create one."
            override val workflowBatchModeAction: String = "Batch Approve"
            override val workflowBatchCancelAction: String = "Cancel"
            override val workflowBatchApproveAction: String = "Approve Selected"
            override val workflowBatchSelectedPrefix: String = "Selected "
            override val workflowQuickPhrasesLabel: String = "Quick Phrases"
            override val workflowQuickApprove1: String = "Approved"
            override val workflowQuickApprove2: String = "Reviewed and approved"
            override val workflowQuickApprove3: String = "Verified, proceed"
            override val workflowQuickReject1: String = "Please attach missing documents"
            override val workflowQuickReject2: String = "Information incorrect, please revise"
            override val workflowQuickReject3: String = "Does not meet policy requirements"
            override val settingsSecuritySection: String = "Security & Privacy"
            override val settingsBiometricTitle: String = "App Lock (Biometrics / PIN)"
            override val settingsBiometricSubtitle: String = "Automatically lock after returning from background"
            override val settingsBiometricTimeoutLabel: String = "Auto-lock timeout"
            override val settingsTimeoutImmediate: String = "Immediate"
            override val settingsTimeout1Min: String = "1 min"
            override val settingsTimeout5Min: String = "5 min"
            override val settingsTimeout15Min: String = "15 min"
            override val settingsPreventScreenshotsTitle: String = "Block Screenshots & Screen Recording"
            override val settingsPreventScreenshotsSubtitle: String = "Prevents screenshots and masks app preview in recents"
            override val biometricLockTitle: String = "SimplePoint Locked"
            override val biometricLockSubtitle: String = "Verify your identity to access your workspace"
            override val biometricUnlockButton: String = "Unlock"
            override val biometricPromptTitle: String = "Unlock SimplePoint"
            override val biometricPromptSubtitle: String = "Use biometrics or device credentials"
            override val formSignatureAction: String = "Signature"
            override val formSignatureTitle: String = "Handwritten Signature"
            override val formSignatureHint: String = "Sign below; your signature will be uploaded as a PNG"
            override val formSignatureClear: String = "Clear"
            override val formSignatureConfirm: String = "Confirm & Upload"
            override val formImagePreviewTitle: String = "Image Preview"
            override val formImageDownloadOpen: String = "Download / Open"
            override val formScanFieldCd: String = "Scan barcode"
            override val viewColleagueCardHint: String = "Profile"
            override val attendanceAutoRefreshActive: String = "Auto-refresh"
            override val attendanceJustUpdated: String = "Just updated"
            override val attendanceUpdatedSecondsAgoFormat: String = "Updated %ds ago"
            override val attendanceGrantLocationAction: String = "Enable GPS"
            override val attendanceAutoLocatingHint: String = "Automatically locating GPS & Wi-Fi..."
            override val attendancePermissionRequiredHint: String = "Enable location permission for automatic geofence detection"
            override val contactsOrgStructureEntry: String = "Org Structure"
            override val contactsOrgStructureSubtitle: String = "Browse departments and team members"
            override val contactsMyDepartmentSubtitle: String = "Jump to your own department"
            override val contactsStarredEntryTitle: String = "Starred Contacts"
            override val contactsStarredEntrySubtitle: String = "Frequent colleagues and external contacts"
            override val contactsExternalEntrySubtitle: String = "Personal cards & shared enterprise contacts"
            override val contactsMyCardSubtitle: String = "Job title and phone/email visibility"
            override val contactsFrequentTitle: String = "Frequent"
            override val contactsTopDepartmentsTitle: String = "Departments"
            override val contactsSearchAllPlaceholder: String = "Search name, department, title, phone"
            override val contactsBackToHome: String = "Contacts"
            override val profileUserHomeEntry: String = "My Profile"
            override val profileUserHomeSubtitle: String = "Edit profile, avatar, org & password"
            override val profileMyPermissionsEntry: String = "My Permissions"
            override val profileMyPermissionsSubtitle: String = "Effective & per-role page access"
            override val userProfileTitle: String = "My Profile"
            override val userProfileChangeAvatar: String = "Change Avatar"
            override val userProfileAvatarGallery: String = "Choose from Gallery"
            override val userProfileAvatarCamera: String = "Take Photo"
            override val userProfileAvatarUpdated: String = "Avatar updated"
            override val userProfileOrgSection: String = "Organization & Workspaces"
            override val userProfileDepartmentLabel: String = "Department"
            override val userProfileDepartmentUnassigned: String = "No department assigned in this workspace"
            override val userProfilePlatformNoDepartment: String = "Platform workspace has no tenant department"
            override val userProfileWorkspacesLabel: String = "Accessible Workspaces"
            override val userProfileAccountInfoSection: String = "Account Overview"
            override val userProfileTwoFactorLabel: String = "Two-Factor Auth (2FA)"
            override val userProfileTwoFactorEnabled: String = "Enabled"
            override val userProfileTwoFactorDisabled: String = "Disabled"
            override val userProfileJoinedAtLabel: String = "Joined"
            override val userProfileUpdatedAtLabel: String = "Last Updated"
            override val userProfileEditSection: String = "Edit Details"
            override val userProfileNicknameLabel: String = "Nickname *"
            override val userProfileFullNameLabel: String = "Full Name"
            override val userProfileGenderLabel: String = "Gender"
            override val userProfileGenderUnset: String = "Not Set"
            override val userProfileGenderMale: String = "Male"
            override val userProfileGenderFemale: String = "Female"
            override val userProfileGenderOther: String = "Other"
            override val userProfileFamilyNameLabel: String = "Family Name"
            override val userProfileGivenNameLabel: String = "Given Name"
            override val userProfileBirthdateLabel: String = "Birthdate (YYYY-MM-DD)"
            override val userProfileEmailLabel: String = "Email"
            override val userProfilePhoneLabel: String = "Phone Number"
            override val userProfileAddressLabel: String = "Address"
            override val userProfileWebsiteLabel: String = "Website"
            override val userProfileBioLabel: String = "Bio"
            override val userProfileBioEmpty: String = "No bio yet"
            override val userProfileSaveSuccess: String = "Profile saved"
            override val userProfileChangePasswordTitle: String = "Change Password"
            override val userProfileCurrentPasswordLabel: String = "Current Password"
            override val userProfileNewPasswordLabel: String = "New Password (min 6 chars)"
            override val userProfileConfirmPasswordLabel: String = "Confirm New Password"
            override val userProfilePasswordMismatch: String = "New passwords do not match"
            override val userProfilePasswordTooShort: String = "Password must be at least 6 characters"
            override val userProfilePasswordChanged: String = "Password updated"
            override val myPermissionsTitle: String = "My Permissions"
            override val myPermissionsEffectiveTab: String = "Effective"
            override val myPermissionsEffectiveHint: String = "All page permissions currently active in this workspace."
            override val myPermissionsRoleHint: String = "Permissions granted to this role and whether active in this session."
            override val myPermissionsSearchPlaceholder: String = "Search page name or code"
            override val myPermissionsTotalCountFormat: String = "%d items"
            override val myPermissionsRootDirectory: String = "Top Level"
            override val myPermissionsActiveBadge: String = "Active"
            override val myPermissionsInactiveBadge: String = "Inactive"
            override val myPermissionsEmptyTitle: String = "No Matching Permissions"
            override val myPermissionsEmptySubtitle: String = "Try a different keyword or role filter"
            override val myPermissionsDetailTitle: String = "Page Permission Details"
            override val myPermissionsOperationsSection: String = "Operations"
            override val myPermissionsNoOperations: String = "No authorized operations on this page"
            override val myPermissionsDataSection: String = "Data Scope"
            override val myPermissionsFieldsSection: String = "Field Permissions"
            override val myPermissionsPolicySupported: String = "Rule-based enforcement supported"
            override val myPermissionsPolicyPending: String = "Separate rule engine not enabled"
            override val myPermissionsNameUnavailable: String = "Name unavailable"
            override fun permissionResourceTypeLabel(type: String?): String = when (type?.trim()?.uppercase()) {
                "GROUP" -> "Directory"
                "MODULE" -> "Module"
                "PAGE" -> "Page"
                "FEATURE" -> "Resource"
                "ACTION" -> "Action"
                "API" -> "API"
                else -> "Other"
            }
            override val profileAccountSecurityEntry: String = "Account & Security"
            override val profileAccountSecuritySubtitle: String = "Online devices · Linked accounts · 2FA"
            override val profileOnlineDevicesFormat: String = "%d active"
            override val accountSecurityTitle: String = "Account & Security"
            override val accountSecurityDevicesSection: String = "Online Devices & Sessions"
            override val accountSecurityDevicesHint: String = "Includes PC web browsers and mobile apps. Revoking signs the device out immediately."
            override val accountSecurityRevokeOthersAction: String = "Sign Out Other Devices"
            override val accountSecurityRevokeAction: String = "Sign Out"
            override val accountSecurityCurrentDeviceBadge: String = "This Device"
            override val accountSecurityClientAndroid: String = "Android App"
            override val accountSecurityClientIos: String = "iOS App"
            override val accountSecurityClientWeb: String = "Web Browser"
            override val accountSecurityClientOther: String = "Client App"
            override val accountSecurityIpPrefix: String = "IP: "
            override val accountSecurityCreatedPrefix: String = "Signed in: "
            override val accountSecurityLastActivePrefix: String = "Last active: "
            override val accountSecurityDevicesEmpty: String = "No active sessions"
            override val accountSecurityRevokeConfirmTitle: String = "Sign out this device?"
            override val accountSecurityRevokeConfirmBody: String = "This session will be revoked immediately and require signing in again."
            override val accountSecurityRevokeCurrentConfirmBody: String = "You are signing out of this device and will be logged out immediately."
            override val accountSecurityRevokeOthersConfirmTitle: String = "Sign out all other devices?"
            override val accountSecurityRevokeOthersConfirmBodyFormat: String = "This will immediately sign out %d other active device(s), including web and mobile."
            override val accountSecurityRevokedSuccess: String = "Device signed out"
            override val accountSecurityRevokedOthersSuccessFormat: String = "Signed out %d other device(s)"
            override val accountSecurityExternalSection: String = "Linked External Accounts"
            override val accountSecurityExternalHint: String = "Sign in faster with linked providers. Linking finishes securely in your system browser."
            override val accountSecurityExternalEmpty: String = "No external identity providers are configured on this server"
            override val accountSecurityLinkedBadge: String = "Linked"
            override val accountSecurityUnlinkedBadge: String = "Not Linked"
            override val accountSecurityBindAction: String = "Link"
            override val accountSecurityUnbindAction: String = "Unlink"
            override val accountSecurityUnbindConfirmTitle: String = "Unlink external account?"
            override val accountSecurityUnbindConfirmBodyFormat: String = "After unlinking %s, you will no longer be able to sign in with it."
            override val accountSecurityUnlinkedSuccess: String = "External account unlinked"
            override val accountSecurityLastLoginPrefix: String = "Last sign-in: "
            override val accountSecurityTwoFactorSection: String = "Password & Two-Factor Auth"
            override val accountSecurityTwoFactorHint: String = "Set up and manage your TOTP authenticator directly in the app"
            override val accountSecurityManage2faAction: String = "Manage 2FA"
            override val accountSecurityChangePasswordAction: String = "Change Password"
            override val accountSecurityChangePasswordHint: String = "Open My Profile to update your account password"
            override val invoiceEntryTitle: String = "My Invoice Wallet"
            override val invoiceEntrySubtitle: String = "Import PDF/XML/OFD · Camera Scan · Share & Split Claims"
            override val invoiceWalletTitle: String = "Invoice Wallet"
            override val invoiceTabMine: String = "My Wallet"
            override val invoiceTabShared: String = "Shared"
            override val invoiceTabPool: String = "Company Pool"
            override val invoiceSearchPlaceholder: String = "Search invoice no., seller, or notes"
            override val invoiceSummaryAvailableCount: String = "Available"
            override val invoiceSummaryAvailableGross: String = "Remaining Total"
            override val invoiceSummarySharedWithMe: String = "Shared With Me"
            override val invoiceActionUploadOrPhoto: String = "Import / Camera"
            override val invoiceActionImportFile: String = "Import Invoice (PDF/XML/OFD/Image)"
            override val invoiceActionTakePhoto: String = "Take Invoice Photo"
            override val invoiceActionManualEntry: String = "Manual Entry"
            override val invoiceActionVerify: String = "Verify"
            override val invoiceActionShare: String = "Share"
            override val invoiceActionTrace: String = "Trace Ledger"
            override val invoiceEmptyTitle: String = "No Invoices Found"
            override val invoiceEmptySubtitle: String = "Tap Import / Camera or Manual Entry above to add invoices"
            override val invoicePickerTitle: String = "Select & Split Invoices"
            override val invoicePickerPlaceholder: String = "Tap to pick invoices from wallet or upload"
            override val invoicePickerSelectAction: String = "Pick / Split"
            override val invoiceSplitFull: String = "Full Balance"
            override val invoiceSplitByLine: String = "By Line Items"
            override val invoiceSplitByAmount: String = "Partial Amount"
            override val invoiceShareSheetTitle: String = "Share Invoice"
            override val invoiceTraceSheetTitle: String = "Invoice Allocation Traceability"
            override val invoiceManualSheetTitle: String = "Manual Invoice Entry"
        }

        val JA_JP: MobileStrings = object : MobileStrings {
            override val locale: String = "ja-JP"
            override val appBrandTagline: String = "エンタープライズ向けモバイルワークスペース"
            override val restoringSession: String = "ワークスペースを準備しています"
            override val back: String = "戻る"
            override val refresh: String = "更新"
            override val cancel: String = "キャンセル"
            override val confirm: String = "確定"
            override val save: String = "保存"
            override val delete: String = "削除"
            override val edit: String = "編集"
            override val clearSearch: String = "検索をクリア"
            override val currentBadge: String = "現在"
            override val switchAction: String = "切替"
            override val selectAction: String = "選択"
            override val loadMore: String = "さらに読み込む"
            override val yesLabel: String = "はい"
            override val noLabel: String = "いいえ"
            override val emptyDash: String = "—"
            override val unknownLabel: String = "不明"
            override val tabHome: String = "ホーム"
            override val tabWorkflow: String = "承認"
            override val tabApps: String = "アプリ"
            override val tabContacts: String = "連絡先"
            override val tabProfile: String = "マイ"
            override val connectServerTitle: String = "サーバーに接続"
            override val connectServerHint: String = "SimplePoint のドメインまたはゲートウェイ URL を入力すると /.well-known/simplepoint-mobile を自動検出します。"
            override val serverUrlLabel: String = "サーバー URL"
            override val serverUrlPlaceholder: String = "https://portal.example.com"
            override val connectServerButton: String = "検出して接続"
            override val browserLoginHint: String = "OAuth 2.1 PKCE によりシステムブラウザで安全にログインします。"
            override val browserLoginButton: String = "ブラウザでログイン"
            override val savedServersTitle: String = "保存済みサーバー"
            override val removeServerCd: String = "サーバーを削除"
            override val upgradeRequiredPrefix: String = "このサーバーはアプリバージョン "
            override val upgradeRequiredSuffix: String = " 以上が必要です。"
            override val selectValidServerError: String = "有効な SimplePoint サーバーに接続してください"
            override val sessionExpiredPrefix: String = "セッションの有効期限が切れました（"
            override val sessionExpiredSuffix: String = "）。再度ログインしてください。"
            override val languageQuickLabel: String = "言語"
            override val workspaceFallback: String = "ワークスペース"
            override val switchWorkspaceTitle: String = "ワークスペース / テナント切替"
            override val switchWorkspaceSubtitle: String = "切替後、対象スペースのメニュー・権限・データを自動同期します"
            override val tenantTypeSystem: String = "システム"
            override val tenantTypePlatform: String = "プラットフォーム"
            override val tenantTypeOrganization: String = "組織"
            override val tenantTypePersonal: String = "個人"
            override val tenantSystemSpaceName: String = "システム運用"
            override val tenantPersonalSpaceName: String = "マイスペース"
            override val tenantPlatformSpaceName: String = "プラットフォーム"
            override val homeOverviewTitle: String = "ワークスペース概要"
            override val kpiActiveItems: String = "進行中"
            override val kpiOverdueItems: String = "期限超過"
            override val kpiPendingTodos: String = "未処理タスク"
            override val kpiUnreadNotifications: String = "未読通知"
            override val attendanceEntryTitle: String = "勤怠打刻"
            override val attendanceEntrySubtitle: String = "サーバー時刻 · GPS ジオフェンス / 社内 Wi-Fi 打刻と月次集計"
            override val analyticsEntryTitle: String = "データコックピット"
            override val analyticsEntrySubtitle: String = "権限のある KPI・分析グラフ・アラート一覧を表示"
            override val recentTodosTitle: String = "最近の個人タスク"
            override val duePrefix: String = "期限："
            override val notificationsTitle: String = "システム通知"
            override val markAllRead: String = "すべて既読"
            override val notificationsEmptyTitle: String = "通知はありません"
            override val notificationsEmptySubtitle: String = "承認依頼や業務アラートが届くとここに表示されます"
            override val unreadBadge: String = "未読"
            override val portalDefaultBadge: String = "既定"
            override val portalActiveBadge: String = "選択中"
            override val portalDockExpand: String = "ポータル操作"
            override val portalDockCollapse: String = "閉じる"
            override val portalDockSwitch: String = "ポータル切替"
            override val portalSwitcherSheetTitle: String = "ポータルを切り替え"
            override val portalCustomizeAction: String = "カスタマイズ"
            override val portalCustomizeTitle: String = "マイポータル設定"
            override val portalCustomizeSubtitle: String = "ロックされていないブロックの並び替えや表示切替が可能です"
            override val portalLockedBadge: String = "管理者ロック"
            override val portalResetDefault: String = "既定に戻す"
            override val portalSaveLayout: String = "保存"
            override val portalOpenFullCockpit: String = "全体表示"
            override val portalOpenFormLedger: String = "台帳を開く"
            override val workflowTabPending: String = "承認待ち"
            override val workflowTabCompleted: String = "処理済"
            override val workflowTabStarted: String = "申請済"
            override val workflowTabCopied: String = "共有"
            override val workflowSearchPlaceholder: String = "件名・ワークフロー名・番号で検索"
            override val workflowEmptyPendingTitle: String = "承認待ちタスクはありません"
            override val workflowEmptyCompletedTitle: String = "処理済み履歴はありません"
            override val workflowEmptyStartedTitle: String = "申請済みの案件はありません"
            override val workflowEmptyCopiedTitle: String = "共有された案件はありません"
            override val workflowEmptySubtitle: String = "更新ボタンまたはタブ切替で他の案件を確認できます"
            override val workflowBadgeCompleted: String = "処理済"
            override val workflowBadgeClaimable: String = "受領待ち"
            override val workflowBadgePending: String = "承認待ち"
            override val businessKeyPrefix: String = "番号："
            override val workflowDetailTitle: String = "承認詳細"
            override val workflowProcessName: String = "フロー名"
            override val workflowStarter: String = "申請者"
            override val workflowBusinessKey: String = "伝票番号"
            override val workflowStartedAt: String = "申請日時"
            override val workflowFormSummaryTitle: String = "フォーム概要"
            override val workflowProtectedFieldValue: String = "•••（権限保護）"
            override val workflowAuditTrailTitle: String = "承認履歴"
            override val workflowAuditEmpty: String = "承認履歴はまだありません"
            override val workflowActorPrefix: String = "担当者："
            override val workflowSystemActor: String = "システム"
            override val workflowClaimButton: String = "タスクを受領"
            override val workflowRejectButton: String = "差戻し"
            override val workflowApproveButton: String = "承認する"
            override val workflowWithdrawButton: String = "取下げ"
            override val workflowApproveDialogTitle: String = "承認の確認"
            override val workflowRejectDialogTitle: String = "差戻しの確認"
            override val workflowWithdrawDialogTitle: String = "取下げの確認"
            override val workflowReasonRequiredHint: String = "理由を入力してください（監査ログに記録されます）"
            override val workflowCommentOptionalHint: String = "承認コメント（任意）"
            override val workflowReasonPlaceholder: String = "理由を入力..."
            override val workflowApprovePlaceholder: String = "承認します"
            override val confirmSubmit: String = "確定して送信"
            override val appsDefaultGroup: String = "業務アプリ"
            override val appsSearchPlaceholder: String = "アプリ名・メニュー分類を検索"
            override val appsEmptyTitle: String = "公開済みモバイルアプリはありません"
            override val appsEmptySubtitle: String = "PC 管理・設計メニューは自動的に非表示になります"
            override val appsNoMatchTitle: String = "一致するアプリがありません"
            override val appsNoMatchSubtitle: String = "別のキーワードをお試しください"
            override val recordsFallbackTitle: String = "業務レコード"
            override val recordsTotalFormat: String = "全 %d 件"
            override val recordsSearchPlaceholder: String = "キーワードで検索"
            override val recordsEmptyTitle: String = "レコードはまだありません"
            override val recordsEmptyCreateHint: String = "右下の「新規」ボタンから登録できます"
            override val recordsEmptyReadOnlyHint: String = "条件に一致するデータはありません"
            override val recordsCreateButton: String = "新規"
            override val recordStateSubmitted: String = "提出済"
            override val recordStateDraft: String = "下書き"
            override val formViewTitle: String = "レコード詳細"
            override val formCreatePrefix: String = "新規 · "
            override val formEditPrefix: String = "編集 · "
            override val formPreviewFormulaCd: String = "数式を再計算"
            override val formSaveDraftButton: String = "下書き保存"
            override val formSubmitButton: String = "提出する"
            override val formSubmittingLabel: String = "送信中..."
            override val formOfflineDraftBadge: String = "暗号化下書き復元"
            override val formOfflineDraftHint: String = "端末内の未送信データを自動復元しました"
            override val formReadOnlyBadge: String = "閲覧専用"
            override val formRequiredMarkerHint: String = "* は必須項目です"
            override val formSelectPlaceholder: String = "選択してください"
            override val formDatePlaceholder: String = "日付を選択"
            override val formTimePlaceholder: String = "時刻を選択"
            override val formDateTimePlaceholder: String = "日時を選択"
            override val formReferencePlaceholder: String = "関連レコードを選択"
            override val formReferenceSheetTitle: String = "関連レコードを選択"
            override val formReferenceSearchPlaceholder: String = "コードまたは名称で検索"
            override val formLocationHint: String = "ボタンを押して現在地を取得"
            override val formLocationCapture: String = "位置を取得"
            override val formLocationRelocate: String = "再取得"
            override val formLocationMockBadge: String = "擬似位置"
            override val formAttachmentHint: String = "安全なサーバープロキシ経由で送受信します"
            override val formAttachmentCaptureOnly: String = "現地撮影のみ"
            override val formAttachmentWatermarkPrefix: String = "透かし："
            override val formSerialAutoBadge: String = "提出時に自動採番"
            override val formScheduleEmpty: String = "スケジュール未設定（詳細は PC で編集）"
            override val formDetailRowCountFormat: String = "%d 行"
            override val formDetailAddRow: String = "行を追加"
            override val formDetailEmpty: String = "明細行がありません"
            override val formDetailNewRowTitle: String = "明細行を追加"
            override val formDetailRowIndexFormat: String = "%d 行目"
            override val formDetailApplyButton: String = "反映する"
            override val formUnsupportedNoticeFormat: String = "コンポーネント %s は閲覧専用です。PC 版で編集してください。"
            override val formValidationSummaryFormat: String = "%d 件の入力エラーを修正してください"
            override val formUserPlaceholder: String = "ユーザーを選択"
            override val formRolePlaceholder: String = "ロールを選択"
            override val formOrgPlaceholder: String = "組織 / 部署を選択"
            override val formTenantPlaceholder: String = "テナントを選択"
            override val formIdentitySearchPlaceholder: String = "名称またはコードで検索"
            override val formCascaderTitle: String = "階層選択"
            override val formTransferTitle: String = "複数選択"
            override val formAttachmentUploadFile: String = "ファイル選択"
            override val formAttachmentTakePhoto: String = "現場撮影"
            override val formAttachmentUploading: String = "送信中..."
            override val formAttachmentDownloadOpen: String = "表示 / 保存"
            override val formAttachmentEmpty: String = "添付ファイルはありません"
            override val formScheduleEditButton: String = "スケジュール設定"
            override val formScheduleModeOnce: String = "1回のみ"
            override val formScheduleModeCron: String = "Cron 周期"
            override val formScheduleModeInterval: String = "一定間隔"
            override val formReferenceDrillThrough: String = "詳細を見る"
            override val formReferenceMappingTitle: String = "関連データの自動反映を確認"
            override val formReferenceMappingSubtitle: String = "反映する推奨値を選択してください（スナップショットは自動同期されます）"
            override val formReferenceMappingApply: String = "反映する"
            override val formReferenceMappingSnapshotBadge: String = "スナップショット"
            override val formReferenceMappingDefaultBadge: String = "推奨値"
            override val formReferenceRefreshMapping: String = "再取得"
            override val formRelatedRecordsTitle: String = "関連レコード"
            override val formRelatedRecordsEmpty: String = "関連レコードはありません"
            override val formSystemMetadataTitle: String = "システム監査情報"
            override val formMetaTenant: String = "テナント"
            override val formMetaDept: String = "作成部署"
            override val formMetaCreator: String = "作成者"
            override val formMetaCreatedAt: String = "作成日時"
            override val formMetaUpdater: String = "更新者"
            override val formMetaUpdatedAt: String = "更新日時"
            override val recordActionView: String = "詳細"
            override val recordActionDelete: String = "削除"
            override val recordDeleteConfirmTitle: String = "このレコードを削除しますか？"
            override val recordDeleteConfirmBody: String = "削除すると一覧から取り除かれます。"
            override val recordActionStartApproval: String = "承認申請"
            override val workflowStartTitle: String = "承認フローの起票"
            override val workflowStartSelectProcess: String = "承認フローを選択"
            override val workflowStartNoProcess: String = "このフォームに連携された公開済み承認フローはありません"
            override val workflowStartTitleLabel: String = "申請件名"
            override val workflowStartSubmitButton: String = "承認を起票する"
            override val workflowStartAcceptedTitle: String = "承認申請を受け付けました"
            override val workflowStartGoToApprovals: String = "承認一覧へ"
            override val formActionReset: String = "リセット"
            override val formActionApply: String = "適用"
            override val formActionClose: String = "閉じる"
            override val formActionOpenDialog: String = "ダイアログを開く"
            override val formActionOpenDrawer: String = "ドロワーを開く"
            override val formCalculatedAutoBadge: String = "自動計算"
            override val formLiveReferenceBadge: String = "リアルタイム参照"
            override val attendanceTitle: String = "勤怠打刻"
            override val attendanceSyncingGroup: String = "勤怠グループ同期中..."
            override val attendanceSyncingShift: String = "サーバーからシフト・エリア規則を取得中"
            override val attendanceShiftFormat: String = "シフト %s - %s · 猶予 %d 分"
            override val attendanceTodayFallback: String = "本日"
            override val attendanceCheckInLabel: String = "出勤打刻"
            override val attendanceCheckOutLabel: String = "退勤打刻"
            override val attendanceMockDisabled: String = "擬似位置ブロック"
            override val attendanceLocateAndPunch: String = "測位して打刻"
            override val attendanceFieldWorkPunch: String = "外勤打刻"
            override val attendanceServerClockTag: String = "サーバー時刻"
            override val attendanceMockBlockedBadge: String = "擬似位置を検出"
            override val attendanceWifiVerifiedBadge: String = "社内 Wi-Fi 認証済"
            override val attendanceInGeofenceBadge: String = "勤務エリア内"
            override val attendanceOutOfRangeBadge: String = "勤務エリア外"
            override val attendancePendingLocationBadge: String = "位置情報未取得"
            override val attendanceLocatingButton: String = "測位中"
            override val attendanceRefreshLocationButton: String = "位置更新"
            override val attendanceTodayRecordsTitle: String = "本日の打刻履歴"
            override val attendanceTodayEmptyTitle: String = "本日の打刻はありません"
            override val attendanceTodayEmptySubtitle: String = "上のボタンから測位して打刻してください"
            override val attendanceMonthlyTitle: String = "月次勤怠集計"
            override val attendanceLoadMonthly: String = "今月を読み込む"
            override val attendanceRefreshMonthly: String = "集計を更新"
            override val attendanceDaysLabel: String = "出勤日数"
            override val attendanceNormalLabel: String = "正常打刻"
            override val attendanceLateEarlyLabel: String = "遅刻 / 早退"
            override val attendanceFieldWorkLabel: String = "外勤打刻"
            override val attendancePrivacyTitle: String = "位置情報と Wi-Fi 取得のご案内"
            override val attendancePrivacyBody: String = "打刻または位置更新を押した時のみ前景で現在地と SHA-256 ハッシュ済み Wi-Fi 情報を取得します。バックグラウンド測位は行いません。"
            override val attendancePrivacyContinue: String = "続行する"
            override val attendanceFieldWorkDialogTitle: String = "外勤打刻の申告"
            override val attendanceFieldWorkReasonLabel: String = "外勤事由 *"
            override val attendanceFieldWorkReasonPlaceholder: String = "例：顧客訪問 / 現地保守"
            override val attendanceFieldWorkPhotoLabel: String = "現地写真添付 ID *"
            override val attendanceFieldWorkPhotoPlaceholder: String = "プロキシ送信後の添付 ID"
            override val attendanceFieldWorkPhotoBadge: String = "現地撮影のみ + 日時/位置透かし"
            override val attendanceFieldWorkSubmit: String = "外勤打刻を送信"
            override val attendanceServerTimePrefix: String = "サーバー時刻："
            override val attendanceFieldWorkReasonPrefix: String = "外勤事由："
            override val attendancePermissionDenied: String = "位置情報権限が許可されていません。端末設定で許可してください。"
            override val analyticsTitle: String = "データコックピット"
            override val analyticsEmptyTitle: String = "表示可能なダッシュボードがありません"
            override val analyticsEmptySubtitle: String = "管理者にダッシュボードの公開と権限付与を依頼してください"
            override val analyticsTruncatedBadge: String = "上位のみ表示"
            override val analyticsNoBreakdownData: String = "分類データがありません"
            override val analyticsNoAlertRows: String = "アラートはありません"
            override val analyticsRowsCountFormat: String = "%d 件"
            override val analyticsFailClosedFallback: String = "このウィジェットを表示する権限がありません"
            override val analyticsDateRangeAll: String = "全期間"
            override val analyticsDateRangeLast7: String = "直近7日"
            override val analyticsDateRangeLast30: String = "直近30日"
            override val analyticsDateRangeThisMonth: String = "今月"
            override val analyticsDateRangeThisQuarter: String = "今四半期"
            override val analyticsDateRangeThisYear: String = "今年"
            override val analyticsNoTrendData: String = "推移データがありません"
            override val analyticsTargetFormat: String = "目標 %s"
            override val analyticsUnsupportedWidget: String = "このウィジェット種別は現在のバージョンでは未対応です"
            override val pickerNoResults: String = "一致する項目がありません"
            override val pickerClearSelection: String = "選択をクリア"
            override val workflowCcUsersLabel: String = "CC 通知先"
            override val workflowStartVariablesTitle: String = "プロセス変数"
            override val defaultLoggedInUser: String = "ログインユーザー"
            override val profileCurrentWorkspaceTitle: String = "現在のワークスペース"
            override val profileRoleTitle: String = "現在のロール"
            override val profilePreferencesGroupTitle: String = "機能と設定"
            override val profileSettingsEntryTitle: String = "設定"
            override val profileSettingsEntrySubtitle: String = "多言語・外観テーマ・サーバー管理・ログアウト"
            override val profileAppearanceEntryTitle: String = "外観スタイル"
            override val profileLanguageEntryTitle: String = "言語設定"
            override val profileServersEntryTitle: String = "サーバー切替"
            override val profileDevicesEntryTitle: String = "プッシュ端末"
            override val profileDevicesBoundFormat: String = "%d 台登録済"
            override val profileDevicesUnbound: String = "未登録"
            override val settingsTitle: String = "設定"
            override val settingsGeneralSection: String = "一般"
            override val settingsLanguageTitle: String = "表示言語"
            override val settingsLanguageHint: String = "変更は即時反映され、API 言語とフォームの多言語ラベルも自動切替します"
            override val settingsLanguageSystem: String = "システムに従う"
            override val settingsLanguageZhCn: String = "简体中文"
            override val settingsLanguageEnUs: String = "English"
            override val settingsLanguageJaJp: String = "日本語"
            override val settingsAppearanceSection: String = "外観スタイル（Web と同期）"
            override val settingsAppearanceSyncPending: String = "端末保存済・同期待ち"
            override val settingsPresetLabel: String = "ビジュアルプリセット"
            override val settingsPresetClassic: String = "クラシックブルー"
            override val settingsPresetGoogle: String = "Google Material 3"
            override val settingsThemeModeLabel: String = "テーマモード"
            override val settingsModeLight: String = "ライト"
            override val settingsModeDark: String = "ダーク"
            override val settingsModeSystem: String = "システム"
            override val settingsServerSection: String = "サーバー接続"
            override val settingsManageServersButton: String = "追加 / 管理"
            override val settingsServerOnlineBadge: String = "接続中"
            override val settingsServerSwitchBadge: String = "切替"
            override val settingsPushSection: String = "プッシュ通知端末"
            override val settingsPushEmpty: String = "登録済みのプッシュ端末はありません。"
            override val settingsTokenPreviewPrefix: String = "トークン："
            override val settingsUnregisterDeviceCd: String = "端末登録を解除"
            override val settingsAboutSection: String = "SimplePoint について"
            override val settingsVersionLabel: String = "アプリバージョン"
            override val settingsDeploymentModeLabel: String = "サーバー構成"
            override val settingsAccountSection: String = "アカウントとセキュリティ"
            override val settingsLogoutButton: String = "現在のサーバーからログアウト"
            override val settingsLogoutConfirmTitle: String = "ログアウト確認"
            override val settingsLogoutConfirmBody: String = "現在のサーバーのセッションとプッシュ登録を解除します。次回は再度ログインが必要です。"
            override val settingsLogoutConfirmAction: String = "ログアウト"
            override val contactsTitle: String = "連絡先"
            override val contactsTabOrg: String = "組織ディレクトリ"
            override val contactsTabExternal: String = "外部連絡先"
            override val contactsTabPersonal: String = "マイ連絡先"
            override val contactsTabFavorites: String = "お気に入り"
            override val contactsSearchMemberHint: String = "氏名・役職・部署・公開電話/メールを検索"
            override val contactsSearchExternalHint: String = "氏名・会社・グループ・電話・備考を検索"
            override val contactsAllMembers: String = "すべて"
            override val contactsMyDepartment: String = "自部署"
            override val contactsIncludeSubOrgs: String = "下位部署含む"
            override val contactsFavoritesOnly: String = "お気に入りのみ"
            override val contactsLeaderBadge: String = "責任者"
            override val contactsSelfBadge: String = "自分"
            override val contactsHiddenValue: String = "非公開"
            override val contactsMaskedBadge: String = "マスク表示"
            override val contactsMyProfileButton: String = "マイ名刺"
            override val contactsMyProfileTitle: String = "マイ名刺とプライバシー"
            override val contactsPrivacyHint: String = "電話番号とメールは初期設定で公開されます。非公開・マスク時は他ユーザーから検索できません。"
            override val contactsPhoneVisibilityLabel: String = "電話番号の公開範囲"
            override val contactsEmailVisibilityLabel: String = "メールの公開範囲"
            override val contactsVisibilityVisible: String = "公開"
            override val contactsVisibilityMasked: String = "マスク"
            override val contactsVisibilityHidden: String = "非公開"
            override val contactsJobTitleLabel: String = "役職"
            override val contactsEmployeeNoLabel: String = "社員番号"
            override val contactsWorkPhoneLabel: String = "勤務先電話"
            override val contactsWorkEmailLabel: String = "勤務先メール"
            override val contactsWorkLocationLabel: String = "勤務地"
            override val contactsDepartmentLabel: String = "部署"
            override val contactsLeaderLabel: String = "部署責任者"
            override val contactsPhoneLabel: String = "電話番号"
            override val contactsEmailLabel: String = "メール"
            override val contactsCompanyLabel: String = "会社 / 組織"
            override val contactsGroupLabel: String = "グループ"
            override val contactsAddressLabel: String = "住所"
            override val contactsRemarkLabel: String = "備考"
            override val contactsScopeLabel: String = "公開範囲"
            override val contactsScopeAll: String = "すべて"
            override val contactsScopePersonal: String = "個人"
            override val contactsScopeShared: String = "組織共有"
            override val contactsAllGroups: String = "すべて"
            override val contactsNewExternal: String = "新規連絡先"
            override val contactsEditExternal: String = "連絡先を編集"
            override val contactsNameLabel: String = "氏名"
            override val contactsCallAction: String = "電話"
            override val contactsSmsAction: String = "SMS"
            override val contactsEmailAction: String = "メール"
            override val contactsCopyAction: String = "コピー"
            override val contactsSaveToPhoneAction: String = "端末の連絡先に保存"
            override val contactsStarAction: String = "お気に入り"
            override val contactsUnstarAction: String = "解除"
            override val contactsCopiedToast: String = "クリップボードにコピーしました"
            override val contactsEmptyMembers: String = "該当するメンバーはいません"
            override val contactsEmptyExternal: String = "連絡先がありません"
            override val contactsEmptyFavorites: String = "お気に入りはまだありません"
            override val contactsDeleteConfirmTitle: String = "連絡先を削除"
            override val contactsDeleteConfirmBody: String = "この連絡先を削除しますか？お気に入りからも解除されます。"
            override val contactsSubDepartments: String = "組織階層"
            override val contactsMemberCountSuffix: String = "名"

            override val moreActions: String = "その他"
            override val scanQrAction: String = "スキャン"
            override val close: String = "閉じる"
            override val scanQrConnectServer: String = "QRコードで接続"
            override val scanQrTitle: String = "QR / バーコードをスキャン"
            override val scanQrHint: String = "枠内にQRコードまたはバーコードを合わせてください"
            override val scanQrTorchOn: String = "ライトをオン"
            override val scanQrTorchOff: String = "ライトをオフ"
            override val scanQrInvalidServer: String = "有効な SimplePoint サーバーURLが見つかりません"
            override val scanQrResultTitle: String = "スキャン結果"
            override val scanQrCopyAction: String = "コピー"
            override val globalSearchPlaceholder: String = "アプリ・連絡先・承認・Todoを検索…"
            override val globalSearchTitle: String = "グローバル検索"
            override val globalSearchEmpty: String = "一致する項目がありません"
            override val globalSearchSectionApps: String = "業務アプリ"
            override val globalSearchSectionContacts: String = "連絡先"
            override val globalSearchSectionWorkflows: String = "ワークフロー"
            override val globalSearchSectionTodos: String = "個人Todo"
            override val pinnedAppsTitle: String = "よく使うアプリ"
            override val pinnedAppsManage: String = "ピン留め"
            override val pinnedAppsDone: String = "完了"
            override val pinnedAppsHint: String = "アプリをタップしてホームにピン留め／解除できます"
            override val offlineBannerTitle: String = "オフラインモード"
            override val offlineBannerSubtitle: String = "ローカルキャッシュを表示中。オンライン復帰時に同期します"
            override val offlineCachedBadge: String = "キャッシュ"
            override val appUpdateTitlePrefix: String = "新バージョン v"
            override val appUpdateForceBadge: String = "必須更新"
            override val appUpdateDownloadAction: String = "更新する"
            override val appUpdateDismissAction: String = "あとで"
            override val todoNewAction: String = "新規Todo"
            override val todoCreateTitle: String = "個人Todoを作成"
            override val todoTitleLabel: String = "タイトル"
            override val todoContentLabel: String = "メモ（任意）"
            override val todoPriorityLabel: String = "優先度"
            override val todoPriorityLow: String = "低"
            override val todoPriorityNormal: String = "通常"
            override val todoPriorityHigh: String = "高"
            override val todoPriorityUrgent: String = "緊急"
            override val todoCreateSubmit: String = "作成"
            override val todoDeleteConfirmTitle: String = "Todoを削除"
            override val todoDeleteConfirmBody: String = "この個人Todoを完全に削除しますか？"
            override val todoEmptyTitle: String = "Todoはありません。右上のボタンから追加できます"
            override val workflowBatchModeAction: String = "一括承認"
            override val workflowBatchCancelAction: String = "キャンセル"
            override val workflowBatchApproveAction: String = "選択項目を承認"
            override val workflowBatchSelectedPrefix: String = "選択中 "
            override val workflowQuickPhrasesLabel: String = "定型コメント"
            override val workflowQuickApprove1: String = "承認します"
            override val workflowQuickApprove2: String = "確認しました。承認します"
            override val workflowQuickApprove3: String = "問題ありません。進行してください"
            override val workflowQuickReject1: String = "補足資料を添付してください"
            override val workflowQuickReject2: String = "入力内容を修正のうえ再申請してください"
            override val workflowQuickReject3: String = "規定に適合しないため差し戻します"
            override val settingsSecuritySection: String = "セキュリティとプライバシー"
            override val settingsBiometricTitle: String = "アプリロック（生体認証 / PIN）"
            override val settingsBiometricSubtitle: String = "バックグラウンド復帰時に本人確認を要求します"
            override val settingsBiometricTimeoutLabel: String = "自動ロック時間"
            override val settingsTimeoutImmediate: String = "即時"
            override val settingsTimeout1Min: String = "1分"
            override val settingsTimeout5Min: String = "5分"
            override val settingsTimeout15Min: String = "15分"
            override val settingsPreventScreenshotsTitle: String = "スクリーンショット・録画防止"
            override val settingsPreventScreenshotsSubtitle: String = "画面キャプチャを禁止し、タスク切替画面で内容を隠します"
            override val biometricLockTitle: String = "SimplePoint はロック中です"
            override val biometricLockSubtitle: String = "ワークスペースを開くには本人確認を行ってください"
            override val biometricUnlockButton: String = "ロック解除"
            override val biometricPromptTitle: String = "SimplePoint のロック解除"
            override val biometricPromptSubtitle: String = "生体認証または端末のパスコードを使用"
            override val formSignatureAction: String = "手書き署名"
            override val formSignatureTitle: String = "電子サイン"
            override val formSignatureHint: String = "下の枠内に署名してください（PNG画像として保存されます）"
            override val formSignatureClear: String = "書き直す"
            override val formSignatureConfirm: String = "確定してアップロード"
            override val formImagePreviewTitle: String = "画像プレビュー"
            override val formImageDownloadOpen: String = "ダウンロード / 開く"
            override val formScanFieldCd: String = "スキャン入力"
            override val viewColleagueCardHint: String = "名刺"
            override val attendanceAutoRefreshActive: String = "自動更新"
            override val attendanceJustUpdated: String = "たった今更新"
            override val attendanceUpdatedSecondsAgoFormat: String = "%d秒前に更新"
            override val attendanceGrantLocationAction: String = "位置情報を許可"
            override val attendanceAutoLocatingHint: String = "位置情報と Wi-Fi を自動取得中..."
            override val attendancePermissionRequiredHint: String = "位置情報を許可すると打刻範囲を自動判定します"
            override val contactsOrgStructureEntry: String = "組織図"
            override val contactsOrgStructureSubtitle: String = "部署階層ごとにメンバーを閲覧"
            override val contactsMyDepartmentSubtitle: String = "所属部署の同僚をすぐ表示"
            override val contactsStarredEntryTitle: String = "スター付き連絡先"
            override val contactsStarredEntrySubtitle: String = "よく連絡する同僚・外部連絡先"
            override val contactsExternalEntrySubtitle: String = "個人・企業共有の外部連絡先"
            override val contactsMyCardSubtitle: String = "役職と連絡先の公開範囲を設定"
            override val contactsFrequentTitle: String = "よく使う連絡先"
            override val contactsTopDepartmentsTitle: String = "直属部署"
            override val contactsSearchAllPlaceholder: String = "氏名・部署・役職・電話番号で検索"
            override val contactsBackToHome: String = "連絡先"
            override val profileUserHomeEntry: String = "プロフィール"
            override val profileUserHomeSubtitle: String = "プロフィール・アバター・組織・パスワード"
            override val profileMyPermissionsEntry: String = "権限一覧"
            override val profileMyPermissionsSubtitle: String = "有効・ロール別のアクセス範囲"
            override val userProfileTitle: String = "プロフィール"
            override val userProfileChangeAvatar: String = "アバター変更"
            override val userProfileAvatarGallery: String = "ライブラリから選択"
            override val userProfileAvatarCamera: String = "写真を撮る"
            override val userProfileAvatarUpdated: String = "アバターを更新しました"
            override val userProfileOrgSection: String = "組織とワークスペース"
            override val userProfileDepartmentLabel: String = "所属部署"
            override val userProfileDepartmentUnassigned: String = "現在のワークスペースに部署が未割当です"
            override val userProfilePlatformNoDepartment: String = "プラットフォームにテナント部署はありません"
            override val userProfileWorkspacesLabel: String = "利用可能なワークスペース"
            override val userProfileAccountInfoSection: String = "アカウント概要"
            override val userProfileTwoFactorLabel: String = "二要素認証（2FA）"
            override val userProfileTwoFactorEnabled: String = "有効"
            override val userProfileTwoFactorDisabled: String = "無効"
            override val userProfileJoinedAtLabel: String = "登録日時"
            override val userProfileUpdatedAtLabel: String = "最終更新"
            override val userProfileEditSection: String = "詳細プロフィール編集"
            override val userProfileNicknameLabel: String = "ニックネーム *"
            override val userProfileFullNameLabel: String = "氏名"
            override val userProfileGenderLabel: String = "性別"
            override val userProfileGenderUnset: String = "未設定"
            override val userProfileGenderMale: String = "男性"
            override val userProfileGenderFemale: String = "女性"
            override val userProfileGenderOther: String = "その他"
            override val userProfileFamilyNameLabel: String = "姓"
            override val userProfileGivenNameLabel: String = "名"
            override val userProfileBirthdateLabel: String = "生年月日（YYYY-MM-DD）"
            override val userProfileEmailLabel: String = "メール"
            override val userProfilePhoneLabel: String = "電話番号"
            override val userProfileAddressLabel: String = "住所"
            override val userProfileWebsiteLabel: String = "ウェブサイト"
            override val userProfileBioLabel: String = "自己紹介"
            override val userProfileBioEmpty: String = "自己紹介はまだ入力されていません"
            override val userProfileSaveSuccess: String = "プロフィールを保存しました"
            override val userProfileChangePasswordTitle: String = "パスワード変更"
            override val userProfileCurrentPasswordLabel: String = "現在のパスワード"
            override val userProfileNewPasswordLabel: String = "新しいパスワード（6文字以上）"
            override val userProfileConfirmPasswordLabel: String = "新しいパスワード（確認）"
            override val userProfilePasswordMismatch: String = "新しいパスワードが一致しません"
            override val userProfilePasswordTooShort: String = "パスワードは6文字以上にしてください"
            override val userProfilePasswordChanged: String = "パスワードを変更しました"
            override val myPermissionsTitle: String = "権限一覧"
            override val myPermissionsEffectiveTab: String = "現在有効"
            override val myPermissionsEffectiveHint: String = "現在のワークスペースで有効なすべてのページ権限です。"
            override val myPermissionsRoleHint: String = "このロールに付与された権限と現在セッションでの有効状態を表示します。"
            override val myPermissionsSearchPlaceholder: String = "ページ名または権限コードで検索"
            override val myPermissionsTotalCountFormat: String = "全 %d 件"
            override val myPermissionsRootDirectory: String = "トップ階層"
            override val myPermissionsActiveBadge: String = "有効"
            override val myPermissionsInactiveBadge: String = "無効"
            override val myPermissionsEmptyTitle: String = "該当するページ権限がありません"
            override val myPermissionsEmptySubtitle: String = "検索語やロールを変更してお試しください"
            override val myPermissionsDetailTitle: String = "ページ権限の詳細"
            override val myPermissionsOperationsSection: String = "操作権限"
            override val myPermissionsNoOperations: String = "このページに個別の操作権限はありません"
            override val myPermissionsDataSection: String = "データ権限"
            override val myPermissionsFieldsSection: String = "項目権限"
            override val myPermissionsPolicySupported: String = "ルール単位の制御に対応"
            override val myPermissionsPolicyPending: String = "個別ルール制御は無効"
            override val myPermissionsNameUnavailable: String = "名称未設定"
            override fun permissionResourceTypeLabel(type: String?): String = when (type?.trim()?.uppercase()) {
                "GROUP" -> "ディレクトリ"
                "MODULE" -> "モジュール"
                "PAGE" -> "ページ"
                "FEATURE" -> "リソース"
                "ACTION" -> "操作"
                "API" -> "API"
                else -> "その他"
            }
            override val profileAccountSecurityEntry: String = "アカウントとセキュリティ"
            override val profileAccountSecuritySubtitle: String = "ログイン端末 · 外部連携 · 二要素認証"
            override val profileOnlineDevicesFormat: String = "%d 台オンライン"
            override val accountSecurityTitle: String = "アカウントとセキュリティ"
            override val accountSecurityDevicesSection: String = "ログイン中の端末とセッション"
            override val accountSecurityDevicesHint: String = "PCブラウザとモバイルのセッションを表示します。削除すると即時に強制ログアウトされます。"
            override val accountSecurityRevokeOthersAction: String = "他の全端末をログアウト"
            override val accountSecurityRevokeAction: String = "ログアウト"
            override val accountSecurityCurrentDeviceBadge: String = "この端末"
            override val accountSecurityClientAndroid: String = "Android アプリ"
            override val accountSecurityClientIos: String = "iOS アプリ"
            override val accountSecurityClientWeb: String = "Web ブラウザ"
            override val accountSecurityClientOther: String = "連携クライアント"
            override val accountSecurityIpPrefix: String = "IP："
            override val accountSecurityCreatedPrefix: String = "ログイン："
            override val accountSecurityLastActivePrefix: String = "最終利用："
            override val accountSecurityDevicesEmpty: String = "アクティブな端末はありません"
            override val accountSecurityRevokeConfirmTitle: String = "この端末をログアウトしますか？"
            override val accountSecurityRevokeConfirmBody: String = "セッションは即時無効になり、再ログインが必要になります。"
            override val accountSecurityRevokeCurrentConfirmBody: String = "現在使用中の端末をログアウトします。すぐにサインアウトされます。"
            override val accountSecurityRevokeOthersConfirmTitle: String = "他のすべての端末をログアウトしますか？"
            override val accountSecurityRevokeOthersConfirmBodyFormat: String = "現在の端末を除く %d 台の端末（Web・モバイル含む）を即時ログアウトします。"
            override val accountSecurityRevokedSuccess: String = "端末をログアウトしました"
            override val accountSecurityRevokedOthersSuccessFormat: String = "他 %d 台の端末をログアウトしました"
            override val accountSecurityExternalSection: String = "外部アカウント連携"
            override val accountSecurityExternalHint: String = "連携すると外部IDで素早くログインできます。連携は安全なシステムブラウザで完了します。"
            override val accountSecurityExternalEmpty: String = "このサーバーには利用可能な外部ログインプロバイダがありません"
            override val accountSecurityLinkedBadge: String = "連携済み"
            override val accountSecurityUnlinkedBadge: String = "未連携"
            override val accountSecurityBindAction: String = "連携する"
            override val accountSecurityUnbindAction: String = "連携解除"
            override val accountSecurityUnbindConfirmTitle: String = "外部アカウント連携を解除しますか？"
            override val accountSecurityUnbindConfirmBodyFormat: String = "%s の連携を解除すると、このアカウントでログインできなくなります。"
            override val accountSecurityUnlinkedSuccess: String = "外部アカウントの連携を解除しました"
            override val accountSecurityLastLoginPrefix: String = "最終ログイン："
            override val accountSecurityTwoFactorSection: String = "パスワードと二要素認証"
            override val accountSecurityTwoFactorHint: String = "アプリ内で TOTP 認証アプリを設定・管理してアカウントを保護します"
            override val accountSecurityManage2faAction: String = "2FA 管理"
            override val accountSecurityChangePasswordAction: String = "パスワード変更"
            override val accountSecurityChangePasswordHint: String = "プロフィール画面でログインパスワードを変更します"
            override val invoiceEntryTitle: String = "マイ領収書フォルダ"
            override val invoiceEntrySubtitle: String = "PDF/XML/OFD 取込 · 撮影登録 · 共有と分割精算"
            override val invoiceWalletTitle: String = "領収書フォルダ"
            override val invoiceTabMine: String = "マイ票夹"
            override val invoiceTabShared: String = "同僚共有"
            override val invoiceTabPool: String = "会社プール"
            override val invoiceSearchPlaceholder: String = "請求書番号・発行元・備考を検索"
            override val invoiceSummaryAvailableCount: String = "利用可能件数"
            override val invoiceSummaryAvailableGross: String = "精算可能残高"
            override val invoiceSummarySharedWithMe: String = "共有受領"
            override val invoiceActionUploadOrPhoto: String = "取込 / 撮影"
            override val invoiceActionImportFile: String = "電子請求書を取込 (PDF/XML/OFD/画像)"
            override val invoiceActionTakePhoto: String = "カメラで撮影"
            override val invoiceActionManualEntry: String = "手動登録"
            override val invoiceActionVerify: String = "真偽確認"
            override val invoiceActionShare: String = "同僚に共有"
            override val invoiceActionTrace: String = "配賦履歴追跡"
            override val invoiceEmptyTitle: String = "利用可能な請求書がありません"
            override val invoiceEmptySubtitle: String = "上の「取込 / 撮影」または「手動登録」から追加してください"
            override val invoicePickerTitle: String = "請求書の選択・分割"
            override val invoicePickerPlaceholder: String = "タップしてフォルダから選択またはアップロード"
            override val invoicePickerSelectAction: String = "選択 / 分割"
            override val invoiceSplitFull: String = "全額精算"
            override val invoiceSplitByLine: String = "明細行で選択"
            override val invoiceSplitByAmount: String = "一部金額のみ"
            override val invoiceShareSheetTitle: String = "請求書を共有"
            override val invoiceTraceSheetTitle: String = "請求書配賦トレーサビリティ"
            override val invoiceManualSheetTitle: String = "請求書を手動登録"
        }
    }
}

val LocalMobileStrings = staticCompositionLocalOf { MobileStrings.ZH_CN }

val LocalMessageCatalog = staticCompositionLocalOf { MessageCatalog() }

val LocalMessageCatalogVersion = staticCompositionLocalOf { 0L }

/**
 * Resolves a server-provided resource/menu/role/directory string that may carry an {@code i18n:}
 * key against the active server-synchronized [MessageCatalog], recomposing automatically when
 * new translation namespaces arrive or locale switches.
 */
@Composable
fun resolveServerI18nLabel(raw: String?, fallback: String = ""): String {
    val catalog = LocalMessageCatalog.current
    @Suppress("UNUSED_VARIABLE")
    val version = LocalMessageCatalogVersion.current
    return catalog.resolveResourceLabel(raw, fallback)
}
