package org.simplepoint.mobile.android.ui.shell

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonElement
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.theme.TenantMarkBadge
import org.simplepoint.mobile.android.theme.tenantTypeSemanticTone
import org.simplepoint.mobile.android.ui.ai.AiAssistantScreen
import org.simplepoint.mobile.android.ui.analytics.AnalyticsScreen
import org.simplepoint.mobile.android.ui.apps.AppRuntimeFormScreen
import org.simplepoint.mobile.android.ui.apps.AppRuntimeListScreen
import org.simplepoint.mobile.android.ui.apps.AppsScreen
import org.simplepoint.mobile.android.ui.apps.DrillThroughRecordScreen
import org.simplepoint.mobile.android.ui.attendance.AttendanceScreen
import org.simplepoint.mobile.android.ui.contacts.ContactMemberDetailModal
import org.simplepoint.mobile.android.ui.contacts.ContactsScreen
import org.simplepoint.mobile.android.ui.content.ContentCenterScreen
import org.simplepoint.mobile.android.ui.home.HomeScreen
import org.simplepoint.mobile.android.ui.home.PersonalCenterScreen
import org.simplepoint.mobile.android.ui.home.PersonalCenterSection
import org.simplepoint.mobile.android.ui.invoice.InvoiceWalletScreen
import org.simplepoint.mobile.android.ui.profile.AccountSecurityScreen
import org.simplepoint.mobile.android.ui.profile.MyPermissionsScreen
import org.simplepoint.mobile.android.ui.profile.ProfileScreen
import org.simplepoint.mobile.android.ui.profile.SettingsScreen
import org.simplepoint.mobile.android.ui.profile.UserProfileScreen
import org.simplepoint.mobile.android.ui.search.GlobalSearchOverlay
import org.simplepoint.mobile.android.ui.security.TwoFactorSettingsScreen
import org.simplepoint.mobile.android.ui.workflow.StartOrResubmitWorkflowSheet
import org.simplepoint.mobile.android.ui.workflow.WorkflowDetailScreen
import org.simplepoint.mobile.android.ui.workflow.WorkflowScreen
import org.simplepoint.mobile.core.design.AppearancePreference
import org.simplepoint.mobile.core.push.MobileDestination
import org.simplepoint.mobile.core.qr.MobileQrAction
import org.simplepoint.mobile.core.qr.MobileQrRouter
import org.simplepoint.mobile.core.server.MobileAppReleaseMetadata
import org.simplepoint.mobile.core.server.ServerRegistryState
import org.simplepoint.mobile.feature.ai.AiAssistantUiState
import org.simplepoint.mobile.feature.analytics.AnalyticsDateRangePreset
import org.simplepoint.mobile.feature.analytics.AnalyticsUiState
import org.simplepoint.mobile.feature.app.AppFormRuntimeUiState
import org.simplepoint.mobile.feature.app.PendingReferenceMappingUiState
import org.simplepoint.mobile.feature.attendance.AttendanceUiState
import org.simplepoint.mobile.feature.attendance.PunchType
import org.simplepoint.mobile.feature.contacts.ContactOrgNodeView
import org.simplepoint.mobile.feature.contacts.ContactProfileUpdateCommand
import org.simplepoint.mobile.feature.contacts.ContactsTabSection
import org.simplepoint.mobile.feature.contacts.ContactsUiState
import org.simplepoint.mobile.feature.contacts.ExternalContactInput
import org.simplepoint.mobile.feature.contacts.ExternalContactScope
import org.simplepoint.mobile.feature.contacts.FavoriteTargetType
import org.simplepoint.mobile.feature.content.ContentAttachmentItem
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.content.ContentUiState
import org.simplepoint.mobile.feature.invoice.BudgetBasis
import org.simplepoint.mobile.feature.invoice.CreateManualInvoiceCommand
import org.simplepoint.mobile.feature.invoice.InvoiceAllocationPreviewItem
import org.simplepoint.mobile.feature.invoice.InvoiceFieldSelectionPayload
import org.simplepoint.mobile.feature.invoice.InvoiceUiState
import org.simplepoint.mobile.feature.invoice.InvoiceWalletScope
import org.simplepoint.mobile.feature.invoice.ShareTargetType
import org.simplepoint.mobile.feature.personal.NotificationInboxItem
import org.simplepoint.mobile.feature.personal.PersonalHomeUiState
import org.simplepoint.mobile.feature.personal.PersonalItemCreateInput
import org.simplepoint.mobile.feature.personal.PersonalItemView
import org.simplepoint.mobile.feature.personal.PersonalMessageView
import org.simplepoint.mobile.feature.personal.PersonalTodoCreateInput
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import org.simplepoint.mobile.feature.portal.PortalUiState
import org.simplepoint.mobile.feature.profile.UserProfileUiState
import org.simplepoint.mobile.feature.profile.UserProfileUpdateRequest
import org.simplepoint.mobile.feature.search.GlobalSearchUiState
import org.simplepoint.mobile.feature.security.AccountSecurityUiState
import org.simplepoint.mobile.feature.security.ExternalIdentityConnectionView
import org.simplepoint.mobile.feature.security.OnlineDeviceSessionView
import org.simplepoint.mobile.feature.workflow.WorkflowInstanceSummary
import org.simplepoint.mobile.feature.workflow.WorkflowListTab
import org.simplepoint.mobile.feature.workflow.WorkflowStartOption
import org.simplepoint.mobile.feature.workflow.WorkflowTaskSummary
import org.simplepoint.mobile.feature.workflow.WorkflowUiState
import org.simplepoint.mobile.feature.workspace.CurrentRole
import org.simplepoint.mobile.feature.workspace.CurrentTenant
import org.simplepoint.mobile.feature.workspace.MobileTab
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState
import org.simplepoint.mobile.form.ApplicationFormRecordView
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.FormAttachmentItem
import org.simplepoint.mobile.form.FormComponentDefinition
import org.simplepoint.mobile.form.FormReferenceOption
import org.simplepoint.mobile.form.FormWorkflowDefinitionSummary
import org.simplepoint.mobile.form.IdentityDirectoryKind

