package org.simplepoint.mobile.android

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.android.location.SystemAndroidLocationProvider
import org.simplepoint.mobile.android.platform.CustomTabsOAuthLauncher
import org.simplepoint.mobile.android.theme.AuthenticatedImageLoader
import org.simplepoint.mobile.android.ui.security.DeviceBiometricHelper
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.design.AppearancePreference
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.feature.ai.AiPageContext
import org.simplepoint.mobile.feature.analytics.AnalyticsDateRangePreset
import org.simplepoint.mobile.feature.app.PendingReferenceMappingUiState
import org.simplepoint.mobile.feature.attendance.PunchType
import org.simplepoint.mobile.feature.contacts.ContactOrgNodeView
import org.simplepoint.mobile.feature.contacts.ContactProfileUpdateCommand
import org.simplepoint.mobile.feature.contacts.ContactsTabSection
import org.simplepoint.mobile.feature.contacts.ExternalContactInput
import org.simplepoint.mobile.feature.contacts.ExternalContactScope
import org.simplepoint.mobile.feature.contacts.FavoriteTargetType
import org.simplepoint.mobile.feature.content.ContentAttachmentItem
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.invoice.BudgetBasis
import org.simplepoint.mobile.feature.invoice.CreateManualInvoiceCommand
import org.simplepoint.mobile.feature.invoice.InvoiceAllocationPreviewItem
import org.simplepoint.mobile.feature.invoice.InvoiceFieldSelectionPayload
import org.simplepoint.mobile.feature.invoice.InvoiceWalletScope
import org.simplepoint.mobile.feature.invoice.ShareTargetType
import org.simplepoint.mobile.feature.personal.PersonalItemCreateInput
import org.simplepoint.mobile.feature.personal.PersonalItemView
import org.simplepoint.mobile.feature.personal.PersonalMessageView
import org.simplepoint.mobile.feature.personal.PersonalTodoCreateInput
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import org.simplepoint.mobile.feature.profile.UserProfileUpdateRequest
import org.simplepoint.mobile.feature.security.ExternalIdentityConnectionView
import org.simplepoint.mobile.feature.security.OnlineDeviceSessionView
import org.simplepoint.mobile.feature.workflow.WorkflowInstanceSummary
import org.simplepoint.mobile.feature.workflow.WorkflowListTab
import org.simplepoint.mobile.feature.workflow.WorkflowStartOption
import org.simplepoint.mobile.feature.workflow.WorkflowTaskSummary
import org.simplepoint.mobile.feature.workspace.CurrentRole
import org.simplepoint.mobile.feature.workspace.CurrentTenant
import org.simplepoint.mobile.form.ApplicationFormRecordView
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.FormAttachmentItem
import org.simplepoint.mobile.form.FormComponentDefinition
import org.simplepoint.mobile.form.FormRecordState
import org.simplepoint.mobile.form.FormReferenceOption
import org.simplepoint.mobile.form.FormWorkflowDefinitionSummary
import org.simplepoint.mobile.form.IdentityDirectoryKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Non-composable stable callback holder for {@code MainShellScreen}, preventing Compose compiler
 * lambda-memoization bytecode bloat in {@code MainActivity} while always reading live workspace,
 * discovery, and locale state on invocation.
 */
internal class MainShellBindings(
    private val activity: FragmentActivity,
    private val runtime: SimplePointMobileRuntime,
    private val locationProvider: SystemAndroidLocationProvider,
    private val primaryToolbarColor: () -> Int,
    private val biometricTitleProvider: () -> String,
    private val biometricSubtitleProvider: () -> String,
    private val onOpenServerManagerInternal: () -> Unit,
    private val onClearLockAndManagerOnLogout: () -> Unit,
    private val onOpenDownloadedAttachment: (FormAttachmentItem, ByteArray) -> Unit,
    private val onRunWithLocationPermission: (() -> Unit) -> Unit
) {
    private val scope get() = activity.lifecycleScope
    private val activeLocale get() = runtime.activeLocale.value

    private fun showToast(message: String) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
    }

    private fun showErrorToast(
        throwable: Throwable?,
        context: MobileErrorContext = MobileErrorContext.GENERAL
    ) {
        showToast(runtime.formatError(throwable, context))
    }

    private fun launchScoped(block: suspend (MobileDiscoveryDocument, TenantWorkspaceContext) -> Unit) {
        val d = runtime.serverProfiles.state.value.activeDiscovery ?: return
        val c = runtime.workspace.state.value.workspaceContext ?: return
        scope.launch { block(d, c) }
    }

    private fun launchWithDiscovery(block: suspend (MobileDiscoveryDocument, TenantWorkspaceContext?) -> Unit) {
        val d = runtime.serverProfiles.state.value.activeDiscovery ?: return
        val c = runtime.workspace.state.value.workspaceContext
        scope.launch { block(d, c) }
    }

    val tenantLogoUrlResolver: (String) -> String? = { rawLogo ->
        val discovery = runtime.serverProfiles.state.value.activeDiscovery
        if (discovery == null) null
        else runtime.api.resolveAuthenticatedImageUrl(discovery, rawLogo, requestedWidth = 128)
    }

    val tenantLogoHeadersProvider: suspend () -> Map<String, String> = {
        val discovery = runtime.serverProfiles.state.value.activeDiscovery
        if (discovery == null) emptyMap()
        else runCatching {
            runtime.api.authenticatedImageHeaders(discovery, runtime.workspace.state.value.workspaceContext, forceRefresh = false)
        }.getOrDefault(emptyMap())
    }

    val tenantLogoRefreshHeadersProvider: suspend () -> Map<String, String> = {
        val discovery = runtime.serverProfiles.state.value.activeDiscovery
        if (discovery == null) emptyMap()
        else runCatching {
            runtime.api.authenticatedImageHeaders(discovery, runtime.workspace.state.value.workspaceContext, forceRefresh = true)
        }.getOrDefault(emptyMap())
    }

    val onSelectLanguage: (String) -> Unit = { code ->
        scope.launch { runtime.setLanguagePreference(code, Locale.getDefault().toLanguageTag()) }
    }
    val onSwitchTenant: (CurrentTenant) -> Unit = { tenant ->
        AuthenticatedImageLoader.clearAll()
        scope.launch { runtime.switchTenant(tenant) }
    }
    val onSwitchRole: (CurrentRole) -> Unit = { role -> scope.launch { runtime.switchRole(role) } }
    val onRefreshWorkspace: () -> Unit = { scope.launch { runtime.refreshActiveWorkspaceData() } }
    val onSwitchPortal: (String) -> Unit = { portalId ->
        launchScoped { d, c ->
            runtime.portal.switchPortal(d, c, portalId)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.LOAD) }
        }
    }
    val onOpenPortalView: (String) -> Unit = { portalId ->
        launchScoped { d, c ->
            runtime.portal.loadPortalView(d, c, portalId)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.LOAD) }
        }
    }
    val onSavePortalMobileOverlay: (String, List<String>, List<String>) -> Unit = { portalId, hiddenIds, orderIds ->
        launchScoped { d, c ->
            runtime.portal.saveMobileOverlay(d, c, portalId, hiddenIds, orderIds)
                .onSuccess { showToast("个人门户布局已保存") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onResetPortalOverlay: (String) -> Unit = { portalId ->
        launchScoped { d, c ->
            runtime.portal.resetOverlay(d, c, portalId)
                .onSuccess { showToast("已恢复默认门户布局") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onMarkNotificationRead: (String) -> Unit = { id -> launchScoped { d, c -> runtime.personal.markNotificationRead(d, c, id) } }
    val onMarkAllNotificationsRead: () -> Unit = { launchScoped { d, c -> runtime.personal.markAllNotificationsRead(d, c) } }

    // Workflow
    val onSelectWorkflowTab: (WorkflowListTab, String?) -> Unit = { tab, kw ->
        launchScoped { d, c -> runtime.workflow.loadTab(d, c, tab = tab, keyword = kw) }
    }
    val onToggleWorkflowArchived: (Boolean) -> Unit = { archived ->
        launchScoped { d, c ->
            val st = runtime.workflow.state.value
            runtime.workflow.loadTab(d, c, tab = st.activeTab, keyword = st.keyword, page = 0, archived = archived)
        }
    }
    val onLoadMoreWorkflowItems: () -> Unit = { launchScoped { d, c -> runtime.workflow.loadMore(d, c) } }
    val onToggleArchiveWorkflowItem: (String) -> Unit = { itemId ->
        val wasArchived = runtime.workflow.state.value.archivedFilter
        launchScoped { d, c ->
            runtime.workflow.toggleArchiveItems(d, c, listOf(itemId), wasArchived)
                .onSuccess { showToast(if (wasArchived) "已取消归档" else "已归档") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onOpenStartWorkflowProcess: () -> Unit = { launchScoped { d, c -> runtime.workflow.openStartProcessSheet(d, c) } }
    val onSelectStartWorkflowDefinition: (WorkflowStartOption) -> Unit = { opt ->
        launchScoped { d, c -> runtime.workflow.selectStartProcessDefinition(d, c, opt) }
    }
    val onSubmitStartOrResubmitWorkflow: (String, String?, Map<String, JsonElement>) -> Unit = { title, bKey, vars ->
        val cc = runtime.workflow.state.value.startSheet?.initialCcUserIds.orEmpty()
        launchScoped { d, c ->
            runtime.workflow.submitStartOrResubmitProcess(d, c, title, bKey, vars, cc)
                .onSuccess {
                    showToast("流程已提交发起")
                    runtime.personal.refresh(d, c)
                }
        }
    }
    val onOpenWorkflowTask: (WorkflowTaskSummary) -> Unit = { task ->
        launchScoped { d, c -> runtime.workflow.openTaskDetail(d, c, task, activeLocale) }
    }
    val onOpenWorkflowInstance: (WorkflowInstanceSummary) -> Unit = { inst ->
        launchScoped { d, c -> runtime.workflow.openInstanceDetail(d, c, inst, activeLocale) }
    }
    val onClaimTask: (String) -> Unit = { taskId ->
        launchScoped { d, c ->
            if (runtime.workflow.claimTask(d, c, taskId).isSuccess) {
                runtime.workflow.closeDetail()
                runtime.workflow.loadTab(d, c)
                runtime.personal.refresh(d, c)
            }
        }
    }
    val onApproveTask: (String, String?, Map<String, JsonElement>) -> Unit = { taskId, comment, vars ->
        launchScoped { d, c ->
            if (runtime.workflow.completeTask(d, c, taskId, comment, vars).isSuccess) {
                runtime.workflow.closeDetail()
                runtime.workflow.loadTab(d, c)
                runtime.personal.refresh(d, c)
            }
        }
    }
    val onRejectTask: (String, String) -> Unit = { taskId, reason ->
        launchScoped { d, c ->
            if (runtime.workflow.rejectTask(d, c, taskId, reason).isSuccess) {
                runtime.workflow.closeDetail()
                runtime.workflow.loadTab(d, c)
                runtime.personal.refresh(d, c)
            }
        }
    }
    val onWithdrawInstance: (String, String) -> Unit = { id, reason ->
        launchScoped { d, c ->
            if (runtime.workflow.withdrawInstance(d, c, id, reason).isSuccess) {
                runtime.workflow.closeDetail()
                runtime.workflow.loadTab(d, c)
                runtime.personal.refresh(d, c)
            }
        }
    }
    val onCancelWorkflowInstance: (String, String) -> Unit = { id, reason ->
        launchScoped { d, c ->
            if (runtime.workflow.cancelInstance(d, c, id, reason).isSuccess) {
                runtime.workflow.closeDetail()
                runtime.workflow.loadTab(d, c)
                runtime.personal.refresh(d, c)
            }
        }
    }
    val onOpenResubmitWorkflowInstance: (String) -> Unit = { id ->
        launchScoped { d, c -> runtime.workflow.openResubmitProcessSheet(d, c, id) }
    }
    val onSelectWorkflowDiagramNode: (String, Boolean, Int) -> Unit = { nodeId, activeOnly, page ->
        launchScoped { d, c -> runtime.workflow.selectDiagramNode(d, c, nodeId, activeOnly, page) }
    }
    val onNavigateLinkedWorkflowInstance: (String) -> Unit = { id ->
        launchScoped { d, c -> runtime.workflow.navigateLinkedInstance(d, c, id, activeLocale) }
    }
    val onNavigateBackLinkedWorkflowInstance: () -> Unit = {
        launchScoped { d, c -> runtime.workflow.navigateBackLinkedInstance(d, c, activeLocale) }
    }
    val onOpenWorkflowReferenceDrillThrough: (ApplicationFormRuntimeView, String, String) -> Unit = { desc, relId, recId ->
        launchScoped { d, c ->
            runtime.appRuntime.openReferenceDetailFromDescriptor(d, c, desc, relId, recId, activeLocale)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.LOAD) }
        }
    }
    val onRetryRecordSubmission: (String) -> Unit = { subId ->
        launchScoped { d, c ->
            runtime.appRuntime.retryRecordSubmission(d, c, subId)
                .onSuccess { showToast("已重新提交审批") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onBatchApproveTasks: (List<String>, String?) -> Unit = { ids, comment ->
        launchScoped { d, c -> runtime.workflow.batchApproveTasks(d, c, ids, comment) }
    }
    val onOpenWorkflowTaskById: (String) -> Unit = { id ->
        launchScoped { d, c -> runtime.workflow.openTaskById(d, c, id, activeLocale) }
    }
    val onOpenWorkflowInstanceById: (String) -> Unit = { id ->
        launchScoped { d, c -> runtime.workflow.openInstanceById(d, c, id, activeLocale) }
    }

    // Personal Workbench
    val onLoadPersonalItems: (String, String, Boolean) -> Unit = { view, kw, reset ->
        launchScoped { d, c -> runtime.personal.loadPersonalItems(d, c, view, kw, reset) }
    }
    val onCreatePersonalItem: (PersonalItemCreateInput) -> Unit = { input ->
        launchScoped { d, c ->
            runtime.personal.createPersonalItem(d, c, input)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onPersonalItemAction: (PersonalItemView, String) -> Unit = { item, action ->
        launchScoped { d, c ->
            runtime.personal.performItemAction(d, c, item.id, item.version, action)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onLoadPersonalTodos: (String?, String, Boolean) -> Unit = { st, kw, reset ->
        launchScoped { d, c -> runtime.personal.loadPersonalTodos(d, c, st, kw, reset) }
    }
    val onLoadNotificationsPage: (Boolean, Boolean) -> Unit = { unreadOnly, reset ->
        launchScoped { d, c -> runtime.personal.loadNotificationsPage(d, c, unreadOnly, reset) }
    }
    val onLoadPersonalMessages: (String, String, Boolean) -> Unit = { view, kw, reset ->
        launchScoped { d, c -> runtime.personal.loadPersonalMessages(d, c, view, kw, reset) }
    }
    val onPersonalMessageAction: (PersonalMessageView, String) -> Unit = { msg, action ->
        launchScoped { d, c ->
            runtime.personal.performPersonalMessageAction(d, c, msg.id, msg.version, action)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onDeletePersonalMessage: (PersonalMessageView) -> Unit = { msg ->
        launchScoped { d, c ->
            runtime.personal.deletePersonalMessage(d, c, msg.id, msg.version)
                .onSuccess { showToast("消息已移入回收站") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.DELETE) }
        }
    }
    val onMarkAllPersonalMessagesRead: () -> Unit = {
        launchScoped { d, c -> runtime.personal.markAllPersonalMessagesRead(d, c) }
    }
    val onLoadNotificationDetail: (String, (org.simplepoint.mobile.feature.personal.NotificationInboxItem) -> Unit) -> Unit = { id, cb ->
        launchScoped { d, c ->
            runtime.personal.loadNotificationDetail(d, c, id)
                .onSuccess(cb)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.LOAD) }
        }
    }
    val onLoadPersonalMessageDetail: (String, (PersonalMessageView) -> Unit) -> Unit = { id, cb ->
        launchScoped { d, c ->
            runtime.personal.loadPersonalMessageDetail(d, c, id)
                .onSuccess(cb)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.LOAD) }
        }
    }
    val onCreateTodo: (PersonalTodoCreateInput) -> Unit = { input ->
        launchScoped { d, c ->
            runtime.personal.createTodo(d, c, input).onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onToggleTodoComplete: (PersonalTodoView) -> Unit = { todo ->
        val act = if (todo.status.equals("DONE", ignoreCase = true)) "REOPEN" else "COMPLETE"
        launchScoped { d, c ->
            runtime.personal.performTodoAction(d, c, todo.id, todo.version, act)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onDeleteTodo: (PersonalTodoView) -> Unit = { todo ->
        launchScoped { d, c ->
            runtime.personal.deleteTodo(d, c, todo.id, todo.version)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.DELETE) }
        }
    }

    // Analytics & Attendance
    val onSelectAnalyticsDashboard: (String) -> Unit = { id -> launchScoped { d, c -> runtime.analytics.evaluateDashboard(d, c, id) } }
    val onSelectAnalyticsDateRange: (AnalyticsDateRangePreset) -> Unit = { range -> launchScoped { d, c -> runtime.analytics.selectDateRange(d, c, range) } }
    val onRefreshAnalytics: () -> Unit = { launchScoped { d, c -> runtime.analytics.loadDashboards(d, c) } }
    val onRefreshAttendance: (Boolean) -> Unit = { silent -> launchScoped { d, c -> runtime.attendance.loadToday(d, c, silent = silent) } }
    val onAutoRefreshAttendanceLocation: () -> Unit = {
        if (locationProvider.hasLocationPermission()) {
            scope.launch {
                runtime.attendance.setLocating(true)
                val fixResult = locationProvider.captureSingleFix()
                val wifi = locationProvider.readCurrentWifiEvidence()
                fixResult.onSuccess { fix ->
                    runtime.attendance.updateLiveEvidence(fix, wifi, preservePreviousFixOnNull = false)
                }.onFailure { ex ->
                    runtime.attendance.updateLiveEvidence(null, wifi, preservePreviousFixOnNull = true)
                    if (runtime.attendance.state.value.latestFix == null && wifi == null) {
                        runtime.attendance.setLocating(false, runtime.formatError(ex, MobileErrorContext.LOCATION))
                    }
                }
            }
        }
    }
    val onRequestAttendanceLocation: () -> Unit = {
        onRunWithLocationPermission {
            scope.launch {
                runtime.attendance.setLocating(true, clearError = true)
                val fixResult = locationProvider.captureSingleFix()
                val wifi = locationProvider.readCurrentWifiEvidence()
                fixResult.onSuccess { fix ->
                    runtime.attendance.updateLiveEvidence(fix, wifi, preservePreviousFixOnNull = false)
                }.onFailure { ex ->
                    runtime.attendance.updateLiveEvidence(null, wifi, preservePreviousFixOnNull = true)
                    runtime.attendance.setLocating(false, runtime.formatError(ex, MobileErrorContext.LOCATION))
                }
            }
        }
    }
    val onSubmitAttendancePunch: (PunchType, Boolean, String?, String?) -> Unit = { type, fw, reason, photoId ->
        launchScoped { d, c ->
            runtime.attendance.submitPunch(
                discovery = d,
                workspace = c,
                punchType = type,
                fieldWork = fw,
                fieldWorkReason = reason,
                photoAttachmentId = photoId
            )
        }
    }
    val onLoadMonthlyAttendance: () -> Unit = { launchScoped { d, c -> runtime.attendance.loadMonthly(d, c) } }

    // Contacts
    val onRefreshContacts: () -> Unit = { launchScoped { d, c -> runtime.contacts.loadInitial(d, c) } }
    val onSelectContactsSection: (ContactsTabSection) -> Unit = { sec -> launchScoped { d, c -> runtime.contacts.selectSection(d, c, sec) } }
    val onDrillIntoContactOrg: (ContactOrgNodeView) -> Unit = { org -> launchScoped { d, c -> runtime.contacts.drillIntoOrg(d, c, org) } }
    val onNavigateContactBreadcrumb: (Int) -> Unit = { idx -> launchScoped { d, c -> runtime.contacts.navigateBreadcrumb(d, c, idx) } }
    val onJumpMyDepartment: () -> Unit = { launchScoped { d, c -> runtime.contacts.jumpToMyDepartment(d, c) } }
    val onSearchContactMembers: (String) -> Unit = { kw -> launchScoped { d, c -> runtime.contacts.searchMembers(d, c, kw) } }
    val onToggleContactMemberFavoritesOnly: () -> Unit = { launchScoped { d, c -> runtime.contacts.toggleMemberFavoritesOnly(d, c) } }
    val onToggleContactIncludeSubOrgs: () -> Unit = { launchScoped { d, c -> runtime.contacts.toggleIncludeSubOrgs(d, c) } }
    val onLoadMoreContactMembers: () -> Unit = { launchScoped { d, c -> runtime.contacts.loadMoreMembers(d, c) } }
    val onOpenContactMemberDetail: (String) -> Unit = { uid -> launchScoped { d, c -> runtime.contacts.openMemberDetail(d, c, uid) } }
    val onOpenMyContactProfile: () -> Unit = { launchScoped { d, c -> runtime.contacts.loadMyProfile(d, c) } }
    val onSaveMyContactProfile: (ContactProfileUpdateCommand) -> Unit = { cmd -> launchScoped { d, c -> runtime.contacts.updateMyProfile(d, c, cmd) } }
    val onSearchExternalContacts: (String) -> Unit = { kw -> launchScoped { d, c -> runtime.contacts.searchExternal(d, c, kw) } }
    val onSelectExternalContactGroup: (String?) -> Unit = { grp -> launchScoped { d, c -> runtime.contacts.selectExternalGroup(d, c, grp) } }
    val onSelectExternalContactScope: (ExternalContactScope?) -> Unit = { sc -> launchScoped { d, c -> runtime.contacts.selectExternalScope(d, c, sc) } }
    val onToggleExternalFavoritesOnly: () -> Unit = { launchScoped { d, c -> runtime.contacts.toggleExternalFavoritesOnly(d, c) } }
    val onLoadMoreExternalContacts: () -> Unit = { launchScoped { d, c -> runtime.contacts.loadMoreExternal(d, c) } }
    val onSaveExternalContact: (String?, ExternalContactInput) -> Unit = { id, input -> launchScoped { d, c -> runtime.contacts.saveExternalContact(d, c, id, input) } }
    val onDeleteExternalContact: (String) -> Unit = { id -> launchScoped { d, c -> runtime.contacts.deleteExternalContact(d, c, id) } }
    val onToggleContactFavorite: (FavoriteTargetType, String, Boolean) -> Unit = { type, id, cur -> launchScoped { d, c -> runtime.contacts.toggleFavorite(d, c, type, id, cur) } }
    val onOpenColleagueByName: (String) -> Unit = { name ->
        launchScoped { d, c ->
            if (!runtime.contacts.openMemberByName(d, c, name)) showToast("通讯录中未找到：$name")
        }
    }

    // Invoice Management & field.invoice@1
    val onRefreshInvoiceWallet: () -> Unit = {
        launchScoped { d, c -> runtime.invoice.refreshWalletAndSummary(d, c) }
    }
    val onSelectInvoiceScopeAndSearch: (InvoiceWalletScope, String) -> Unit = { scopeFilter, kw ->
        launchScoped { d, c -> runtime.invoice.loadWallet(d, c, scope = scopeFilter, keyword = kw, page = 0, append = false) }
    }
    val onLoadMoreInvoiceWallet: () -> Unit = {
        launchScoped { d, c -> runtime.invoice.loadMoreWallet(d, c) }
    }
    val onCreateManualInvoice: (CreateManualInvoiceCommand, () -> Unit) -> Unit = { cmd, onDone ->
        launchScoped { d, c ->
            runtime.invoice.createManualInvoice(d, c, cmd)
                .onSuccess {
                    showToast("发票已录入票夹")
                    onDone()
                }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onVerifyInvoice: (String) -> Unit = { invoiceId ->
        launchScoped { d, c ->
            runtime.invoice.verifyInvoice(d, c, invoiceId)
                .onSuccess { res -> showToast(res.message?.takeIf { it.isNotBlank() } ?: "验真完成") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.VERIFY) }
        }
    }
    val onOpenInvoiceShares: (String) -> Unit = { invoiceId ->
        launchScoped { d, c -> runtime.invoice.loadShares(d, c, invoiceId) }
    }
    val onCreateInvoiceShare: (String, ShareTargetType, String?, String?, Double?) -> Unit = { invId, type, tid, tname, maxGross ->
        launchScoped { d, c ->
            runtime.invoice.shareInvoice(d, c, invId, type, tid, tname, maxGross)
                .onSuccess { showToast("已分享发票") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SHARE) }
        }
    }
    val onRevokeInvoiceShare: (String, String) -> Unit = { invId, grantId ->
        launchScoped { d, c ->
            runtime.invoice.revokeShare(d, c, invId, grantId)
                .onSuccess { showToast("已撤回共享") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SHARE) }
        }
    }
    val onOpenInvoiceTrace: (String) -> Unit = { invoiceId ->
        launchScoped { d, c -> runtime.invoice.loadTraceability(d, c, invoiceId) }
    }
    val onPreviewInvoiceSplit: (List<InvoiceAllocationPreviewItem>, BudgetBasis?, String?) -> Unit = { items, basis, reqVer ->
        launchScoped { d, c -> runtime.invoice.previewSplit(d, c, items, basis, reqVer) }
    }
    val onApplyInvoiceSelection: (String, InvoiceFieldSelectionPayload?, FormComponentDefinition?, String?, Int?) -> Unit =
        { fieldId, payload, comp, detailId, rowIdx ->
            runtime.appRuntime.applyInvoiceFieldSelection(
                workspace = runtime.workspace.state.value.workspaceContext,
                fieldId = fieldId,
                payload = payload,
                component = comp,
                detailId = detailId,
                detailRowIndex = rowIdx,
                locale = activeLocale
            )
        }

    // App Form Runtime
    val onOpenPublishedPage: (String, String) -> Unit = { appId, pageId -> launchScoped { d, c -> runtime.appRuntime.openPage(d, c, appId, pageId) } }
    val onOpenPublishedPageRecord: (String?, String, String?) -> Unit = { rawAppId, pageId, recordId ->
        val resolvedAppId = rawAppId?.takeIf { it.isNotBlank() }
            ?: runtime.workspace.state.value.publishedAppEntries
                .mapNotNull { it.parseAppAndPageIds() }
                .firstOrNull { (_, pid) -> pid == pageId }
                ?.first
        if (resolvedAppId != null) {
            launchScoped { d, c ->
                runtime.appRuntime.openPage(d, c, resolvedAppId, pageId)
                if (!recordId.isNullOrBlank()) {
                    runtime.appRuntime.openRecord(d, c, recordId, readOnly = true, locale = activeLocale)
                }
            }
        } else {
            showToast("当前工作空间未找到该应用页面")
        }
    }
    val onRefreshPublishedRecords: () -> Unit = { launchScoped { d, c -> runtime.appRuntime.loadRecords(d, c) } }
    val onSearchPublishedRecords: (String) -> Unit = { kw -> launchScoped { d, c -> runtime.appRuntime.loadRecords(d, c, page = 0, keyword = kw) } }
    val onLoadMorePublishedRecords: () -> Unit = { launchScoped { d, c -> runtime.appRuntime.loadMoreRecords(d, c) } }
    val onCreatePublishedRecord: () -> Unit = {
        val ctx = runtime.workspace.state.value.workspaceContext
        if (ctx != null) {
            runtime.appRuntime.openNewRecord(
                workspace = ctx,
                locale = activeLocale,
                currentUserDisplayName = runtime.workspace.state.value.user?.displayName
            )
            launchScoped { d, c -> runtime.appRuntime.hydrateEditorIfNeeded(d, c, locale = activeLocale) }
        }
    }
    val onOpenPublishedRecord: (ApplicationFormRecordView, Boolean) -> Unit = { rec, ro ->
        launchScoped { d, c -> runtime.appRuntime.openRecord(d, c, rec.id, ro, activeLocale) }
    }
    val onDeletePublishedRecord: (ApplicationFormRecordView) -> Unit = { rec ->
        launchScoped { d, c ->
            runtime.appRuntime.deleteRecord(d, c, rec).onFailure { ex -> showErrorToast(ex, MobileErrorContext.DELETE) }
        }
    }
    val onStartApprovalForRecord: (ApplicationFormRecordView) -> Unit = { rec -> launchScoped { d, c -> runtime.appRuntime.openWorkflowSubmission(d, c, rec) } }
    val onSelectWorkflowDefinition: (FormWorkflowDefinitionSummary) -> Unit = { def -> launchScoped { d, c -> runtime.appRuntime.selectWorkflowSubmissionDefinition(d, c, def) } }
    val onSubmitWorkflowApproval: () -> Unit = { launchScoped { d, c -> runtime.appRuntime.submitWorkflowApproval(d, c) } }
    val onSwitchEditorToEditMode: () -> Unit = {
        val recId = runtime.appRuntime.state.value.editor?.recordId
        if (recId != null) {
            launchScoped { d, c -> runtime.appRuntime.openRecord(d, c, recId, readOnly = false, locale = activeLocale) }
        }
    }
    val onUpdatePublishedField: (String, JsonElement?, String?) -> Unit = { fid, v, lbl ->
        runtime.appRuntime.updateFieldValue(runtime.workspace.state.value.workspaceContext, fid, v, lbl, activeLocale)
        if (runtime.appRuntime.state.value.editor?.recordId == null) {
            launchScoped { d, c -> runtime.appRuntime.refreshContextualAutoSelect(d, c, fid, activeLocale) }
        }
    }
    val onUpsertDetailRow: (String, Int?, Map<String, JsonElement?>) -> Unit = { did, idx, row ->
        runtime.appRuntime.upsertDetailRow(runtime.workspace.state.value.workspaceContext, did, idx, row, activeLocale)
    }
    val onRemoveDetailRow: (String, Int) -> Unit = { did, idx ->
        runtime.appRuntime.removeDetailRow(runtime.workspace.state.value.workspaceContext, did, idx, activeLocale)
    }
    val onSearchReferences: (String, String, String, String?, Int?) -> Unit = { relId, fid, kw, did, rIdx ->
        launchScoped { d, c -> runtime.appRuntime.searchReferences(d, c, relId, fid, kw, did, rIdx) }
    }
    val onLoadMoreReferences: () -> Unit = {
        launchScoped { d, c -> runtime.appRuntime.loadMoreReferences(d, c) }
    }
    val onSelectReferenceOption: (String, String, FormReferenceOption?, String?, Int?) -> Unit = { relId, fid, opt, did, rIdx ->
        launchScoped { d, c -> runtime.appRuntime.selectReferenceOption(d, c, relId, fid, opt, did, rIdx, activeLocale) }
    }
    val onRefreshReferenceMapping: (String, String, String?, String?, String?, Int?) -> Unit = { relId, fid, tid, lbl, did, rIdx ->
        launchScoped { d, c -> runtime.appRuntime.observeReferenceMapping(d, c, relId, fid, tid, lbl, did, rIdx, activeLocale) }
    }
    val onConfirmReferenceMapping: (PendingReferenceMappingUiState, Set<String>) -> Unit = { pending, ids ->
        launchScoped { d, c -> runtime.appRuntime.confirmPendingReferenceMapping(d, c, pending, ids, activeLocale) }
    }
    val onOpenReferenceDetail: (String, String) -> Unit = { relId, recId ->
        launchScoped { d, c ->
            runtime.appRuntime.openReferenceDetail(d, c, relId, recId, activeLocale)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.LOAD) }
        }
    }
    val onSearchIdentityDirectory: (IdentityDirectoryKind, String, String, Boolean, String?, Boolean, String?, Int?, String?, List<Pair<String, String>>) -> Unit =
        { kind, fid, kw, multi, dir, exAdmin, did, rIdx, pOrg, crumb ->
            launchScoped { d, c -> runtime.appRuntime.searchIdentityDirectory(d, c, kind, fid, kw, multi, dir, exAdmin, did, rIdx, pOrg, crumb) }
        }
    val onDownloadOpenAttachment: (FormAttachmentItem) -> Unit = { item ->
        launchScoped { d, c ->
            runtime.appRuntime.downloadAttachment(d, c, item.id)
                .onSuccess { bytes -> onOpenDownloadedAttachment(item, bytes) }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.DOWNLOAD) }
        }
    }
    val onCaptureLocationForField: (String) -> Unit = { fieldId ->
        onRunWithLocationPermission {
            scope.launch {
                locationProvider.captureSingleFix().onSuccess { fix ->
                    val label = fix.poiName ?: fix.address ?: String.format(
                        Locale.US, "%.5f, %.5f (%s)", fix.latitude, fix.longitude, fix.coordinateSystem.name
                    )
                    runtime.appRuntime.updateFieldValue(
                        workspace = runtime.workspace.state.value.workspaceContext,
                        fieldId = fieldId,
                        value = GeoCoordinateMath.toFieldLocationJson(fix),
                        displayLabel = label,
                        locale = activeLocale
                    )
                }
            }
        }
    }
    val onOpenScene: (String) -> Unit = { sceneId -> runtime.appRuntime.openScene(sceneId, activeLocale) }
    val onApplyTopScene: () -> Unit = { runtime.appRuntime.applyTopScene(activeLocale) }
    val onDismissTopScene: () -> Unit = { runtime.appRuntime.dismissTopScene(runtime.workspace.state.value.workspaceContext, activeLocale) }
    val onResetForm: () -> Unit = { runtime.appRuntime.resetEditorValues(runtime.workspace.state.value.workspaceContext, activeLocale) }
    val onSelectRelatedTab: (String, Boolean) -> Unit = { key, drill -> launchScoped { d, c -> runtime.appRuntime.loadRelatedTabRecords(d, c, key, drill) } }
    val onLoadMoreRelatedTab: (String, Boolean) -> Unit = { key, drill -> launchScoped { d, c -> runtime.appRuntime.loadMoreRelatedTabRecords(d, c, key, drill) } }
    val onOpenRelatedRecord: (ApplicationFormRuntimeView, ApplicationFormRecordView) -> Unit = { desc, rec ->
        launchScoped { d, c ->
            runtime.appRuntime.openRelatedRecordDetail(d, c, desc, rec, activeLocale)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.LOAD) }
        }
    }
    val onPreviewCalculation: () -> Unit = { launchScoped { d, c -> runtime.appRuntime.previewCalculations(d, c, activeLocale) } }
    val onSavePublishedDraft: () -> Unit = { launchScoped { d, c -> runtime.appRuntime.saveOrSubmit(d, c, FormRecordState.DRAFT, activeLocale) } }
    val onSubmitPublishedRecord: () -> Unit = { launchScoped { d, c -> runtime.appRuntime.saveOrSubmit(d, c, FormRecordState.SUBMITTED, activeLocale) } }
    val onUploadSignature: (String, ByteArray, (FormAttachmentItem) -> Unit) -> Unit = { fid, bytes, cb ->
        launchScoped { d, c ->
            val name = "signature_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
            runtime.appRuntime.uploadAttachment(d, c, fid, name, "image/png", bytes)
                .onSuccess(cb)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.UPLOAD) }
        }
    }

    // Settings, Security, Profile & Global Search
    val onUpdateAppearance: (AppearancePreference) -> Unit = { updated ->
        scope.launch { runtime.workspace.updateAppearance(runtime.serverProfiles.state.value.activeDiscovery, updated) }
    }
    val onOpenServerManager: () -> Unit = onOpenServerManagerInternal
    val onSwitchServer: (String) -> Unit = { sid ->
        AuthenticatedImageLoader.clearAll()
        scope.launch { runtime.switchServer(sid) }
    }
    val onUnregisterDevice: (String) -> Unit = { did ->
        launchWithDiscovery { d, _ ->
            runtime.personal.unregisterPushDevice(d, did)
            if (did == runtime.mobileDeviceId()) {
                runtime.personal.setDeviceRegistrationStatus(
                    org.simplepoint.mobile.core.push.PushDeviceRegistrationStatus(
                        mode = org.simplepoint.mobile.core.push.PushRegistrationMode.UNREGISTERED,
                        deviceId = did,
                        detailMessage = "已手动解绑，点击重新同步可再次绑定推送通道"
                    )
                )
            }
        }
    }
    val onLogout: () -> Unit = {
        AuthenticatedImageLoader.clearAll()
        scope.launch {
            runtime.logoutCurrentServer()
            onClearLockAndManagerOnLogout()
        }
    }
    val onRunGlobalSearch: (String) -> Unit = { q -> scope.launch { runtime.runGlobalSearch(q) } }
    val onToggleBiometricLock: (Boolean) -> Unit = { enabled ->
        if (enabled) {
            runtime.appLock.suppressNextBackgroundLock(SystemClock.elapsedRealtime(), 60_000L)
            DeviceBiometricHelper.authenticate(
                activity = activity,
                title = biometricTitleProvider(),
                subtitle = biometricSubtitleProvider(),
                onSuccess = { runtime.setBiometricLockEnabled(true) },
                onError = ::showToast
            )
        } else {
            runtime.setBiometricLockEnabled(false)
        }
    }
    val onOpenUpdateUrl: (String) -> Unit = { url ->
        val resolved = runtime.resolveDownloadUrl(url)
        runtime.appLock.suppressNextBackgroundLock(SystemClock.elapsedRealtime())
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(resolved))) }
    }
    val onCheckForAppUpdate: () -> Unit = {
        scope.launch { runtime.checkForAppUpdate(manual = true) }
    }
    val onScanQrLogin: (String) -> Unit = { ticket ->
        launchWithDiscovery { d, _ ->
            runtime.accountSecurity.scanQrLogin(d, ticket).onFailure { ex ->
                showErrorToast(ex, MobileErrorContext.QR_SCAN)
            }
        }
    }
    val onLoadUserProfile: () -> Unit = {
        scope.launch {
            runtime.loadCurrentUserProfile(includeOrganization = true)
            runtime.serverProfiles.state.value.activeDiscovery?.let { d ->
                runCatching { runtime.userProfile.loadEmailVerificationStatus(d) }
            }
        }
    }
    val onSaveUserProfile: (UserProfileUpdateRequest) -> Unit = { req -> scope.launch { runtime.updateCurrentUserProfile(req) } }
    val onChangeUserPassword: (String, String, String) -> Unit = { cur, next, conf ->
        launchWithDiscovery { d, c -> runtime.userProfile.changePassword(d, c, cur, next, conf) }
    }
    val onSendEmailVerificationCode: () -> Unit = {
        launchWithDiscovery { d, _ -> runtime.userProfile.sendEmailVerificationCode(d) }
    }
    val onConfirmEmailVerificationCode: (String) -> Unit = { code ->
        launchWithDiscovery { d, _ -> runtime.userProfile.confirmEmailVerificationCode(d, code) }
    }
    val onLoadMyPermissions: (String?, String, Boolean) -> Unit = { rid, kw, reset ->
        launchScoped { d, c -> runtime.userProfile.loadAccessResources(d, c, rid, kw, reset) }
    }
    val onOpenPermissionPageDetail: (String) -> Unit = { code -> launchScoped { d, c -> runtime.userProfile.openPageAccessDetail(d, c, code) } }
    val onLoadAccountSecurity: (Boolean) -> Unit = { silent ->
        launchWithDiscovery { d, c ->
            runtime.accountSecurity.loadAll(d, silent = silent)
            runCatching { runtime.userProfile.loadProfile(d, c) }
        }
    }
    val onRevokeSession: (OnlineDeviceSessionView) -> Unit = { session ->
        launchWithDiscovery { d, _ ->
            runtime.accountSecurity.revokeSession(d, session.id)
                .onSuccess { wasCurrent -> if (wasCurrent) runtime.logoutCurrentServer() }
        }
    }
    val onRevokeOtherSessions: () -> Unit = { launchWithDiscovery { d, _ -> runtime.accountSecurity.revokeOtherSessions(d) } }
    val onLinkExternalIdentity: (ExternalIdentityConnectionView) -> Unit = { provider ->
        launchWithDiscovery { d, _ ->
            runtime.accountSecurity.requestExternalLinkUrl(d, provider.registrationId).onSuccess { url ->
                runtime.appLock.suppressNextBackgroundLock(SystemClock.elapsedRealtime())
                runCatching {
                    CustomTabsOAuthLauncher.launch(activity, url, primaryToolbarColor())
                }.onFailure {
                    showToast("未检测到可用的系统浏览器，请安装浏览器后重试")
                }
            }
        }
    }
    val onUnlinkExternalIdentity: (ExternalIdentityConnectionView) -> Unit = { provider ->
        launchWithDiscovery { d, _ -> runtime.accountSecurity.unlinkExternalIdentity(d, provider.registrationId) }
    }
    val onRefreshTwoFactorStatus: () -> Unit = {
        launchWithDiscovery { d, c ->
            val profile = runCatching { runtime.userProfile.loadProfile(d, c).getOrNull() }.getOrNull()
            runtime.accountSecurity.loadTwoFactorStatus(
                discovery = d,
                knownTwoFactorEnabled = profile?.twoFactorEnabled,
                silent = false
            )
        }
    }
    val onStartTwoFactorSetup: () -> Unit = {
        launchWithDiscovery { d, _ -> runtime.accountSecurity.startTwoFactorSetup(d) }
    }
    val onConfirmTwoFactorSetup: (String) -> Unit = { code ->
        launchWithDiscovery { d, c ->
            runtime.accountSecurity.confirmTwoFactorSetup(d, code).onSuccess {
                runCatching { runtime.userProfile.loadProfile(d, c) }
            }
        }
    }
    val onDisableTwoFactor: (String, String) -> Unit = { password, code ->
        launchWithDiscovery { d, c ->
            runtime.accountSecurity.disableTwoFactor(d, password, code).onSuccess {
                runCatching { runtime.userProfile.loadProfile(d, c) }
            }
        }
    }
    val onOpenAuthenticatorUri: (String) -> Unit = { otpauthUrl ->
        runtime.appLock.suppressNextBackgroundLock(SystemClock.elapsedRealtime())
        runCatching {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(otpauthUrl)))
        }.onFailure {
            showToast("本机未检测到身份验证器应用，请复制密钥后在验证器中手动添加")
        }
    }

    // Enterprise Content Center
    val onLoadContentList: (ContentKind, String, Boolean) -> Unit = { kind, keyword, append ->
        launchScoped { d, c -> runtime.content.loadList(d, c, kind = kind, keyword = keyword, append = append) }
    }
    val onOpenContentDetail: (ContentKind, String) -> Unit = { kind, id ->
        launchScoped { d, c -> runtime.content.loadDetail(d, c, kind, id) }
    }
    val onAcknowledgeContent: (ContentKind, String, String?) -> Unit = { kind, id, remark ->
        launchScoped { d, c ->
            runtime.content.acknowledge(d, c, kind, id, remark)
                .onSuccess { showToast("已确认签收") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onToggleNewsLike: (String) -> Unit = { newsId ->
        launchScoped { d, c ->
            runtime.content.toggleNewsLike(d, c, newsId)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onPostNewsComment: (String, String) -> Unit = { newsId, body ->
        launchScoped { d, c ->
            runtime.content.postNewsComment(d, c, newsId, body)
                .onSuccess { showToast("评论已发表") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onDownloadContentAttachment: (ContentAttachmentItem) -> Unit = { att ->
        val objId = att.objectId?.trim().orEmpty()
        if (objId.isNotEmpty()) {
            launchScoped { d, c ->
                runCatching {
                    runtime.api.getBytes(d, "/common/object-storage/objects/$objId/content", c)
                }.onSuccess { bytes ->
                    onOpenDownloadedAttachment(
                        FormAttachmentItem(
                            id = objId,
                            name = att.fileName.ifBlank { "attachment.bin" },
                            size = att.sizeBytes ?: bytes.size.toLong()
                        ),
                        bytes
                    )
                }.onFailure { ex -> showErrorToast(ex, MobileErrorContext.DOWNLOAD) }
            }
        }
    }

    // Global AI Assistant
    val onLoadAiBootstrap: (String?) -> Unit = { preferredAgent ->
        launchScoped { d, c -> runtime.aiAssistant.loadBootstrap(d, c, preferredAgentCode = preferredAgent) }
    }
    val onOpenAiConversation: (String) -> Unit = { conversationId ->
        launchScoped { d, c -> runtime.aiAssistant.openConversation(d, c, conversationId) }
    }
    val onDeleteAiConversation: (String) -> Unit = { conversationId ->
        launchScoped { d, c ->
            runtime.aiAssistant.deleteConversation(d, c, conversationId)
                .onSuccess { showToast("会话已删除") }
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
    val onSendAiMessage: (String) -> Unit = { text ->
        launchScoped { d, c ->
            val tenantTitle = runtime.workspace.state.value.activeTenant?.tenantName
            runtime.aiAssistant.sendMessage(
                discovery = d,
                workspace = c,
                text = text,
                pageContext = AiPageContext(route = "/mobile/ai/assistant", title = tenantTitle)
            )
        }
    }
    val onDecideAiPendingAction: (String, Boolean) -> Unit = { actionId, approve ->
        launchScoped { d, c ->
            runtime.aiAssistant.decidePendingAction(d, c, actionId, approve)
                .onFailure { ex -> showErrorToast(ex, MobileErrorContext.SUBMIT) }
        }
    }
}