@androidx.compose.runtime.Immutable
data class MainShellContentAiBundle(
    val contentState: ContentUiState = ContentUiState(),
    val aiAssistantState: AiAssistantUiState = AiAssistantUiState(),
    val onLoadContentList: (ContentKind, String, Boolean) -> Unit = { _, _, _ -> },
    val onOpenContentDetail: (ContentKind, String) -> Unit = { _, _ -> },
    val onCloseContentDetail: () -> Unit = {},
    val onAcknowledgeContent: (ContentKind, String, String?) -> Unit = { _, _, _ -> },
    val onToggleNewsLike: (String) -> Unit = {},
    val onPostNewsComment: (String, String) -> Unit = { _, _ -> },
    val onDownloadContentAttachment: (ContentAttachmentItem) -> Unit = {},
    val onLoadAiBootstrap: (String?) -> Unit = {},
    val onSelectAiAgent: (String) -> Unit = {},
    val onSelectAiModel: (String) -> Unit = {},
    val onSelectAiThinkingEffort: (String) -> Unit = {},
    val onStartNewAiChat: () -> Unit = {},
    val onOpenAiConversation: (String) -> Unit = {},
    val onDeleteAiConversation: (String) -> Unit = {},
    val onPickAiAttachment: () -> Unit = {},
    val onRemoveAiAttachment: (Int) -> Unit = {},
    val onSendAiMessage: (String) -> Unit = {},
    val onDecideAiPendingAction: (String, Boolean) -> Unit = { _, _ -> }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShellScreen(
    serverState: ServerRegistryState,
    workspaceState: WorkspaceUiState,
    personalState: PersonalHomeUiState,
    portalState: PortalUiState = PortalUiState(),
    contentAi: MainShellContentAiBundle = MainShellContentAiBundle(),
    workflowState: WorkflowUiState,
    analyticsState: AnalyticsUiState,
    attendanceState: AttendanceUiState,
    contactsState: ContactsUiState,
    invoiceState: InvoiceUiState = InvoiceUiState(),
    userProfileState: UserProfileUiState = UserProfileUiState(),
    accountSecurityState: AccountSecurityUiState = AccountSecurityUiState(),
    globalSearchState: GlobalSearchUiState = GlobalSearchUiState(),
    pinnedAppPaths: List<String> = emptyList(),
    isNetworkOnline: Boolean = true,
    availableAppUpdate: MobileAppReleaseMetadata? = null,
    biometricLockEnabled: Boolean = false,
    biometricLockTimeoutMinutes: Int = 1,
    preventScreenshots: Boolean = false,
    calibratedNowProvider: () -> Long,
    appRuntimeState: AppFormRuntimeUiState,
    pendingDestination: MobileDestination?,
    languagePreference: String,
    tenantLogoUrlResolver: (String) -> String?,
    tenantLogoHeadersProvider: suspend () -> Map<String, String>,
    onConsumePendingDestination: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSwitchTenant: (CurrentTenant) -> Unit,
    onSwitchRole: (CurrentRole) -> Unit,
    onRefreshWorkspace: () -> Unit,
    onSwitchPortal: (String) -> Unit = {},
    onOpenPortalView: (String) -> Unit = onSwitchPortal,
    onSavePortalMobileOverlay: (String, List<String>, List<String>) -> Unit = { _, _, _ -> },
    onResetPortalOverlay: (String) -> Unit = {},
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllNotificationsRead: () -> Unit,
    onSelectWorkflowTab: (WorkflowListTab, String?) -> Unit,
    onToggleWorkflowArchived: (Boolean) -> Unit = {},
    onLoadMoreWorkflowItems: () -> Unit = {},
    onToggleArchiveWorkflowItem: (String) -> Unit = {},
    onOpenStartWorkflowProcess: () -> Unit = {},
    onSelectStartWorkflowDefinition: (WorkflowStartOption) -> Unit = {},
    onSubmitStartOrResubmitWorkflow: (title: String, businessKey: String?, variables: Map<String, JsonElement>) -> Unit = { _, _, _ -> },
    onCloseStartWorkflowSheet: () -> Unit = {},
    onOpenWorkflowTask: (WorkflowTaskSummary) -> Unit,
    onOpenWorkflowInstance: (WorkflowInstanceSummary) -> Unit,
    onCloseWorkflowDetail: () -> Unit,
    onClaimTask: (String) -> Unit,
    onApproveTask: (String, String?, Map<String, JsonElement>) -> Unit,
    onRejectTask: (String, String) -> Unit,
    onWithdrawInstance: (String, String) -> Unit,
    onCancelWorkflowInstance: (String, String) -> Unit = { _, _ -> },
    onOpenResubmitWorkflowInstance: (String) -> Unit = {},
    onSelectWorkflowDiagramNode: (nodeId: String, activeOnly: Boolean, page: Int) -> Unit = { _, _, _ -> },
    onNavigateLinkedWorkflowInstance: (String) -> Unit = {},
    onNavigateBackLinkedWorkflowInstance: () -> Unit = {},
    onOpenWorkflowReferenceDrillThrough: (ApplicationFormRuntimeView, String, String) -> Unit = { _, _, _ -> },
    onRetryRecordSubmission: (String) -> Unit = {},
    onLoadPersonalItems: (view: String, keyword: String, resetPage: Boolean) -> Unit = { _, _, _ -> },
    onCreatePersonalItem: (PersonalItemCreateInput) -> Unit = {},
    onPersonalItemAction: (PersonalItemView, String) -> Unit = { _, _ -> },
    onLoadPersonalTodos: (status: String?, keyword: String, resetPage: Boolean) -> Unit = { _, _, _ -> },
    onLoadNotificationsPage: (unreadOnly: Boolean, resetPage: Boolean) -> Unit = { _, _ -> },
    onLoadPersonalMessages: (view: String, keyword: String, resetPage: Boolean) -> Unit = { _, _, _ -> },
    onPersonalMessageAction: (PersonalMessageView, String) -> Unit = { _, _ -> },
    onDeletePersonalMessage: (PersonalMessageView) -> Unit = {},
    onMarkAllPersonalMessagesRead: () -> Unit = {},
    onLoadNotificationDetail: (String, (NotificationInboxItem) -> Unit) -> Unit = { _, _ -> },
    onLoadPersonalMessageDetail: (String, (PersonalMessageView) -> Unit) -> Unit = { _, _ -> },
    onOpenPublishedPageRecord: (applicationId: String?, pageId: String, recordId: String?) -> Unit = { _, _, _ -> },
    notificationPermissionGranted: Boolean = false,
    currentDeviceId: String = "",
    onRequestNotificationPermission: () -> Unit = {},
    onOpenSystemNotificationSettings: () -> Unit = {},
    onSyncPushDevice: () -> Unit = {},
    onSendLocalTestNotification: () -> Unit = {},
    onSelectAnalyticsDashboard: (String) -> Unit,
    onSelectAnalyticsDateRange: (AnalyticsDateRangePreset) -> Unit = {},
    onRefreshAnalytics: () -> Unit,
    onRefreshAttendance: (Boolean) -> Unit,
    checkAttendanceLocationPermission: () -> Boolean = { false },
    onAutoRefreshAttendanceLocation: () -> Unit = {},
    onRequestAttendanceLocation: () -> Unit,
    onSubmitAttendancePunch: (PunchType, Boolean, String?, String?) -> Unit,
    onLoadMonthlyAttendance: () -> Unit,
    onRefreshContacts: () -> Unit,
    onSelectContactsSection: (ContactsTabSection) -> Unit,
    onDrillIntoContactOrg: (ContactOrgNodeView) -> Unit,
    onNavigateContactBreadcrumb: (Int) -> Unit,
    onJumpMyDepartment: () -> Unit,
    onSearchContactMembers: (String) -> Unit,
    onToggleContactMemberFavoritesOnly: () -> Unit,
    onToggleContactIncludeSubOrgs: () -> Unit,
    onLoadMoreContactMembers: () -> Unit,
    onOpenContactMemberDetail: (String) -> Unit,
    onCloseContactMemberDetail: () -> Unit,
    onOpenMyContactProfile: () -> Unit,
    onCloseMyContactProfile: () -> Unit,
    onSaveMyContactProfile: (ContactProfileUpdateCommand) -> Unit,
    onSearchExternalContacts: (String) -> Unit,
    onSelectExternalContactGroup: (String?) -> Unit,
    onSelectExternalContactScope: (ExternalContactScope?) -> Unit,
    onToggleExternalFavoritesOnly: () -> Unit,
    onLoadMoreExternalContacts: () -> Unit,
    onSaveExternalContact: (String?, ExternalContactInput) -> Unit,
    onDeleteExternalContact: (String) -> Unit,
    onToggleContactFavorite: (FavoriteTargetType, String, Boolean) -> Unit,
    onClearContactsFeedback: () -> Unit,
    onOpenPublishedPage: (applicationId: String, pageId: String) -> Unit,
    onClosePublishedPage: () -> Unit,
    onRefreshPublishedRecords: () -> Unit,
    onSearchPublishedRecords: (String) -> Unit,
    onLoadMorePublishedRecords: () -> Unit,
    onCreatePublishedRecord: () -> Unit,
    onOpenPublishedRecord: (ApplicationFormRecordView, Boolean) -> Unit,
    onDeletePublishedRecord: (ApplicationFormRecordView) -> Unit,
    onStartApprovalForRecord: (ApplicationFormRecordView) -> Unit,
    onSelectWorkflowDefinition: (FormWorkflowDefinitionSummary) -> Unit,
    onUpdateWorkflowTitle: (String) -> Unit,
    onUpdateWorkflowVariable: (String, JsonElement?) -> Unit = { _, _ -> },
    onUpdateWorkflowCcUsers: (List<String>) -> Unit = {},
    onSubmitWorkflowApproval: () -> Unit,
    onCloseSubmissionSheet: () -> Unit,
    onClosePublishedEditor: () -> Unit,
    onSwitchEditorToEditMode: () -> Unit,
    onUpdatePublishedField: (String, JsonElement?, String?) -> Unit,
    onUpsertDetailRow: (String, Int?, Map<String, JsonElement?>) -> Unit,
    onRemoveDetailRow: (String, Int) -> Unit,
    onSearchReferences: (String, String, String, String?, Int?) -> Unit,
    onLoadMoreReferences: () -> Unit = {},
    onSelectReferenceOption: (String, String, FormReferenceOption?, String?, Int?) -> Unit,
    onRefreshReferenceMapping: (String, String, String?, String?, String?, Int?) -> Unit,
    onConfirmReferenceMapping: (PendingReferenceMappingUiState, Set<String>) -> Unit,
    onDismissReferenceMapping: () -> Unit,
    onCloseReferencePicker: () -> Unit,
    onOpenReferenceDetail: (String, String) -> Unit,
    onPopDrillThrough: () -> Unit,
    onSearchIdentityDirectory: (IdentityDirectoryKind, String, String, Boolean, String?, Boolean, String?, Int?, String?, List<Pair<String, String>>) -> Unit,
    onCacheIdentityLabels: (IdentityDirectoryKind, Map<String, String>) -> Unit,
    onCloseIdentityPicker: () -> Unit,
    onPickAttachmentFile: (String, (FormAttachmentItem) -> Unit) -> Unit,
    onCaptureAttachmentPhoto: (String, String?, (FormAttachmentItem) -> Unit) -> Unit,
    onDownloadOpenAttachment: (FormAttachmentItem) -> Unit,
    onCaptureLocationForField: (String) -> Unit,
    onOpenScene: (String) -> Unit,
    onApplyTopScene: () -> Unit,
    onDismissTopScene: () -> Unit,
    onResetForm: () -> Unit,
    onSelectRelatedTab: (String, Boolean) -> Unit,
    onLoadMoreRelatedTab: (String, Boolean) -> Unit = { _, _ -> },
    onOpenRelatedRecord: (ApplicationFormRuntimeView, ApplicationFormRecordView) -> Unit,
    onPreviewCalculation: () -> Unit,
    onSavePublishedDraft: () -> Unit,
    onSubmitPublishedRecord: () -> Unit,
    onUpdateAppearance: (AppearancePreference) -> Unit,
    onOpenServerManager: () -> Unit,
    onSwitchServer: (String) -> Unit,
    onUnregisterDevice: (String) -> Unit,
    onLogout: () -> Unit,
    onRunGlobalSearch: (String) -> Unit = {},
    onClearGlobalSearch: () -> Unit = {},
    onTogglePinApp: (String) -> Unit = {},
    onCreateTodo: (PersonalTodoCreateInput) -> Unit = {},
    onToggleTodoComplete: (PersonalTodoView) -> Unit = {},
    onDeleteTodo: (PersonalTodoView) -> Unit = {},
    onBatchApproveTasks: (List<String>, String?) -> Unit = { _, _ -> },
    onClearBatchSummary: () -> Unit = {},
    onOpenWorkflowTaskById: (String) -> Unit = {},
    onOpenWorkflowInstanceById: (String) -> Unit = {},
    onOpenColleagueByName: (String) -> Unit = {},
    onUploadSignature: (String, ByteArray, (FormAttachmentItem) -> Unit) -> Unit = { _, _, _ -> },
    onRequestQrScan: ((String) -> Unit) -> Unit = {},
    onConnectScannedServer: (String) -> Unit = {},
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onSelectBiometricTimeout: (Int) -> Unit = {},
    onTogglePreventScreenshots: (Boolean) -> Unit = {},
    onOpenUpdateUrl: (String) -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    checkingAppUpdate: Boolean = false,
    appUpdateFeedback: String? = null,
    onCheckForAppUpdate: () -> Unit = {},
    onClearAppUpdateFeedback: () -> Unit = {},
    onScanQrLogin: (String) -> Unit = {},
    onLoadUserProfile: () -> Unit = {},
    onPickAvatarFromGallery: () -> Unit = {},
    onCaptureAvatarFromCamera: () -> Unit = {},
    onSaveUserProfile: (UserProfileUpdateRequest) -> Unit = {},
    onChangeUserPassword: (String, String, String) -> Unit = { _, _, _ -> },
    onSendEmailVerificationCode: () -> Unit = {},
    onConfirmEmailVerificationCode: (String) -> Unit = {},
    onClearUserProfileFeedback: () -> Unit = {},
    onLoadMyPermissions: (roleId: String?, keyword: String, resetPage: Boolean) -> Unit = { _, _, _ -> },
    onOpenPermissionPageDetail: (code: String) -> Unit = {},
    onClosePermissionPageDetail: () -> Unit = {},
    onLoadAccountSecurity: (silent: Boolean) -> Unit = {},
    onRevokeSession: (OnlineDeviceSessionView) -> Unit = {},
    onRevokeOtherSessions: () -> Unit = {},
    onLinkExternalIdentity: (ExternalIdentityConnectionView) -> Unit = {},
    onUnlinkExternalIdentity: (ExternalIdentityConnectionView) -> Unit = {},
    onRefreshTwoFactorStatus: () -> Unit = {},
    onStartTwoFactorSetup: () -> Unit = {},
    onConfirmTwoFactorSetup: (String) -> Unit = {},
    onDisableTwoFactor: (String, String) -> Unit = { _, _ -> },
    onOpenAuthenticatorUri: (String) -> Unit = {},
    onClearAccountSecurityMessages: () -> Unit = {},
    onRefreshInvoiceWallet: () -> Unit = {},
    onSelectInvoiceScopeAndSearch: (InvoiceWalletScope, String) -> Unit = { _, _ -> },
    onLoadMoreInvoiceWallet: () -> Unit = {},
    onImportInvoiceFile: () -> Unit = {},
    onCaptureInvoicePhoto: () -> Unit = {},
    onCreateManualInvoice: (CreateManualInvoiceCommand, () -> Unit) -> Unit = { _, _ -> },
    onVerifyInvoice: (String) -> Unit = {},
    onOpenInvoiceShares: (String) -> Unit = {},
    onCloseInvoiceShares: () -> Unit = {},
    onCreateInvoiceShare: (String, ShareTargetType, String?, String?, Double?) -> Unit = { _, _, _, _, _ -> },
    onRevokeInvoiceShare: (String, String) -> Unit = { _, _ -> },
    onOpenInvoiceTrace: (String) -> Unit = {},
    onCloseInvoiceTrace: () -> Unit = {},
    onClearInvoiceFeedback: () -> Unit = {},
    onPreviewInvoiceSplit: (List<InvoiceAllocationPreviewItem>, BudgetBasis?, String?) -> Unit = { _, _, _ -> },
    onClearInvoicePreview: () -> Unit = {},
    onApplyInvoiceSelection: (String, InvoiceFieldSelectionPayload?, FormComponentDefinition?, String?, Int?) -> Unit = { _, _, _, _, _ -> }
) {
    val contentState = contentAi.contentState
    val aiAssistantState = contentAi.aiAssistantState
    val onLoadContentList = contentAi.onLoadContentList
    val onOpenContentDetail = contentAi.onOpenContentDetail
    val onCloseContentDetail = contentAi.onCloseContentDetail
    val onAcknowledgeContent = contentAi.onAcknowledgeContent
    val onToggleNewsLike = contentAi.onToggleNewsLike
    val onPostNewsComment = contentAi.onPostNewsComment
    val onDownloadContentAttachment = contentAi.onDownloadContentAttachment
    val onLoadAiBootstrap = contentAi.onLoadAiBootstrap
    val onSelectAiAgent = contentAi.onSelectAiAgent
    val onSelectAiModel = contentAi.onSelectAiModel
    val onSelectAiThinkingEffort = contentAi.onSelectAiThinkingEffort
    val onStartNewAiChat = contentAi.onStartNewAiChat
    val onOpenAiConversation = contentAi.onOpenAiConversation
    val onDeleteAiConversation = contentAi.onDeleteAiConversation
    val onPickAiAttachment = contentAi.onPickAiAttachment
    val onRemoveAiAttachment = contentAi.onRemoveAiAttachment
    val onSendAiMessage = contentAi.onSendAiMessage
    val onDecideAiPendingAction = contentAi.onDecideAiPendingAction
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(MobileTab.HOME) }
    var showAnalyticsOverlay by remember { mutableStateOf(false) }
    var showAttendanceOverlay by remember { mutableStateOf(false) }
    var showInvoiceWalletOverlay by remember { mutableStateOf(false) }
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var showUserProfileOverlay by remember { mutableStateOf(false) }
    var showMyPermissionsOverlay by remember { mutableStateOf(false) }
    var showAccountSecurityOverlay by remember { mutableStateOf(false) }
    var showTwoFactorSettingsOverlay by remember { mutableStateOf(false) }
    var showGlobalSearchOverlay by remember { mutableStateOf(false) }
    var showContentOverlay by remember { mutableStateOf(false) }
    var showAiAssistantOverlay by remember { mutableStateOf(false) }
    var pendingAiInitialPrompt by remember { mutableStateOf<String?>(null) }
    var personalCenterOverlay by remember { mutableStateOf<PersonalCenterOverlayRequest?>(null) }
    var scannedPlainText by remember { mutableStateOf<String?>(null) }
    var showTenantSheet by remember { mutableStateOf(false) }
    var showTopMoreMenu by remember { mutableStateOf(false) }
    val hasAttendanceAccess = serverState.activeDiscovery?.capabilities?.attendance == true
    val hasInvoiceAccess = serverState.activeDiscovery?.capabilities?.invoice == true &&
        !workspaceState.workspaceContext?.tenantId.isNullOrBlank()
    val hasContentAccess = serverState.activeDiscovery?.capabilities?.content == true
    val hasAiAccess = serverState.activeDiscovery?.capabilities?.aiAssistant == true
    val hasContactsAccess = serverState.activeDiscovery?.capabilities?.contacts == true &&
        workspaceState.workspaceContext?.scopeType != org.simplepoint.mobile.core.auth.WorkspaceScopeType.PLATFORM &&
        workspaceState.workspaceContext?.scopeType != org.simplepoint.mobile.core.auth.WorkspaceScopeType.SYSTEM

    fun openContentOverlay(kind: ContentKind, itemId: String? = null) {
        personalCenterOverlay = null
        showGlobalSearchOverlay = false
        showAiAssistantOverlay = false
        showContentOverlay = true
        if (!itemId.isNullOrBlank()) {
            onOpenContentDetail(kind, itemId)
        } else {
            onCloseContentDetail()
            onLoadContentList(kind, "", false)
        }
    }

    fun openAiOverlay(agentCode: String? = null, initialPrompt: String? = null) {
        personalCenterOverlay = null
        showGlobalSearchOverlay = false
        showContentOverlay = false
        pendingAiInitialPrompt = initialPrompt?.takeIf { it.isNotBlank() }
        showAiAssistantOverlay = true
        onLoadAiBootstrap(agentCode)
    }

    fun dispatchMobileQrAction(action: MobileQrAction) {
        when (action) {
            is MobileQrAction.ConnectServer -> onConnectScannedServer(action.serverUrl)
            is MobileQrAction.QrLogin -> onScanQrLogin(action.ticket)
            is MobileQrAction.OpenAppPage -> {
                personalCenterOverlay = null
                if (!action.recordId.isNullOrBlank()) {
                    onOpenPublishedPageRecord(action.applicationId, action.pageId, action.recordId)
                } else {
                    onOpenPublishedPage(action.applicationId, action.pageId)
                }
            }
            is MobileQrAction.OpenWorkflowTask -> {
                personalCenterOverlay = null
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                }
                onOpenWorkflowTaskById(action.taskId)
            }
            is MobileQrAction.OpenWorkflowInstance -> {
                personalCenterOverlay = null
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                }
                onOpenWorkflowInstanceById(action.instanceId)
            }
            is MobileQrAction.OpenWorkflowTab -> {
                val targetTab = runCatching { WorkflowListTab.valueOf(action.tab.uppercase()) }
                    .getOrDefault(WorkflowListTab.PENDING)
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    personalCenterOverlay = null
                    activeTab = MobileTab.WORKFLOW
                    onSelectWorkflowTab(targetTab, null)
                }
            }
            is MobileQrAction.OpenPersonalSection -> {
                val sec = when (action.section.lowercase()) {
                    "todos" -> PersonalCenterSection.TODOS
                    "messages" -> PersonalCenterSection.MESSAGES
                    else -> PersonalCenterSection.ITEMS
                }
                personalCenterOverlay = PersonalCenterOverlayRequest(
                    section = sec,
                    itemsView = action.filter ?: "ACTIVE",
                    unreadOnly = false,
                    notificationId = if (sec == PersonalCenterSection.MESSAGES) action.itemId else null,
                    notificationKind = if (sec == PersonalCenterSection.MESSAGES && action.itemId != null) "PERSONAL_MESSAGE" else null
                )
            }
            is MobileQrAction.OpenAnalytics -> {
                personalCenterOverlay = null
                if (workspaceState.hasAnalyticsAccess) {
                    showAnalyticsOverlay = true
                    onRefreshAnalytics()
                }
            }
            is MobileQrAction.OpenAnalyticsDashboard -> {
                personalCenterOverlay = null
                showAnalyticsOverlay = true
                onSelectAnalyticsDashboard(action.dashboardId)
            }
            is MobileQrAction.OpenPortalView -> {
                personalCenterOverlay = null
                activeTab = MobileTab.HOME
                onOpenPortalView(action.portalId)
            }
            is MobileQrAction.OpenAttendance -> {
                personalCenterOverlay = null
                if (hasAttendanceAccess) {
                    showAttendanceOverlay = true
                    onRefreshAttendance(false)
                }
            }
            is MobileQrAction.OpenContent -> {
                openContentOverlay(ContentKind.fromWire(action.kind), action.itemId)
            }
            is MobileQrAction.OpenAiAssistant -> {
                if (hasAiAccess) {
                    openAiOverlay(action.agentCode, action.initialPrompt)
                }
            }
            is MobileQrAction.OpenExternalUrl -> onOpenUpdateUrl(action.url)
            is MobileQrAction.PlainValue -> Unit
        }
    }

    fun handleRouteOrQrPayload(rawPayload: String?) {
        val raw = rawPayload?.trim().orEmpty()
        if (raw.isEmpty()) return
        when (val action = MobileQrRouter.parse(raw)) {
            is MobileQrAction.PlainValue -> {
                val routeAction = MobileQrRouter.parseRoutePath(raw)
                if (routeAction != null && routeAction !is MobileQrAction.PlainValue) {
                    dispatchMobileQrAction(routeAction)
                } else if (raw.contains("invoice", ignoreCase = true) && hasInvoiceAccess) {
                    showInvoiceWalletOverlay = true
                    onRefreshInvoiceWallet()
                } else if (raw.contains("workflow", ignoreCase = true) && workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                }
            }
            else -> dispatchMobileQrAction(action)
        }
    }

    fun handleNotificationLink(rawLink: String?) {
        val action = MobileQrRouter.parseNotificationLink(rawLink)
        if (action != null) {
            dispatchMobileQrAction(action)
        }
    }

    // Keep selected tab strictly within server-authorized visibleTabs (no ghost/disabled tabs).
    LaunchedEffect(workspaceState.visibleTabs) {
        if (!workspaceState.visibleTabs.contains(activeTab)) {
            activeTab = workspaceState.visibleTabs.firstOrNull() ?: MobileTab.HOME
        }
    }

    // Consume sanitized push notification deep links cleanly.
    LaunchedEffect(pendingDestination) {
        when (pendingDestination) {
            is MobileDestination.WorkflowTask -> {
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                    onSelectWorkflowTab(WorkflowListTab.PENDING, null)
                }
                val targetTaskId = pendingDestination.taskId?.takeIf { it.isNotBlank() }
                val targetInstId = pendingDestination.instanceId?.takeIf { it.isNotBlank() }
                when {
                    targetTaskId != null -> onOpenWorkflowTaskById(targetTaskId)
                    targetInstId != null -> onOpenWorkflowInstanceById(targetInstId)
                }
                onConsumePendingDestination()
            }
            is MobileDestination.WorkflowInstance -> {
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                    onSelectWorkflowTab(WorkflowListTab.STARTED, null)
                }
                if (pendingDestination.instanceId.isNotBlank()) {
                    onOpenWorkflowInstanceById(pendingDestination.instanceId)
                }
                onConsumePendingDestination()
            }
            is MobileDestination.Analytics -> {
                if (workspaceState.hasAnalyticsAccess) {
                    showAnalyticsOverlay = true
                    onRefreshAnalytics()
                }
                onConsumePendingDestination()
            }
            is MobileDestination.Attendance -> {
                if (hasAttendanceAccess) {
                    showAttendanceOverlay = true
                    onRefreshAttendance(false)
                }
                onConsumePendingDestination()
            }
            is MobileDestination.PersonalMessages -> {
                activeTab = MobileTab.HOME
                personalCenterOverlay = PersonalCenterOverlayRequest(
                    section = PersonalCenterSection.MESSAGES,
                    itemsView = "ACTIVE",
                    unreadOnly = pendingDestination.notificationId.isNullOrBlank(),
                    notificationId = pendingDestination.notificationId,
                    notificationKind = pendingDestination.notificationKind
                )
                onRefreshWorkspace()
                onConsumePendingDestination()
            }
            is MobileDestination.AppRecord -> {
                if (workspaceState.visibleTabs.contains(MobileTab.APPS)) {
                    activeTab = MobileTab.APPS
                }
                onOpenPublishedPageRecord(
                    pendingDestination.applicationId,
                    pendingDestination.pageId,
                    pendingDestination.recordId
                )
                onConsumePendingDestination()
            }
            is MobileDestination.ContentItem -> {
                openContentOverlay(ContentKind.fromWire(pendingDestination.kind), pendingDestination.itemId)
                onConsumePendingDestination()
            }
            is MobileDestination.AiAssistant -> {
                if (hasAiAccess) {
                    openAiOverlay(pendingDestination.agentCode, pendingDestination.initialPrompt)
                }
                onConsumePendingDestination()
            }
            null -> Unit
        }
    }

    // Full-screen overlays: Reference Drill-Through Stack, Low-Code Form Editor/List, Workflow Detail, Analytics, Attendance, Settings
    val topDrillThrough = appRuntimeState.drillThroughStack.lastOrNull()
    if (topDrillThrough != null) {
        DrillThroughRecordScreen(
            frame = topDrillThrough,
            depth = appRuntimeState.drillThroughStack.size,
            imageUrlResolver = tenantLogoUrlResolver,
            authHeadersProvider = tenantLogoHeadersProvider,
            onBack = onPopDrillThrough,
            onOpenReferenceDetail = onOpenReferenceDetail,
            onDownloadOpenAttachment = onDownloadOpenAttachment,
            onSelectRelatedTab = { tabKey -> onSelectRelatedTab(tabKey, true) },
            onLoadMoreRelatedTab = { tabKey -> onLoadMoreRelatedTab(tabKey, true) },
            onOpenRelatedRecord = onOpenRelatedRecord
        )
        return
    }

    val activeDetail = workflowState.detail
    if (activeDetail != null) {
        WorkflowDetailScreen(
            detail = activeDetail,
            permissions = workflowState.permissions,
            onBack = onCloseWorkflowDetail,
            onClaim = onClaimTask,
            onApprove = onApproveTask,
            onReject = onRejectTask,
            onWithdraw = onWithdrawInstance,
            onCancelInstance = onCancelWorkflowInstance,
            onOpenResubmit = onOpenResubmitWorkflowInstance,
            onSelectNode = onSelectWorkflowDiagramNode,
            onNavigateLinkedInstance = onNavigateLinkedWorkflowInstance,
            onNavigateBackLinkedInstance = onNavigateBackLinkedWorkflowInstance,
            onDownloadAttachment = onDownloadOpenAttachment,
            onOpenReferenceDrillThrough = onOpenWorkflowReferenceDrillThrough,
            onOpenColleagueByName = if (hasContactsAccess) onOpenColleagueByName else null
        )
        workflowState.startSheet?.let { sheet ->
            StartOrResubmitWorkflowSheet(
                sheet = sheet,
                onDismiss = onCloseStartWorkflowSheet,
                onSelectDefinition = onSelectStartWorkflowDefinition,
                onSubmit = onSubmitStartOrResubmitWorkflow
            )
        }
        if (hasContactsAccess) {
            ContactMemberDetailModal(
                detail = contactsState.selectedMemberDetail,
                loading = contactsState.detailLoading,
                submitting = contactsState.submitting,
                tenantName = workspaceState.activeTenant?.tenantName,
                allowExport = contactsState.capabilities?.allowExportToDeviceContacts != false,
                imageUrlResolver = tenantLogoUrlResolver,
                authHeadersProvider = tenantLogoHeadersProvider,
                onDismiss = onCloseContactMemberDetail,
                onToggleFavorite = { uid, fav -> onToggleContactFavorite(FavoriteTargetType.MEMBER, uid, fav) }
            )
        }
        return
    }

    val activeDescriptor = appRuntimeState.descriptor
    val activeEditor = appRuntimeState.editor
    if (activeDescriptor != null && activeEditor != null) {
        AppRuntimeFormScreen(
            descriptor = activeDescriptor,
            editor = activeEditor,
            resolvedReferenceLabels = appRuntimeState.resolvedReferenceLabels,
            drillThroughFlags = appRuntimeState.drillThroughFlags,
            resolvedIdentityLabels = appRuntimeState.resolvedIdentityLabels,
            referencePicker = appRuntimeState.referencePicker,
            identityPicker = appRuntimeState.identityPicker,
            imageUrlResolver = tenantLogoUrlResolver,
            authHeadersProvider = tenantLogoHeadersProvider,
            onBack = onClosePublishedEditor,
            onSwitchToEdit = onSwitchEditorToEditMode,
            onStartApprovalForCurrent = {
                val recId = activeEditor.recordId ?: return@AppRuntimeFormScreen
                val matching = appRuntimeState.records.firstOrNull { it.id == recId }
                    ?: ApplicationFormRecordView(
                        id = recId,
                        version = activeEditor.expectedVersion ?: 0L,
                        state = activeEditor.currentState ?: org.simplepoint.mobile.form.FormRecordState.DRAFT
                    )
                onClosePublishedEditor()
                onStartApprovalForRecord(matching)
            },
            onUpdateField = onUpdatePublishedField,
            onUpsertDetailRow = onUpsertDetailRow,
            onRemoveDetailRow = onRemoveDetailRow,
            onOpenReferenceSearch = onSearchReferences,
            onLoadMoreReferences = onLoadMoreReferences,
            onSelectReferenceOption = onSelectReferenceOption,
            onRefreshReferenceMapping = onRefreshReferenceMapping,
            onConfirmReferenceMapping = onConfirmReferenceMapping,
            onDismissReferenceMapping = onDismissReferenceMapping,
            onCloseReferencePicker = onCloseReferencePicker,
            onOpenReferenceDetail = onOpenReferenceDetail,
            onOpenIdentitySearch = onSearchIdentityDirectory,
            onCacheIdentityLabels = onCacheIdentityLabels,
            onCloseIdentityPicker = onCloseIdentityPicker,
            onPickAttachmentFile = onPickAttachmentFile,
            onCaptureAttachmentPhoto = onCaptureAttachmentPhoto,
            onUploadSignature = onUploadSignature,
            onScanFieldBarcode = onRequestQrScan,
            onOpenColleagueById = if (hasContactsAccess) onOpenContactMemberDetail else null,
            onDownloadOpenAttachment = onDownloadOpenAttachment,
            onCaptureLocation = onCaptureLocationForField,
            onOpenScene = onOpenScene,
            onApplyTopScene = onApplyTopScene,
            onDismissTopScene = onDismissTopScene,
            onResetForm = onResetForm,
            onSelectRelatedTab = { tabKey -> onSelectRelatedTab(tabKey, false) },
            onLoadMoreRelatedTab = { tabKey -> onLoadMoreRelatedTab(tabKey, false) },
            onOpenRelatedRecord = onOpenRelatedRecord,
            onOpenWorkflowProgress = onOpenWorkflowInstanceById,
            onRetrySubmission = onRetryRecordSubmission,
            hasInvoiceAccess = hasInvoiceAccess,
            invoiceState = invoiceState,
            onLoadInvoiceWallet = onSelectInvoiceScopeAndSearch,
            onLoadMoreInvoiceWallet = onLoadMoreInvoiceWallet,
            onImportInvoiceFile = onImportInvoiceFile,
            onCaptureInvoicePhoto = onCaptureInvoicePhoto,
            onPreviewInvoiceSplit = onPreviewInvoiceSplit,
            onClearInvoicePreview = onClearInvoicePreview,
            onApplyInvoiceSelection = onApplyInvoiceSelection,
            onPreviewCalculation = onPreviewCalculation,
            onSaveDraft = onSavePublishedDraft,
            onSubmit = onSubmitPublishedRecord
        )
        if (hasContactsAccess) {
            ContactMemberDetailModal(
                detail = contactsState.selectedMemberDetail,
                loading = contactsState.detailLoading,
                submitting = contactsState.submitting,
                tenantName = workspaceState.activeTenant?.tenantName,
                allowExport = contactsState.capabilities?.allowExportToDeviceContacts != false,
                imageUrlResolver = tenantLogoUrlResolver,
                authHeadersProvider = tenantLogoHeadersProvider,
                onDismiss = onCloseContactMemberDetail,
                onToggleFavorite = { uid, fav -> onToggleContactFavorite(FavoriteTargetType.MEMBER, uid, fav) }
            )
        }
        return
    }
    if (appRuntimeState.isPageOpen || activeDescriptor != null) {
        AppRuntimeListScreen(
            runtimeState = appRuntimeState,
            onBack = onClosePublishedPage,
            onRefresh = onRefreshPublishedRecords,
            onSearch = onSearchPublishedRecords,
            onLoadMore = onLoadMorePublishedRecords,
            onCreateNew = onCreatePublishedRecord,
            onOpenRecord = onOpenPublishedRecord,
            onDeleteRecord = onDeletePublishedRecord,
            onStartApproval = onStartApprovalForRecord,
            onSelectWorkflowDefinition = onSelectWorkflowDefinition,
            onUpdateWorkflowTitle = onUpdateWorkflowTitle,
            onUpdateWorkflowVariable = onUpdateWorkflowVariable,
            onUpdateWorkflowCcUsers = onUpdateWorkflowCcUsers,
            onOpenIdentitySearch = onSearchIdentityDirectory,
            onCacheIdentityLabels = onCacheIdentityLabels,
            onCloseIdentityPicker = onCloseIdentityPicker,
            imageUrlResolver = tenantLogoUrlResolver,
            authHeadersProvider = tenantLogoHeadersProvider,
            onSubmitWorkflowApproval = onSubmitWorkflowApproval,
            onCloseSubmissionSheet = onCloseSubmissionSheet,
            onGoToWorkflows = {
                onClosePublishedPage()
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                    onSelectWorkflowTab(WorkflowListTab.STARTED, null)
                }
            },
            onScanSearchCode = onRequestQrScan
        )
        return
    }

    val personalOverlay = personalCenterOverlay
    if (personalOverlay != null) {
        PersonalCenterScreen(
            initialSection = personalOverlay.section,
            initialItemsView = personalOverlay.itemsView,
            initialUnreadOnly = personalOverlay.unreadOnly,
            initialNotificationId = personalOverlay.notificationId,
            initialNotificationKind = personalOverlay.notificationKind,
            personalState = personalState,
            isNetworkOnline = isNetworkOnline,
            onBack = { personalCenterOverlay = null },
            onLoadItems = onLoadPersonalItems,
            onCreateItem = onCreatePersonalItem,
            onItemAction = onPersonalItemAction,
            onLoadTodos = onLoadPersonalTodos,
            onCreateTodo = onCreateTodo,
            onToggleTodoComplete = onToggleTodoComplete,
            onDeleteTodo = onDeleteTodo,
            onLoadNotifications = onLoadNotificationsPage,
            onMarkNotificationRead = onMarkNotificationRead,
            onMarkAllNotificationsRead = onMarkAllNotificationsRead,
            onLoadPersonalMessages = onLoadPersonalMessages,
            onPersonalMessageAction = onPersonalMessageAction,
            onDeletePersonalMessage = onDeletePersonalMessage,
            onMarkAllPersonalMessagesRead = onMarkAllPersonalMessagesRead,
            onLoadNotificationDetail = onLoadNotificationDetail,
            onLoadPersonalMessageDetail = onLoadPersonalMessageDetail,
            onOpenWorkflowTaskId = onOpenWorkflowTaskById,
            onOpenWorkflowInstanceId = onOpenWorkflowInstanceById,
            onGoToWorkflowPending = {
                personalCenterOverlay = null
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                    onSelectWorkflowTab(WorkflowListTab.PENDING, null)
                }
            },
            onGoToWorkflowStarted = {
                personalCenterOverlay = null
                if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                    activeTab = MobileTab.WORKFLOW
                    onSelectWorkflowTab(WorkflowListTab.STARTED, null)
                }
            },
            onOpenRoute = { path -> handleNotificationLink(path) }
        )
        return
    }

    if (showAiAssistantOverlay) {
        AiAssistantScreen(
            state = aiAssistantState,
            initialPrompt = pendingAiInitialPrompt,
            onConsumeInitialPrompt = { pendingAiInitialPrompt = null },
            onBack = { showAiAssistantOverlay = false },
            onSelectAgent = onSelectAiAgent,
            onSelectModel = onSelectAiModel,
            onSelectThinkingEffort = onSelectAiThinkingEffort,
            onNewChat = onStartNewAiChat,
            onOpenConversation = onOpenAiConversation,
            onDeleteConversation = onDeleteAiConversation,
            onPickAttachment = onPickAiAttachment,
            onRemoveAttachment = onRemoveAiAttachment,
            onSendMessage = onSendAiMessage,
            onDecidePendingAction = onDecideAiPendingAction,
            onOpenRoute = { route ->
                showAiAssistantOverlay = false
                handleNotificationLink(route)
            }
        )
        return
    }

    if (showContentOverlay) {
        ContentCenterScreen(
            state = contentState,
            hasAiAccess = hasAiAccess,
            onBack = {
                onCloseContentDetail()
                showContentOverlay = false
            },
            onSelectKind = { kind -> onLoadContentList(kind, "", false) },
            onSearch = { kw -> onLoadContentList(contentState.activeKind, kw, false) },
            onRefresh = { onLoadContentList(contentState.activeKind, contentState.searchQuery, false) },
            onLoadMore = { onLoadContentList(contentState.activeKind, contentState.searchQuery, true) },
            onOpenDetail = onOpenContentDetail,
            onCloseDetail = onCloseContentDetail,
            onAcknowledge = onAcknowledgeContent,
            onToggleNewsLike = onToggleNewsLike,
            onPostNewsComment = onPostNewsComment,
            onDownloadAttachment = onDownloadContentAttachment,
            onAskAiAboutItem = { item ->
                val prompt = "请基于《${item.title}》为我解读核心要点与执行要求。"
                openAiOverlay(null, prompt)
            },
            onOpenRoute = { route ->
                showContentOverlay = false
                handleNotificationLink(route)
            }
        )
        return
    }

    if (showGlobalSearchOverlay) {
        GlobalSearchOverlay(
            searchState = globalSearchState,
            hasAiAccess = hasAiAccess,
            onSearch = onRunGlobalSearch,
            onBack = {
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
            },
            onOpenServerHit = { hit ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                when (hit.type.uppercase()) {
                    "POLICY" -> openContentOverlay(ContentKind.POLICY, hit.id)
                    "ANNOUNCEMENT" -> openContentOverlay(ContentKind.ANNOUNCEMENT, hit.id)
                    "NEWS" -> openContentOverlay(ContentKind.NEWS, hit.id)
                    "CONTACT" -> onOpenContactMemberDetail(hit.id)
                    "KNOWLEDGE" -> {
                        if (hasAiAccess) {
                            openAiOverlay(null, "请结合知识库资料《${hit.title}》为我总结核心内容。")
                        } else {
                            handleNotificationLink(hit.url)
                        }
                    }
                    else -> handleNotificationLink(hit.url)
                }
            },
            onAskAi = { q ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                if (hasAiAccess) {
                    openAiOverlay(null, q.takeIf { it.isNotBlank() })
                }
            },
            onOpenApp = { app ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                app.parseAppAndPageIds()?.let { (appId, pageId) -> onOpenPublishedPage(appId, pageId) }
            },
            onOpenMember = { member ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                onOpenContactMemberDetail(member.userId)
            },
            onOpenExternalContact = { ext ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                if (workspaceState.visibleTabs.contains(MobileTab.CONTACTS)) {
                    activeTab = MobileTab.CONTACTS
                    onSelectContactsSection(ContactsTabSection.EXTERNAL)
                    onSearchExternalContacts(ext.name)
                }
            },
            onOpenWorkflowTask = { task ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                onOpenWorkflowTask(task)
            },
            onOpenWorkflowInstance = { inst ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                onOpenWorkflowInstance(inst)
            },
            onOpenTodo = { todo ->
                showGlobalSearchOverlay = false
                onClearGlobalSearch()
                handleRouteOrQrPayload(todo.linkPath)
            }
        )
        return
    }

    if (showAnalyticsOverlay && workspaceState.hasAnalyticsAccess) {
        AnalyticsScreen(
            analyticsState = analyticsState,
            onBack = { showAnalyticsOverlay = false },
            onSelectDashboard = onSelectAnalyticsDashboard,
            onSelectDateRange = onSelectAnalyticsDateRange,
            onRefresh = onRefreshAnalytics
        )
        return
    }

    if (showAttendanceOverlay && hasAttendanceAccess) {
        AttendanceScreen(
            state = attendanceState,
            calibratedNowProvider = calibratedNowProvider,
            checkLocationPermission = checkAttendanceLocationPermission,
            onBack = { showAttendanceOverlay = false },
            onRefreshAll = onRefreshAttendance,
            onAutoRefreshLocation = onAutoRefreshAttendanceLocation,
            onRequestLocationFix = onRequestAttendanceLocation,
            onSubmitPunch = onSubmitAttendancePunch,
            onLoadMonthly = onLoadMonthlyAttendance
        )
        return
    }

    if (showInvoiceWalletOverlay && hasInvoiceAccess) {
        InvoiceWalletScreen(
            state = invoiceState,
            onBack = { showInvoiceWalletOverlay = false },
            onRefresh = onRefreshInvoiceWallet,
            onSelectScopeAndSearch = onSelectInvoiceScopeAndSearch,
            onLoadMore = onLoadMoreInvoiceWallet,
            onImportInvoiceFile = onImportInvoiceFile,
            onCaptureInvoicePhoto = onCaptureInvoicePhoto,
            onCreateManualInvoice = onCreateManualInvoice,
            onVerifyInvoice = onVerifyInvoice,
            onOpenShares = onOpenInvoiceShares,
            onCloseShares = onCloseInvoiceShares,
            onCreateShare = onCreateInvoiceShare,
            onRevokeShare = onRevokeInvoiceShare,
            onOpenTrace = onOpenInvoiceTrace,
            onCloseTrace = onCloseInvoiceTrace,
            onClearFeedback = onClearInvoiceFeedback
        )
        return
    }

    if (showUserProfileOverlay) {
        UserProfileScreen(
            state = userProfileState,
            workspaceState = workspaceState,
            imageUrlResolver = tenantLogoUrlResolver,
            authHeadersProvider = tenantLogoHeadersProvider,
            onBack = { showUserProfileOverlay = false },
            onRefresh = onLoadUserProfile,
            onPickAvatarFromGallery = onPickAvatarFromGallery,
            onCaptureAvatarFromCamera = onCaptureAvatarFromCamera,
            onSaveProfile = onSaveUserProfile,
            onChangePassword = onChangeUserPassword,
            onSendEmailVerificationCode = onSendEmailVerificationCode,
            onConfirmEmailVerificationCode = onConfirmEmailVerificationCode,
            onClearFeedback = onClearUserProfileFeedback
        )
        return
    }

    if (showMyPermissionsOverlay) {
        MyPermissionsScreen(
            state = userProfileState,
            workspaceState = workspaceState,
            onBack = { showMyPermissionsOverlay = false },
            onSelectRole = { roleId -> onLoadMyPermissions(roleId, userProfileState.accessKeyword, true) },
            onSearchKeyword = { kw -> onLoadMyPermissions(userProfileState.accessRoleId, kw, true) },
            onRefresh = { onLoadMyPermissions(userProfileState.accessRoleId, userProfileState.accessKeyword, true) },
            onLoadMore = { onLoadMyPermissions(userProfileState.accessRoleId, userProfileState.accessKeyword, false) },
            onOpenPageDetail = onOpenPermissionPageDetail,
            onClosePageDetail = onClosePermissionPageDetail
        )
        return
    }

    if (showTwoFactorSettingsOverlay) {
        TwoFactorSettingsScreen(
            state = accountSecurityState,
            fallbackTwoFactorEnabled = userProfileState.profile?.twoFactorEnabled == true,
            onBack = {
                showTwoFactorSettingsOverlay = false
                onClearAccountSecurityMessages()
            },
            onRefreshStatus = onRefreshTwoFactorStatus,
            onStartSetup = onStartTwoFactorSetup,
            onConfirmSetup = onConfirmTwoFactorSetup,
            onDisableTwoFactor = onDisableTwoFactor,
            onOpenAuthenticatorUri = onOpenAuthenticatorUri,
            onClearMessages = onClearAccountSecurityMessages
        )
        return
    }

    if (showAccountSecurityOverlay) {
        AccountSecurityScreen(
            state = accountSecurityState,
            twoFactorEnabled = accountSecurityState.twoFactorEnabled || userProfileState.profile?.twoFactorEnabled == true,
            onBack = { showAccountSecurityOverlay = false },
            onRefresh = onLoadAccountSecurity,
            onRevokeSession = onRevokeSession,
            onRevokeOtherSessions = onRevokeOtherSessions,
            onLinkExternalIdentity = onLinkExternalIdentity,
            onUnlinkExternalIdentity = onUnlinkExternalIdentity,
            onOpenTwoFactorSetup = {
                onClearAccountSecurityMessages()
                showTwoFactorSettingsOverlay = true
            },
            onOpenChangePassword = {
                showAccountSecurityOverlay = false
                showUserProfileOverlay = true
                onLoadUserProfile()
            },
            onClearMessages = onClearAccountSecurityMessages
        )
        return
    }

    if (showSettingsOverlay) {
        SettingsScreen(
            serverState = serverState,
            workspaceState = workspaceState,
            registeredDevices = personalState.registeredDevices,
            sseState = personalState.sseState,
            deviceRegistrationStatus = personalState.deviceRegistrationStatus,
            notificationPermissionGranted = notificationPermissionGranted,
            currentDeviceId = currentDeviceId,
            languagePreference = languagePreference,
            biometricLockEnabled = biometricLockEnabled,
            biometricLockTimeoutMinutes = biometricLockTimeoutMinutes,
            preventScreenshots = preventScreenshots,
            availableAppUpdate = availableAppUpdate,
            checkingAppUpdate = checkingAppUpdate,
            appUpdateFeedback = appUpdateFeedback,
            onBack = { showSettingsOverlay = false },
            onSelectLanguage = onSelectLanguage,
            onUpdateAppearance = onUpdateAppearance,
            onToggleBiometricLock = onToggleBiometricLock,
            onSelectBiometricTimeout = onSelectBiometricTimeout,
            onTogglePreventScreenshots = onTogglePreventScreenshots,
            onCheckForAppUpdate = onCheckForAppUpdate,
            onClearAppUpdateFeedback = onClearAppUpdateFeedback,
            onOpenUpdateUrl = onOpenUpdateUrl,
            onOpenAccountSecurity = {
                showSettingsOverlay = false
                showAccountSecurityOverlay = true
            },
            onOpenServerManager = {
                showSettingsOverlay = false
                onOpenServerManager()
            },
            onSwitchServer = { sid ->
                showSettingsOverlay = false
                onSwitchServer(sid)
            },
            onRequestNotificationPermission = onRequestNotificationPermission,
            onOpenSystemNotificationSettings = onOpenSystemNotificationSettings,
            onSyncPushDevice = onSyncPushDevice,
            onSendLocalTestNotification = onSendLocalTestNotification,
            onUnregisterDevice = onUnregisterDevice,
            onLogout = {
                showSettingsOverlay = false
                onLogout()
            }
        )
        return
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        val activeTenant = workspaceState.activeTenant
                        val canSwitchTenant = workspaceState.tenants.size > 1
                        val primaryTitle = if (activeTenant != null) {
                            tr.tenantDisplayName(activeTenant)
                        } else {
                            serverState.activeProfile?.displayName ?: "SimplePoint"
                        }
                        val secondaryTitle = serverState.activeProfile?.displayName
                            ?.takeIf { it.isNotBlank() && it != primaryTitle }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (canSwitchTenant) {
                                        Modifier.clickable { showTenantSheet = true }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TenantMarkBadge(
                                tenantType = activeTenant?.tenantType,
                                tenantLogo = activeTenant?.tenantLogo,
                                size = 30.dp,
                                imageUrlResolver = tenantLogoUrlResolver,
                                authHeadersProvider = tenantLogoHeadersProvider
                            )
                            Column(horizontalAlignment = Alignment.Start) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = primaryTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (canSwitchTenant) {
                                        Icon(
                                            imageVector = Icons.Outlined.ExpandMore,
                                            contentDescription = tr.switchWorkspaceTitle,
                                            tint = sp.onSurfaceVariantColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (!secondaryTitle.isNullOrBlank()) {
                                    Text(
                                        text = secondaryTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    ),
                    actions = {
                        val topMoreActions = remember(hasAttendanceAccess) {
                            buildTopBarMoreMenuActions(hasAttendanceAccess)
                        }
                        if (hasAiAccess) {
                            IconButton(onClick = { openAiOverlay(null, null) }) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = if (tr.locale.startsWith("en", true)) "AI Assistant" else "AI 助手",
                                    tint = sp.primaryColor
                                )
                            }
                        }
                        IconButton(onClick = { showGlobalSearchOverlay = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = tr.globalSearchTitle,
                                tint = sp.onSurfaceVariantColor
                            )
                        }
                        Box {
                            IconButton(onClick = { showTopMoreMenu = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = tr.moreActions,
                                    tint = sp.onSurfaceVariantColor
                                )
                            }
                            DropdownMenu(
                                expanded = showTopMoreMenu,
                                onDismissRequest = { showTopMoreMenu = false },
                                containerColor = sp.surfaceColor,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.5.dp, sp.outlineVariantColor)
                            ) {
                                topMoreActions.forEach { action ->
                                    when (action) {
                                        TopBarMoreMenuAction.SCAN_QR -> {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = tr.scanQrAction,
                                                        color = sp.onSurfaceColor
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Outlined.QrCodeScanner,
                                                        contentDescription = null,
                                                        tint = sp.onSurfaceVariantColor,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                },
                                                onClick = {
                                                    showTopMoreMenu = false
                                                    onRequestQrScan { raw ->
                                                        when (val parsed = MobileQrRouter.parse(raw)) {
                                                            is MobileQrAction.PlainValue -> scannedPlainText = parsed.value
                                                            else -> handleRouteOrQrPayload(raw)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        TopBarMoreMenuAction.ATTENDANCE -> {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = tr.attendanceTitle,
                                                        color = sp.onSurfaceColor
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Outlined.MyLocation,
                                                        contentDescription = null,
                                                        tint = sp.onSurfaceVariantColor,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                },
                                                onClick = {
                                                    showTopMoreMenu = false
                                                    showAttendanceOverlay = true
                                                    onRefreshAttendance(false)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        },
        bottomBar = {
            NavigationBar(containerColor = sp.surfaceColor) {
                workspaceState.visibleTabs.forEach { tab ->
                    val selected = activeTab == tab
                    val (label, icon) = when (tab) {
                        MobileTab.HOME -> tr.tabHome to Icons.Outlined.Home
                        MobileTab.WORKFLOW -> tr.tabWorkflow to Icons.Outlined.AssignmentTurnedIn
                        MobileTab.APPS -> tr.tabApps to Icons.Outlined.Apps
                        MobileTab.CONTACTS -> tr.tabContacts to Icons.Outlined.Contacts
                        MobileTab.PROFILE -> tr.tabProfile to Icons.Outlined.PersonOutline
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            activeTab = tab
                            if (tab == MobileTab.CONTACTS && contactsState.capabilities == null && !contactsState.loading) {
                                onRefreshContacts()
                            }
                            if (tab == MobileTab.PROFILE && userProfileState.profile == null && !userProfileState.loadingProfile) {
                                onLoadUserProfile()
                            }
                        },
                        icon = {
                            if (tab == MobileTab.HOME && personalState.totalUnreadCount > 0L) {
                                BadgedBox(badge = {
                                    Badge { Text(personalState.totalUnreadCount.coerceAtMost(99).toString()) }
                                }) {
                                    Icon(icon, contentDescription = label)
                                }
                            } else {
                                Icon(icon, contentDescription = label)
                            }
                        },
                        label = { Text(label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = sp.onSelectedColor,
                            selectedTextColor = sp.onSelectedColor,
                            indicatorColor = sp.selectedColor,
                            unselectedIconColor = sp.onSurfaceVariantColor,
                            unselectedTextColor = sp.onSurfaceVariantColor
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MobileTab.HOME -> HomeScreen(
                    workspaceState = workspaceState,
                    personalState = personalState,
                    portalState = portalState,
                    hasAttendanceAccess = hasAttendanceAccess,
                    hasInvoiceAccess = hasInvoiceAccess,
                    hasContentAccess = hasContentAccess,
                    hasAiAccess = hasAiAccess,
                    invoiceSummary = invoiceState.summary,
                    pinnedAppPaths = pinnedAppPaths,
                    isNetworkOnline = isNetworkOnline,
                    availableAppUpdate = availableAppUpdate,
                    onRefresh = onRefreshWorkspace,
                    onSwitchPortal = onSwitchPortal,
                    onSavePortalMobileOverlay = onSavePortalMobileOverlay,
                    onResetPortalOverlay = onResetPortalOverlay,
                    onOpenGlobalSearch = { showGlobalSearchOverlay = true },
                    onOpenPublishedPage = onOpenPublishedPage,
                    onOpenAnalytics = {
                        showAnalyticsOverlay = true
                        onRefreshAnalytics()
                    },
                    onOpenAnalyticsDashboard = { dashboardId ->
                        showAnalyticsOverlay = true
                        if (!dashboardId.isNullOrBlank()) {
                            onSelectAnalyticsDashboard(dashboardId)
                        } else {
                            onRefreshAnalytics()
                        }
                    },
                    onOpenAttendance = {
                        showAttendanceOverlay = true
                        onRefreshAttendance(false)
                    },
                    onOpenInvoiceWallet = {
                        showInvoiceWalletOverlay = true
                        onRefreshInvoiceWallet()
                    },
                    onOpenContentCenter = { kind -> openContentOverlay(kind, null) },
                    onOpenContentDetail = { kind, id -> openContentOverlay(kind, id) },
                    onOpenAiAssistant = { agentCode, prompt -> openAiOverlay(agentCode, prompt) },
                    onOpenPersonalCenter = { section, itemsView, unreadOnly ->
                        personalCenterOverlay = PersonalCenterOverlayRequest(section, itemsView, unreadOnly)
                    },
                    onOpenWorkflowPending = {
                        if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                            activeTab = MobileTab.WORKFLOW
                            onSelectWorkflowTab(WorkflowListTab.PENDING, null)
                        } else {
                            personalCenterOverlay = PersonalCenterOverlayRequest(PersonalCenterSection.TODOS, "ACTIVE", false)
                        }
                    },
                    onOpenWorkflowStarted = {
                        if (workspaceState.visibleTabs.contains(MobileTab.WORKFLOW)) {
                            activeTab = MobileTab.WORKFLOW
                            onSelectWorkflowTab(WorkflowListTab.STARTED, null)
                        } else {
                            personalCenterOverlay = PersonalCenterOverlayRequest(PersonalCenterSection.ITEMS, "ACTIVE", false)
                        }
                    },
                    onOpenWorkflowTaskId = onOpenWorkflowTaskById,
                    onOpenWorkflowInstanceId = onOpenWorkflowInstanceById,
                    onOpenContacts = {
                        if (workspaceState.visibleTabs.contains(MobileTab.CONTACTS)) {
                            activeTab = MobileTab.CONTACTS
                            if (contactsState.capabilities == null && !contactsState.loading) {
                                onRefreshContacts()
                            }
                        }
                    },
                    onOpenContactMemberDetail = onOpenContactMemberDetail,
                    onCreateTodo = onCreateTodo,
                    onToggleTodoComplete = onToggleTodoComplete,
                    onDeleteTodo = onDeleteTodo,
                    onMarkNotificationRead = onMarkNotificationRead,
                    onMarkAllRead = onMarkAllNotificationsRead,
                    onPersonalMessageAction = onPersonalMessageAction,
                    onDeletePersonalMessage = onDeletePersonalMessage,
                    onMarkAllPersonalMessagesRead = onMarkAllPersonalMessagesRead,
                    onOpenNotificationRoute = { path -> handleNotificationLink(path) },
                    onOpenUpdateUrl = onOpenUpdateUrl,
                    onDismissUpdateBanner = onDismissUpdateBanner
                )
                MobileTab.WORKFLOW -> WorkflowScreen(
                    workflowState = workflowState,
                    onSelectTab = onSelectWorkflowTab,
                    onToggleArchived = onToggleWorkflowArchived,
                    onLoadMore = onLoadMoreWorkflowItems,
                    onToggleArchiveItem = onToggleArchiveWorkflowItem,
                    onOpenStartProcess = onOpenStartWorkflowProcess,
                    onOpenTask = onOpenWorkflowTask,
                    onOpenInstance = onOpenWorkflowInstance,
                    onBatchApproveTasks = onBatchApproveTasks,
                    onClearBatchSummary = onClearBatchSummary
                )
                MobileTab.APPS -> AppsScreen(
                    entries = workspaceState.publishedAppEntries,
                    pinnedAppPaths = pinnedAppPaths,
                    hasContentAccess = hasContentAccess,
                    hasAiAccess = hasAiAccess,
                    onOpenContentCenter = { kind -> openContentOverlay(kind, null) },
                    onOpenAiAssistant = { openAiOverlay(null, null) },
                    onTogglePinApp = onTogglePinApp,
                    onOpenPublishedPage = onOpenPublishedPage,
                    onOpenRoute = { path -> handleRouteOrQrPayload(path) }
                )
                MobileTab.CONTACTS -> ContactsScreen(
                    state = contactsState,
                    activeTenant = workspaceState.activeTenant,
                    imageUrlResolver = tenantLogoUrlResolver,
                    authHeadersProvider = tenantLogoHeadersProvider,
                    onRefresh = onRefreshContacts,
                    onSelectSection = onSelectContactsSection,
                    onDrillIntoOrg = onDrillIntoContactOrg,
                    onNavigateBreadcrumb = onNavigateContactBreadcrumb,
                    onJumpMyDepartment = onJumpMyDepartment,
                    onSearchMembers = onSearchContactMembers,
                    onToggleMemberFavoritesOnly = onToggleContactMemberFavoritesOnly,
                    onToggleIncludeSubOrgs = onToggleContactIncludeSubOrgs,
                    onLoadMoreMembers = onLoadMoreContactMembers,
                    onOpenMemberDetail = onOpenContactMemberDetail,
                    onCloseMemberDetail = onCloseContactMemberDetail,
                    onOpenMyProfile = onOpenMyContactProfile,
                    onCloseMyProfile = onCloseMyContactProfile,
                    onSaveMyProfile = onSaveMyContactProfile,
                    onSearchExternal = onSearchExternalContacts,
                    onSelectExternalGroup = onSelectExternalContactGroup,
                    onSelectExternalScope = onSelectExternalContactScope,
                    onToggleExternalFavoritesOnly = onToggleExternalFavoritesOnly,
                    onLoadMoreExternal = onLoadMoreExternalContacts,
                    onSaveExternalContact = onSaveExternalContact,
                    onDeleteExternalContact = onDeleteExternalContact,
                    onToggleFavorite = onToggleContactFavorite,
                    onClearFeedback = onClearContactsFeedback
                )
                MobileTab.PROFILE -> ProfileScreen(
                    serverState = serverState,
                    workspaceState = workspaceState,
                    profile = userProfileState.profile,
                    organization = userProfileState.organization,
                    onlineSessionCount = accountSecurityState.sessions.size,
                    languagePreference = languagePreference,
                    tenantLogoUrlResolver = tenantLogoUrlResolver,
                    tenantLogoHeadersProvider = tenantLogoHeadersProvider,
                    onOpenUserProfile = {
                        showUserProfileOverlay = true
                        onLoadUserProfile()
                    },
                    onOpenMyPermissions = {
                        showMyPermissionsOverlay = true
                        onLoadMyPermissions(null, "", true)
                    },
                    onOpenAccountSecurity = {
                        showAccountSecurityOverlay = true
                        onLoadAccountSecurity(true)
                    },
                    onOpenTenantSwitcher = { showTenantSheet = true },
                    onSwitchRole = onSwitchRole,
                    onOpenSettings = { showSettingsOverlay = true }
                )
            }
        }
    }

    // Start Process / Resubmit Workflow ModalBottomSheet (shared across Workflow list & detail)
    workflowState.startSheet?.let { sheet ->
        StartOrResubmitWorkflowSheet(
            sheet = sheet,
            onDismiss = onCloseStartWorkflowSheet,
            onSelectDefinition = onSelectStartWorkflowDefinition,
            onSubmit = onSubmitStartOrResubmitWorkflow
        )
    }

    // Tenant / Workspace Switcher Modal Sheet with Tenant Icon/Logo + Name + Scope Tag
    if (showTenantSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTenantSheet = false },
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr.switchWorkspaceTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                Text(
                    text = tr.switchWorkspaceSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
                Spacer(Modifier.height(2.dp))
                workspaceState.tenants.forEach { tenant ->
                    val current = tenant.tenantId == workspaceState.activeTenant?.tenantId
                    Surface(
                        onClick = {
                            showTenantSheet = false
                            if (!current) onSwitchTenant(tenant)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.cardShape,
                        color = if (current) sp.selectedColor.copy(alpha = 0.55f) else sp.surfaceContainerColor,
                        border = BorderStroke(
                            width = if (current) 1.2.dp else 1.dp,
                            color = if (current) sp.primaryColor.copy(alpha = 0.5f) else sp.outlineVariantColor
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TenantMarkBadge(
                                tenantType = tenant.tenantType,
                                tenantLogo = tenant.tenantLogo,
                                size = 40.dp,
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
                            if (current) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = tr.currentBadge,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Cross-module colleague contact card (when opened from Home/GlobalSearch/Workflow/Form outside Contacts tab)
    if (activeTab != MobileTab.CONTACTS && hasContactsAccess) {
        ContactMemberDetailModal(
            detail = contactsState.selectedMemberDetail,
            loading = contactsState.detailLoading,
            submitting = contactsState.submitting,
            tenantName = workspaceState.activeTenant?.tenantName,
            allowExport = contactsState.capabilities?.allowExportToDeviceContacts != false,
            imageUrlResolver = tenantLogoUrlResolver,
            authHeadersProvider = tenantLogoHeadersProvider,
            onDismiss = onCloseContactMemberDetail,
            onToggleFavorite = { uid, fav -> onToggleContactFavorite(FavoriteTargetType.MEMBER, uid, fav) }
        )
    }

    // Plain scanned QR/barcode display dialog
    scannedPlainText?.let { value ->
        AlertDialog(
            onDismissRequest = { scannedPlainText = null },
            shape = sp.modalShape,
            title = { Text(tr.scanQrResultTitle) },
            text = {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = sp.onSurfaceColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("SimplePoint Scan", value))
                        Toast.makeText(context, tr.contactsCopiedToast, Toast.LENGTH_SHORT).show()
                        scannedPlainText = null
                    },
                    shape = sp.buttonShape
                ) {
                    Text(tr.scanQrCopyAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { scannedPlainText = null }) { Text(tr.close) }
            }
        )
    }
}

private data class PersonalCenterOverlayRequest(
    val section: PersonalCenterSection,
    val itemsView: String = "ACTIVE",
    val unreadOnly: Boolean = false,
    val notificationId: String? = null,
    val notificationKind: String? = null
)

internal enum class TopBarMoreMenuAction {
    SCAN_QR,
    ATTENDANCE
}

internal fun buildTopBarMoreMenuActions(hasAttendanceAccess: Boolean): List<TopBarMoreMenuAction> =
    buildList {
        add(TopBarMoreMenuAction.SCAN_QR)
        if (hasAttendanceAccess) {
            add(TopBarMoreMenuAction.ATTENDANCE)
        }
    }
