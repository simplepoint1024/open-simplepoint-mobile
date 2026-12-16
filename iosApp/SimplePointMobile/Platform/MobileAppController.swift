import Foundation
import LocalAuthentication
import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

#if canImport(SimplePointShared)
import SimplePointShared
#endif

// MARK: - Swift Presentation Projections (1:1 with KMP Shared State Models)

enum MobileNavigationTab: String, CaseIterable, Hashable {
    case home = "HOME"
    case workflow = "WORKFLOW"
    case apps = "APPS"
    case contacts = "CONTACTS"
    case profile = "PROFILE"

    var title: String {
        switch self {
        case .home: return "工作台"
        case .workflow: return "审批"
        case .apps: return "应用"
        case .contacts: return "通讯录"
        case .profile: return "我的"
        }
    }

    var systemImage: String {
        switch self {
        case .home: return "house"
        case .workflow: return "checkmark.seal"
        case .apps: return "square.grid.2x2"
        case .contacts: return "person.crop.rectangle.stack"
        case .profile: return "person"
        }
    }
}

struct ContactOrgItem: Identifiable, Hashable {
    let id: String
    let name: String
    let leaderName: String?
    let totalMemberCount: Int
    let hasChildren: Bool
}

struct ContactMemberItem: Identifiable, Hashable {
    let userId: String
    let name: String
    let orgName: String?
    let jobTitle: String?
    let employeeNo: String?
    let workLocation: String?
    let phone: String?
    let phoneVisibility: String
    let phoneVisible: Bool
    let email: String?
    let emailVisibility: String
    let emailVisible: Bool
    let departmentLeader: Bool
    let isSelf: Bool
    let favorite: Bool
    var id: String { userId }
}

struct ContactExternalItem: Identifiable, Hashable {
    let id: String
    let scopeType: String
    let name: String
    let company: String?
    let department: String?
    let jobTitle: String?
    let phone: String?
    let email: String?
    let groupName: String?
    let address: String?
    let remark: String?
    let favorite: Bool
    let editable: Bool
}

struct ContactFavoriteRowItem: Identifiable, Hashable {
    let targetType: String
    let targetId: String
    let name: String
    let subtitle: String?
    let phone: String?
    let phoneVisible: Bool
    let email: String?
    let emailVisible: Bool
    var id: String { "\(targetType):\(targetId)" }
}

enum WorkflowTabFilter: String, CaseIterable, Identifiable {
    case pending = "PENDING"
    case completed = "COMPLETED"
    case started = "STARTED"
    case copied = "COPIED"

    var id: String { rawValue }
    var title: String {
        switch self {
        case .pending: return "待审批"
        case .completed: return "已处理"
        case .started: return "我发起"
        case .copied: return "抄送我"
        }
    }
}

struct ServerProfileItem: Identifiable, Hashable {
    let serverId: String
    let displayName: String
    let baseUrl: String
    let deploymentMode: String
    var id: String { serverId }
}

struct TenantItem: Identifiable, Hashable {
    let tenantId: String
    let tenantName: String
    let tenantType: String
    var id: String { tenantId }
}

struct RoleItem: Identifiable, Hashable {
    let roleId: String
    let displayName: String
    var id: String { roleId }
}

struct PersonalTodoItem: Identifiable {
    let id: String
    let version: Int64?
    let title: String
    let content: String?
    let priority: Int
    let status: String
    let source: String?
    let dueAt: String?
    let linkPath: String?
}

struct NotificationItem: Identifiable {
    let id: String
    let title: String
    let content: String?
    let category: String
    let priority: String
    let publishAt: String?
    let read: Bool
    let linkUrl: String?
}

struct PushDeviceItem: Identifiable {
    let deviceId: String
    let platform: String
    let pushChannel: String
    let deviceName: String?
    let tokenPreview: String
    var id: String { deviceId }
}

struct OnlineDeviceSessionItem: Identifiable, Hashable {
    let id: String
    let sessionType: String
    let clientType: String
    let deviceName: String
    let osName: String?
    let appVersion: String?
    let ipAddress: String?
    let createdAt: String?
    let lastActiveAt: String?
    let current: Bool
}

struct ExternalIdentityItem: Identifiable, Hashable {
    let registrationId: String
    let displayName: String
    let preset: String?
    let enabled: Bool
    let linked: Bool
    let email: String?
    let lastLoginAt: String?
    var id: String { registrationId }
}

struct WorkflowTaskItem: Identifiable {
    let id: String
    let processInstanceId: String
    let title: String
    let subtitle: String
    let businessKey: String?
    let timestamp: String?
    let claimable: Bool
    let actionable: Bool
}

struct WorkflowInstanceItem: Identifiable {
    let id: String
    let title: String
    let definitionName: String
    let status: String
    let startedAt: String?
}

struct WorkflowAuditItem: Identifiable {
    let id: String
    let actionType: String
    let activityName: String
    let actorName: String
    let comment: String?
    let occurredAt: String?
}

struct WorkflowDetailModel {
    let loading: Bool
    let title: String
    let status: String
    let definitionName: String
    let starterName: String
    let businessKey: String
    let startedAt: String
    let taskId: String?
    let instanceId: String?
    let canClaim: Bool
    let canApproveOrReject: Bool
    let canWithdraw: Bool
    let actionInFlight: Bool
    let formEntries: [(key: String, value: String)]
    let auditEvents: [WorkflowAuditItem]
    let errorMessage: String?
}

struct AnalyticsDashboardItem: Identifiable {
    let id: String
    let name: String
}

struct AnalyticsBucketItem: Identifiable {
    let id: String
    let label: String
    let metricText: String
    let numericValue: Double
    let shareFraction: Double
}

struct AnalyticsWidgetItem: Identifiable {
    enum Kind { case kpi, breakdown, trend, gauge, alertList, section, unknown }
    let id: String
    let title: String
    let subtitle: String?
    let kind: Kind
    let chartType: String?
    let span: Int
    let tone: SimplePointSemanticTone
    let accessible: Bool
    let errorReason: String?
    let formattedValue: String
    let formattedTargetValue: String?
    let targetProgressFraction: Double
    let targetPercentInt: Int
    let sourceLabel: String?
    let truncated: Bool
    let buckets: [AnalyticsBucketItem]
    let alertRows: [[(label: String, value: String)]]
}

struct PublishedAppItem: Identifiable {
    let id: String
    let title: String
    let path: String
    let icon: String?
    let groupTitle: String
    let menuHierarchy: [String]
    let applicationId: String?
    let pageId: String?
}

struct AppRecordSummaryItem: Identifiable {
    let id: String
    let title: String
    let state: String
    let summaryFields: [(label: String, value: String)]
}

struct AppFieldChoiceItem: Hashable {
    let value: String
    let label: String
}

struct AppReferenceOptionItem: Identifiable {
    let id: String
    let label: String
}

struct AttendancePunchItem: Identifiable {
    let id: String
    let punchType: String
    let statusLabel: String
    let tone: SimplePointSemanticTone
    let punchedAt: String
    let siteSummary: String
}

struct AttendanceMonthlyItem {
    let yearMonth: String
    let punchedDays: Int
    let normalCount: Int
    let lateCount: Int
    let earlyLeaveCount: Int
    let fieldWorkCount: Int
}

struct AppFormRenderItemModel: Identifiable {
    enum Kind {
        case groupHeader
        case divider
        case display(text: String)
        case unsupported(typeId: String)
        case detailTable(detailId: String, rowSummaries: [String], editable: Bool)
        case field(
            fieldId: String,
            componentType: String,
            value: String,
            writable: Bool,
            required: Bool,
            choices: [AppFieldChoiceItem],
            relationId: String?,
            errorText: String?
        )
    }

    let id: String
    let label: String
    let placeholder: String
    let kind: Kind
}

/// Main-actor SwiftUI controller coordinating `SimplePointShared` KMP runtime, Keychain tokens,
/// `ASWebAuthenticationSession` PKCE login, and dual Classic/Google Material 3 appearance sync.
@MainActor
final class MobileAppController: ObservableObject {
    // Layer 1 & 2: Server & Auth
    @Published var servers: [ServerProfileItem] = []
    @Published var activeServerId: String?
    @Published var isAuthenticated: Bool = false
    @Published var isRestoringSession: Bool = true
    @Published var showServerManager: Bool = false
    @Published var connectingServer: Bool = false
    @Published var onboardingError: String?
    @Published var sessionExpiredNotice: String?

    // Layer 3: Workspace, Appearance & Navigation
    @Published var userDisplayName: String = ""
    @Published var userSubtitle: String = ""
    @Published var userAvatarUrl: String?
    @Published var userOrganizationPath: String?
    @Published var tenants: [TenantItem] = []
    @Published var activeTenant: TenantItem?
    @Published var roles: [RoleItem] = []
    @Published var activeRoleId: String?
    @Published var visibleTabs: [MobileNavigationTab] = [.home, .profile]
    @Published var activeTab: MobileNavigationTab = .home
    @Published var hasAnalyticsAccess: Bool = false
    @Published var hasAttendanceAccess: Bool = false
    @Published var appearancePreset: SimplePointPreset = .classic
    @Published var appearanceMode: SimplePointThemeMode = .light
    @Published var appearanceSyncPending: Bool = false
    @Published var languagePreference: String = "system"
    @Published var activeLocale: String = Locale.current.identifier

    // Personal & Notifications
    @Published var homeLoading: Bool = false
    @Published var homeFromOfflineCache: Bool = false
    @Published var isNetworkOnline: Bool = true
    @Published var biometricLockEnabled: Bool = false
    @Published var biometricLockTimeoutMinutes: Int = 1
    @Published var isAppLocked: Bool = false
    @Published var pinnedAppPaths: [String] = []
    @Published var availableAppUpdateVersion: String?
    @Published var availableAppUpdateBuildNumber: Int64?
    @Published var availableAppUpdateNotes: String?
    @Published var availableAppUpdateUrl: String?
    @Published var availableAppUpdateForced: Bool = false
    @Published var showAppUpdatePrompt: Bool = false
    @Published var checkingAppUpdate: Bool = false
    @Published var appUpdateFeedback: String?
    @Published var activeItemsCount: Int64 = 0
    @Published var overdueItemsCount: Int64 = 0
    @Published var pendingTodosCount: Int64 = 0
    @Published var unreadNotificationsCount: Int64 = 0
    @Published var todos: [PersonalTodoItem] = []
    @Published var notifications: [NotificationItem] = []
    @Published var registeredDevices: [PushDeviceItem] = []
    @Published var homeError: String?

    // Workflow
    @Published var workflowTab: WorkflowTabFilter = .pending
    @Published var workflowLoading: Bool = false
    @Published var workflowTasks: [WorkflowTaskItem] = []
    @Published var workflowInstances: [WorkflowInstanceItem] = []
    @Published var workflowDetail: WorkflowDetailModel?
    @Published var workflowError: String?

    // Analytics Cockpit
    @Published var analyticsLoading: Bool = false
    @Published var analyticsDashboards: [AnalyticsDashboardItem] = []
    @Published var activeDashboardId: String?
    @Published var activeAnalyticsDateRange: String = "ALL"
    @Published var analyticsDashboardTitle: String = ""
    @Published var analyticsEvaluatedAt: String = ""
    @Published var analyticsWidgets: [AnalyticsWidgetItem] = []
    @Published var analyticsError: String?

    // Published Low-Code Apps & Phase 2 Runtime
    @Published var publishedApps: [PublishedAppItem] = []
    @Published var appRuntimePageOpen: Bool = false
    @Published var appRuntimeLoading: Bool = false
    @Published var appRuntimeTitle: String = ""
    @Published var appRuntimeCanCreate: Bool = false
    @Published var appRuntimeCanEdit: Bool = false
    @Published var appRuntimeRecords: [AppRecordSummaryItem] = []
    @Published var appRuntimeError: String?

    @Published var appEditorOpen: Bool = false
    @Published var appEditorTitle: String = ""
    @Published var appEditorReadOnly: Bool = false
    @Published var appEditorLoading: Bool = false
    @Published var appEditorSubmitting: Bool = false
    @Published var appEditorRestoredFromDraft: Bool = false
    @Published var appEditorItems: [AppFormRenderItemModel] = []
    @Published var appEditorError: String?

    @Published var activeReferenceRelationId: String?
    @Published var activeReferenceFieldId: String?
    @Published var referenceOptions: [AppReferenceOptionItem] = []

    // Phase 3: Attendance & On-Demand CoreLocation
    @Published var attendanceLoading: Bool = false
    @Published var attendanceLocating: Bool = false
    @Published var attendanceSubmitting: Bool = false
    @Published var attendanceTimeZone: String = "Asia/Shanghai"
    @Published var attendanceWorkDate: String = ""
    @Published var attendanceGroupName: String = ""
    @Published var attendanceShiftSummary: String = ""
    @Published var attendanceHasCheckIn: Bool = false
    @Published var attendanceHasFix: Bool = false
    @Published var attendanceInsideRange: Bool = false
    @Published var attendanceRequiresFieldWork: Bool = false
    @Published var attendanceRequireFieldWorkPhoto: Bool = false
    @Published var attendanceMockBlocked: Bool = false
    @Published var attendancePreflightBadge: String = "待按需获取位置"
    @Published var attendancePreflightSummary: String = "请点击刷新定位以检测考勤范围"
    @Published var attendanceFixCoordinateText: String = ""
    @Published var attendanceTodayPunches: [AttendancePunchItem] = []
    @Published var attendanceMonthly: AttendanceMonthlyItem?
    @Published var attendanceError: String?

    // Contacts (Organization Directory + External / Personal Contacts + Privacy)
    @Published var contactsLoading: Bool = false
    @Published var contactsOrgEnabled: Bool = false
    @Published var contactsSharedExternalEnabled: Bool = false
    @Published var contactsAllowExport: Bool = true
    @Published var contactsActiveSection: String = "ORGANIZATION"
    @Published var contactsOrgBreadcrumb: [(id: String, name: String)] = []
    @Published var contactsChildOrgs: [ContactOrgItem] = []
    @Published var contactsMembers: [ContactMemberItem] = []
    @Published var contactsExternal: [ContactExternalItem] = []
    @Published var contactsFavorites: [ContactFavoriteRowItem] = []
    @Published var contactsError: String?

    // Phase 2: Account Security (Online Devices, Third-Party Accounts & 2FA)
    @Published var onlineSessions: [OnlineDeviceSessionItem] = []
    @Published var externalIdentities: [ExternalIdentityItem] = []
    @Published var accountSecurityLoading: Bool = false
    @Published var accountSecurityError: String?
    @Published var twoFactorEnabled: Bool = false
    @Published var twoFactorSetupRequired: Bool = false
    @Published var twoFactorConfirmedRequiresRelogin: Bool = false
    @Published var twoFactorSetupSecret: String?
    @Published var twoFactorSetupBusy: Bool = false
    @Published var userEmailVerified: Bool = false
    @Published var qrLoginTicket: String?
    @Published var qrLoginDeviceSummary: String?
    @Published var qrLoginClientIp: String?
    @Published var qrLoginSubmitting: Bool = false

    var currentAppVersion: String {
        Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0.0"
    }

    var currentAppBuildNumber: Int64 {
        if let raw = Bundle.main.infoDictionary?["CFBundleVersion"] as? String,
           let parsed = Int64(raw.trimmingCharacters(in: .whitespacesAndNewlines)), parsed > 0 {
            return parsed
        }
        return 1
    }

    private let authLauncher = WebAuthSessionLauncher()
    private let keychain = KeychainTokenStore()
    private let locationService = CoreLocationService()
    private var lastBackgroundedAt: Date?

    #if canImport(SimplePointShared)
    private lazy var runtime: SimplePointMobileRuntime = SimplePointMobileRuntime(
        httpClient: PlatformHttpClientKt.createPlatformHttpClient(),
        tokenStore: VaultBackedSecureTokenStore(
            vault: keychain,
            json: SimplePointHttpClientKt.defaultSimplePointJson
        ),
        serverProfileStore: PreferencesServerProfileStore(
            prefs: UserDefaultsServerPrefs(),
            json: SimplePointHttpClientKt.defaultSimplePointJson
        ),
        draftVault: keychain,
        messageCatalog: MessageCatalog(),
        platformTag: "ios",
        appVersion: Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0.0",
        appBuildNumber: Int64((Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "1").trimmingCharacters(in: .whitespacesAndNewlines)) ?? 1,
        deviceName: Self.currentIosDeviceName(),
        allowInsecureHttp: false,
        systemLocale: Locale.current.identifier,
        clock: Kotlinx_datetimeClockSystem.shared
    )
    #endif

    var activeServer: ServerProfileItem? {
        servers.first { $0.serverId == activeServerId }
    }

    func restoreOnLaunch() async {
        isRestoringSession = true
        defer { isRestoringSession = false }
        #if canImport(SimplePointShared)
        let restored = (try? await runtime.restoreSessionOnLaunch())?.boolValue ?? false
        syncAllSnapshotsFromKmp()
        if restored && biometricLockEnabled {
            isAppLocked = true
        }
        #endif
    }

    func onAppEnteredBackground() {
        lastBackgroundedAt = Date()
    }

    func onAppReturnedForeground() async {
        if biometricLockEnabled && isAuthenticated, let bgAt = lastBackgroundedAt {
            let elapsed = Date().timeIntervalSince(bgAt)
            if elapsed >= Double(biometricLockTimeoutMinutes * 60) {
                isAppLocked = true
            }
        }
        await ensureSessionFresh()
    }

    func authenticateBiometrics() async -> Bool {
        let context = LAContext()
        var error: NSError?
        guard context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) else {
            isAppLocked = false
            return true
        }
        do {
            let ok = try await context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: "验证身份以解锁 SimplePoint")
            if ok { isAppLocked = false }
            return ok
        } catch {
            return false
        }
    }

    func setBiometricLock(enabled: Bool) async {
        if enabled {
            let ok = await authenticateBiometrics()
            guard ok else { return }
        }
        biometricLockEnabled = enabled
        #if canImport(SimplePointShared)
        runtime.setBiometricLockEnabled(enabled: enabled)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func setBiometricLockTimeout(minutes: Int) {
        biometricLockTimeoutMinutes = minutes
        #if canImport(SimplePointShared)
        runtime.setBiometricLockTimeoutMinutes(minutes: Int32(minutes))
        syncAllSnapshotsFromKmp()
        #endif
    }

    func togglePinApp(path: String) {
        #if canImport(SimplePointShared)
        runtime.togglePinApp(appPath: path)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func dismissAppUpdateBanner() {
        #if canImport(SimplePointShared)
        runtime.dismissAppUpdateBanner()
        syncAllSnapshotsFromKmp()
        #else
        if !availableAppUpdateForced {
            availableAppUpdateVersion = nil
            showAppUpdatePrompt = false
        }
        #endif
    }

    func dismissAppUpdatePrompt() {
        #if canImport(SimplePointShared)
        runtime.dismissAppUpdatePrompt()
        syncAllSnapshotsFromKmp()
        #else
        if !availableAppUpdateForced { showAppUpdatePrompt = false }
        #endif
    }

    func checkForAppUpdate(manual: Bool = true) async {
        #if canImport(SimplePointShared)
        checkingAppUpdate = true
        defer { checkingAppUpdate = false }
        _ = try? await runtime.checkForAppUpdate(manual: manual)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func scanQrLoginTicket(_ ticket: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        _ = try? await runtime.accountSecurity.scanQrLogin(discovery: discovery, ticket: ticket)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func confirmQrLogin() async {
        #if canImport(SimplePointShared)
        guard let ticket = qrLoginTicket,
              let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        _ = try? await runtime.accountSecurity.confirmQrLogin(discovery: discovery, ticket: ticket)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func rejectQrLogin() async {
        #if canImport(SimplePointShared)
        guard let ticket = qrLoginTicket else { return }
        if let discovery = runtime.serverProfiles.state.value.activeDiscovery {
            _ = try? await runtime.accountSecurity.rejectQrLogin(discovery: discovery, ticket: ticket)
        } else {
            runtime.accountSecurity.dismissQrLoginPreview()
        }
        syncAllSnapshotsFromKmp()
        #endif
    }

    func startInlineTwoFactorSetup() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        _ = try? await runtime.accountSecurity.startTwoFactorSetup(discovery: discovery)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func confirmInlineTwoFactorSetup(code: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        _ = try? await runtime.accountSecurity.confirmTwoFactorSetup(discovery: discovery, code: code)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func refreshTwoFactorEnforcement() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        let ctx = runtime.workspace.state.value.workspaceContext
        _ = try? await runtime.userProfile.loadProfile(discovery: discovery, workspace: ctx)
        let enabled = runtime.userProfile.state.value.profile?.twoFactorEnabled ?? false
        _ = try? await runtime.accountSecurity.loadTwoFactorStatus(
            discovery: discovery,
            knownTwoFactorEnabled: KotlinBoolean(bool: enabled)
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func createTodo(title: String, content: String?, priority: Int) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let input = PersonalTodoCreateInput(title: title, content: content, priority: Int32(priority), dueAt: nil)
        _ = try? await runtime.personal.createTodo(discovery: discovery, workspace: ctx, input: input)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func toggleTodoComplete(_ todo: PersonalTodoItem) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let nextAction = todo.status.uppercased() == "DONE" ? "REOPEN" : "COMPLETE"
        let ver = todo.version.map { KotlinLong(value: $0) }
        _ = try? await runtime.personal.performTodoAction(discovery: discovery, workspace: ctx, todoId: todo.id, version: ver, action: nextAction)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func deleteTodo(_ todo: PersonalTodoItem) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let ver = todo.version.map { KotlinLong(value: $0) }
        _ = try? await runtime.personal.deleteTodo(discovery: discovery, workspace: ctx, todoId: todo.id, expectedVersion: ver)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func batchApproveTasks(_ taskIds: [String], comment: String?) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.workflow.batchApproveTasks(discovery: discovery, workspace: ctx, taskIds: taskIds, comment: comment)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func handleIncomingUniversalOrSchemeUrl(_ url: URL) async {
        #if canImport(SimplePointShared)
        let action = MobileQrRouter.shared.parse(rawPayload: url.absoluteString)
        if let qrLogin = action as? MobileQrActionQrLogin {
            await scanQrLoginTicket(qrLogin.ticket)
            return
        }
        if let serverUrl = MobileQrRouter.shared.extractServerUrl(rawPayload: url.absoluteString) {
            await connectServer(rawUrl: serverUrl)
        }
        #endif
    }

    func ensureSessionFresh() async {
        #if canImport(SimplePointShared)
        try? await runtime.ensureActiveSessionFresh()
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectLanguage(_ code: String) async {
        languagePreference = code
        #if canImport(SimplePointShared)
        try? await runtime.setLanguagePreference(preferenceCode: code, systemLocale: Locale.current.identifier)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func connectServer(rawUrl: String) async {
        connectingServer = true
        onboardingError = nil
        defer { connectingServer = false }
        #if canImport(SimplePointShared)
        do {
            let result = try await runtime.connectServer(rawUrl: rawUrl)
            if let upgrade = result as? ServerDiscoveryResultUpgradeRequired {
                onboardingError = "该服务器要求客户端版本不低于 \(upgrade.minSupportedAppVersion)，请升级 App 后重试。"
            } else if let failure = result as? ServerDiscoveryResultFailure {
                onboardingError = failure.message
            } else {
                syncAllSnapshotsFromKmp()
                if isAuthenticated { showServerManager = false }
            }
        } catch {
            onboardingError = error.localizedDescription
        }
        #else
        onboardingError = "请先通过 Xcode 链接 SimplePointShared.xcframework 后连接服务器。"
        #endif
    }

    func selectServer(_ serverId: String) async {
        onboardingError = nil
        #if canImport(SimplePointShared)
        _ = try? await runtime.switchServer(serverId: serverId)
        syncAllSnapshotsFromKmp()
        if isAuthenticated { showServerManager = false }
        #endif
    }

    func removeServer(_ serverId: String) async {
        keychain.clear(serverId: serverId)
        #if canImport(SimplePointShared)
        try? await runtime.removeServer(serverId: serverId, deviceId: nil)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func startSystemBrowserLogin() async {
        onboardingError = nil
        #if canImport(SimplePointShared)
        guard let pending = runtime.beginLogin(),
              let authorizeURL = URL(string: pending.authorizeUrl) else {
            onboardingError = "请先连接有效的 SimplePoint 服务器"
            return
        }
        do {
            let callbackURL = try await authLauncher.start(authorizeURL: authorizeURL)
            _ = try await runtime.completeLogin(callbackUri: callbackURL.absoluteString)
            showServerManager = false
            syncAllSnapshotsFromKmp()
        } catch {
            onboardingError = error.localizedDescription
        }
        #else
        onboardingError = "需要 SimplePointShared.xcframework 以启动 PKCE 认证。"
        #endif
    }

    func switchTenant(_ tenant: TenantItem) async {
        #if canImport(SimplePointShared)
        let target = CurrentTenant(
            tenantId: tenant.tenantId,
            tenantName: tenant.tenantName,
            tenantType: tenant.tenantType,
            tenantLogo: nil
        )
        try? await runtime.switchTenant(tenant: target)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func switchRole(_ role: RoleItem) async {
        #if canImport(SimplePointShared)
        let target = CurrentRole(roleId: role.roleId, id: role.roleId, roleName: role.displayName, name: role.displayName, authority: nil)
        try? await runtime.switchRole(role: target)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func refreshWorkspace() async {
        #if canImport(SimplePointShared)
        try? await runtime.refreshActiveWorkspaceData()
        syncAllSnapshotsFromKmp()
        #endif
    }

    func loadAccountSecurity(silent: Bool = false) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        let ctx = runtime.workspace.state.value.workspaceContext
        try? await runtime.accountSecurity.loadAll(discovery: discovery, silent: silent)
        _ = try? await runtime.userProfile.loadProfile(discovery: discovery, workspace: ctx)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func revokeOnlineSession(_ sessionId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        let wasCurrent = onlineSessions.first(where: { $0.id == sessionId })?.current ?? false
        _ = try? await runtime.accountSecurity.revokeSession(discovery: discovery, sessionId: sessionId)
        if wasCurrent {
            try? await runtime.logoutCurrentServer(deviceId: nil)
        }
        syncAllSnapshotsFromKmp()
        #endif
    }

    func revokeOtherOnlineSessions() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        _ = try? await runtime.accountSecurity.revokeOtherSessions(discovery: discovery)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func unlinkExternalIdentity(_ registrationId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        _ = try? await runtime.accountSecurity.unlinkExternalIdentity(discovery: discovery, registrationId: registrationId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func linkExternalIdentity(_ registrationId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        if let urlString = try? await runtime.accountSecurity.requestExternalLinkUrlOrNull(
            discovery: discovery,
            registrationId: registrationId
        ), let url = URL(string: urlString) {
            #if canImport(UIKit)
            await UIApplication.shared.open(url)
            #endif
        }
        syncAllSnapshotsFromKmp()
        #endif
    }

    func twoFactorSetupUrl() -> URL? {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return nil }
        return URL(string: runtime.accountSecurity.buildTwoFactorSetupUrl(discovery: discovery))
        #else
        return nil
        #endif
    }

    private static func currentIosDeviceName() -> String {
        #if canImport(UIKit)
        return UIDevice.current.name
        #else
        return "SimplePoint iOS"
        #endif
    }

    func markNotificationRead(_ id: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.personal.markNotificationRead(discovery: discovery, workspace: ctx, notificationId: id)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func markAllNotificationsRead() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.personal.markAllNotificationsRead(discovery: discovery, workspace: ctx)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func loadWorkflowTab(_ tab: WorkflowTabFilter, keyword: String? = nil) async {
        workflowTab = tab
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let kmpTab: WorkflowListTab = {
            switch tab {
            case .pending: return .pending
            case .completed: return .completed
            case .started: return .started
            case .copied: return .copied
            }
        }()
        try? await runtime.workflow.loadTab(discovery: discovery, workspace: ctx, tab: kmpTab, keyword: keyword, page: 0, size: 20)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func openWorkflowTask(_ taskId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext,
              let task = runtime.workflow.state.value.tasks.first(where: { $0.id == taskId }) else { return }
        try? await runtime.workflow.openTaskDetail(discovery: discovery, workspace: ctx, task: task)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func openWorkflowInstance(_ instanceId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext,
              let instance = runtime.workflow.state.value.instances.first(where: { $0.id == instanceId }) else { return }
        try? await runtime.workflow.openInstanceDetail(discovery: discovery, workspace: ctx, instance: instance)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func closeWorkflowDetail() {
        workflowDetail = nil
        #if canImport(SimplePointShared)
        runtime.workflow.closeDetail()
        #endif
    }

    func claimWorkflowTask(_ taskId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.workflow.claimTask(discovery: discovery, workspace: ctx, taskId: taskId)
        runtime.workflow.closeDetail()
        try? await runtime.workflow.loadTab(discovery: discovery, workspace: ctx, tab: runtime.workflow.state.value.activeTab, keyword: nil, page: 0, size: 20)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func approveWorkflowTask(_ taskId: String, comment: String?) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.workflow.completeTask(discovery: discovery, workspace: ctx, taskId: taskId, comment: comment, variables: [:], idempotencyKey: "ios-approve-\(UUID().uuidString)")
        runtime.workflow.closeDetail()
        try? await runtime.workflow.loadTab(discovery: discovery, workspace: ctx, tab: runtime.workflow.state.value.activeTab, keyword: nil, page: 0, size: 20)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func rejectWorkflowTask(_ taskId: String, reason: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.workflow.rejectTask(discovery: discovery, workspace: ctx, taskId: taskId, reason: reason, idempotencyKey: "ios-reject-\(UUID().uuidString)")
        runtime.workflow.closeDetail()
        try? await runtime.workflow.loadTab(discovery: discovery, workspace: ctx, tab: runtime.workflow.state.value.activeTab, keyword: nil, page: 0, size: 20)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func withdrawWorkflowInstance(_ instanceId: String, reason: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.workflow.withdrawInstance(discovery: discovery, workspace: ctx, instanceId: instanceId, reason: reason, idempotencyKey: "ios-withdraw-\(UUID().uuidString)")
        runtime.workflow.closeDetail()
        try? await runtime.workflow.loadTab(discovery: discovery, workspace: ctx, tab: runtime.workflow.state.value.activeTab, keyword: nil, page: 0, size: 20)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func refreshCurrentUserProfile() async {
        #if canImport(SimplePointShared)
        _ = try? await runtime.loadCurrentUserProfile(includeOrganization: true)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func fetchAuthenticatedImageData(rawUrl: String) async -> Data? {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let resolved = runtime.api.resolveAuthenticatedImageUrl(discovery: discovery, rawUrl: rawUrl, requestedWidth: 128),
              let url = URL(string: resolved) else { return nil }
        let ctx = runtime.workspace.state.value.workspaceContext
        func loadOnce(forceRefresh: Bool) async -> (Int, Data?) {
            guard let headers = try? await runtime.api.authenticatedImageHeaders(
                discovery: discovery,
                workspace: ctx,
                forceRefresh: forceRefresh
            ) else { return (-1, nil) }
            var req = URLRequest(url: url)
            req.timeoutInterval = 8
            for (k, v) in headers {
                req.setValue(v, forHTTPHeaderField: k)
            }
            guard let (data, resp) = try? await URLSession.shared.data(for: req),
                  let http = resp as? HTTPURLResponse else { return (-1, nil) }
            return (http.statusCode, (200...299).contains(http.statusCode) ? data : nil)
        }
        let first = await loadOnce(forceRefresh: false)
        if let data = first.1, !data.isEmpty { return data }
        if first.0 == 401 {
            let retried = await loadOnce(forceRefresh: true)
            if let data = retried.1, !data.isEmpty { return data }
        }
        #endif
        return nil
    }

    func refreshAnalytics() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.analytics.loadDashboards(discovery: discovery, workspace: ctx)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectAnalyticsDashboard(_ dashboardId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.analytics.evaluateDashboard(discovery: discovery, workspace: ctx, dashboardId: dashboardId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectAnalyticsDateRange(_ rawPreset: String) async {
        activeAnalyticsDateRange = rawPreset
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let preset: AnalyticsDateRangePreset = {
            switch rawPreset {
            case "LAST_7_DAYS": return .last7Days
            case "LAST_30_DAYS": return .last30Days
            case "THIS_MONTH": return .thisMonth
            case "THIS_QUARTER": return .thisQuarter
            case "THIS_YEAR": return .thisYear
            default: return .all
            }
        }()
        try? await runtime.analytics.selectDateRange(discovery: discovery, workspace: ctx, dateRange: preset)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func updateAppearance(preset: SimplePointPreset, mode: SimplePointThemeMode) async {
        appearancePreset = preset
        appearanceMode = mode
        appearanceSyncPending = true
        #if canImport(SimplePointShared)
        let kmpPreset: AppearancePreset = (preset == .google) ? .google : .classic
        let kmpMode: ThemeMode = {
            switch mode {
            case .light: return .light
            case .dark: return .dark
            case .system: return .system
            }
        }()
        let updated = AppearancePreference(preset: kmpPreset, mode: kmpMode, size: .middle)
        try? await runtime.workspace.updateAppearance(discovery: runtime.serverProfiles.state.value.activeDiscovery, updated: updated)
        appearanceSyncPending = runtime.workspace.state.value.appearanceSyncPending
        #endif
    }

    func unregisterPushDevice(_ deviceId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery else { return }
        try? await runtime.personal.unregisterPushDevice(discovery: discovery, deviceId: deviceId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func logoutCurrentServer() async {
        if let sid = activeServerId {
            keychain.clear(serverId: sid)
        }
        #if canImport(SimplePointShared)
        try? await runtime.logoutCurrentServer(deviceId: nil)
        syncAllSnapshotsFromKmp()
        #else
        isAuthenticated = false
        #endif
        showServerManager = false
    }

    // MARK: - Phase 2 Low-Code Runtime Actions

    func openPublishedPage(applicationId: String, pageId: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.appRuntime.openPage(discovery: discovery, workspace: ctx, applicationId: applicationId, pageId: pageId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func closePublishedPage() {
        #if canImport(SimplePointShared)
        runtime.appRuntime.closePage()
        syncAllSnapshotsFromKmp()
        #else
        appRuntimePageOpen = false
        #endif
    }

    func refreshPublishedRecords() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.appRuntime.loadRecords(discovery: discovery, workspace: ctx, page: 0, size: 50, keyword: runtime.appRuntime.state.value.keyword, append: false)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func searchPublishedRecords(keyword: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.appRuntime.loadRecords(discovery: discovery, workspace: ctx, page: 0, size: 50, keyword: keyword, append: false)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func openNewPublishedRecord() {
        #if canImport(SimplePointShared)
        guard let ctx = runtime.workspace.state.value.workspaceContext else { return }
        runtime.appRuntime.openNewRecord(workspace: ctx, locale: activeLocale)
        syncAllSnapshotsFromKmp()
        if let discovery = runtime.serverProfiles.state.value.activeDiscovery {
            let loc = activeLocale
            Task {
                try? await runtime.appRuntime.hydrateEditorIfNeeded(discovery: discovery, workspace: ctx, locale: loc)
                await MainActor.run { self.syncAllSnapshotsFromKmp() }
            }
        }
        #endif
    }

    func openPublishedRecord(_ recordId: String, readOnly: Bool) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.appRuntime.openRecord(discovery: discovery, workspace: ctx, recordId: recordId, readOnly: readOnly, locale: activeLocale)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func closePublishedEditor() {
        #if canImport(SimplePointShared)
        runtime.appRuntime.closeEditor()
        syncAllSnapshotsFromKmp()
        #else
        appEditorOpen = false
        #endif
    }

    func updatePublishedField(fieldId: String, value: String, isBoolean: Bool = false) {
        #if canImport(SimplePointShared)
        let element: JsonElement = isBoolean
            ? JsonElementKt.JsonPrimitive(value: value.lowercased() == "true")
            : JsonElementKt.JsonPrimitive(value: value)
        runtime.appRuntime.updateFieldValue(
            workspace: runtime.workspace.state.value.workspaceContext,
            fieldId: fieldId,
            value: element,
            displayLabel: nil,
            locale: activeLocale
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func appendEmptyDetailRow(detailId: String) {
        #if canImport(SimplePointShared)
        runtime.appRuntime.upsertDetailRow(
            workspace: runtime.workspace.state.value.workspaceContext,
            detailId: detailId,
            rowIndex: nil,
            rowValues: [:],
            locale: activeLocale
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func removeDetailRow(detailId: String, rowIndex: Int) {
        #if canImport(SimplePointShared)
        runtime.appRuntime.removeDetailRow(
            workspace: runtime.workspace.state.value.workspaceContext,
            detailId: detailId,
            rowIndex: Int32(rowIndex),
            locale: activeLocale
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func searchReferences(relationId: String, fieldId: String, keyword: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.appRuntime.searchReferences(
            discovery: discovery,
            workspace: ctx,
            relationId: relationId,
            targetFieldId: fieldId,
            keyword: keyword,
            detailId: nil,
            detailRowIndex: nil
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectReference(fieldId: String, option: AppReferenceOptionItem) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext,
              let relId = activeReferenceRelationId else { return }
        let kmpOpt = FormReferenceOption(id: option.id, version: 0, label: option.label, values: JsonObject(content: [:]), canDrillThrough: false)
        try? await runtime.appRuntime.selectReferenceOption(
            discovery: discovery,
            workspace: ctx,
            relationId: relId,
            fieldId: fieldId,
            option: kmpOpt,
            detailId: nil,
            detailRowIndex: nil,
            locale: activeLocale
        )
        runtime.appRuntime.closeReferencePicker()
        syncAllSnapshotsFromKmp()
        #endif
    }

    func closeReferencePicker() {
        #if canImport(SimplePointShared)
        runtime.appRuntime.closeReferencePicker()
        syncAllSnapshotsFromKmp()
        #else
        activeReferenceFieldId = nil
        #endif
    }

    func previewPublishedCalculation() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.appRuntime.previewCalculations(discovery: discovery, workspace: ctx, locale: "zh-CN")
        syncAllSnapshotsFromKmp()
        #endif
    }

    func savePublishedRecord(submit: Bool) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let targetState: FormRecordState = submit ? .submitted : .draft
        _ = try? await runtime.appRuntime.saveOrSubmit(
            discovery: discovery,
            workspace: ctx,
            targetState: targetState,
            locale: "zh-CN",
            idempotencyKey: "ios-app-\(UUID().uuidString)"
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    // MARK: - Phase 3 Attendance & field.location@1 Actions

    func calibratedServerNowEpochMs() -> Int64 {
        #if canImport(SimplePointShared)
        return runtime.attendance.calibratedNowEpochMs()
        #else
        return Int64(Date().timeIntervalSince1970 * 1000.0)
        #endif
    }

    func refreshAttendance() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.attendance.loadToday(discovery: discovery, workspace: ctx)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func captureAttendanceLocation() async {
        attendanceLocating = true
        attendanceError = nil
        do {
            let fix = try await locationService.captureFix(timeoutSeconds: 10.0)
            #if canImport(SimplePointShared)
            let kmpFix = LocationFix(
                latitude: fix.latitude,
                longitude: fix.longitude,
                accuracyMeters: Float(fix.accuracyMeters),
                coordinateSystem: .wgs84,
                address: nil,
                poiName: nil,
                source: .fused,
                isMockDetected: fix.isMockDetected,
                capturedAtEpochMs: fix.capturedAtEpochMs
            )
            runtime.attendance.updateLiveEvidence(fix: kmpFix, wifi: nil)
            syncAllSnapshotsFromKmp()
            #else
            attendanceHasFix = true
            attendanceLocating = false
            attendanceFixCoordinateText = String(format: "%.5f, %.5f · WGS84 · ±%.0fm", fix.latitude, fix.longitude, fix.accuracyMeters)
            #endif
        } catch {
            attendanceLocating = false
            attendanceError = error.localizedDescription
        }
    }

    func submitAttendancePunch(
        punchType: String,
        fieldWork: Bool,
        reason: String?,
        photoAttachmentId: String?
    ) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let kmpType: PunchType = (punchType == "CHECK_OUT") ? .checkOut : .checkIn
        _ = try? await runtime.attendance.submitPunch(
            discovery: discovery,
            workspace: ctx,
            punchType: kmpType,
            fix: runtime.attendance.state.value.latestFix,
            wifi: runtime.attendance.state.value.latestWifi,
            fieldWork: fieldWork,
            fieldWorkReason: reason,
            photoAttachmentId: photoAttachmentId,
            deviceId: nil,
            idempotencyKey: "ios-punch-\(UUID().uuidString)",
            nonce: "ios-nonce-\(UUID().uuidString)"
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func loadMonthlyAttendance() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.attendance.loadMonthly(discovery: discovery, workspace: ctx, yearMonth: nil)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func captureLocationForFormField(fieldId: String) async {
        do {
            let fix = try await locationService.captureFix(timeoutSeconds: 10.0)
            #if canImport(SimplePointShared)
            let kmpFix = LocationFix(
                latitude: fix.latitude,
                longitude: fix.longitude,
                accuracyMeters: Float(fix.accuracyMeters),
                coordinateSystem: .wgs84,
                address: nil,
                poiName: nil,
                source: .fused,
                isMockDetected: fix.isMockDetected,
                capturedAtEpochMs: fix.capturedAtEpochMs
            )
            let label = String(format: "%.5f, %.5f (WGS84 · ±%.0fm)", fix.latitude, fix.longitude, fix.accuracyMeters)
            runtime.appRuntime.updateFieldValue(
                workspace: runtime.workspace.state.value.workspaceContext,
                fieldId: fieldId,
                value: GeoCoordinateMath.shared.toFieldLocationJson(fix: kmpFix),
                displayLabel: label,
                locale: "zh-CN"
            )
            syncAllSnapshotsFromKmp()
            #endif
        } catch {
            appEditorError = error.localizedDescription
        }
    }

    func refreshContacts() async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.contacts.loadInitial(discovery: discovery, workspace: ctx)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectContactsSection(_ section: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let target: ContactsTabSection = {
            switch section {
            case "EXTERNAL": return .external
            case "FAVORITES": return .favorites
            default: return .organization
            }
        }()
        try? await runtime.contacts.selectSection(discovery: discovery, workspace: ctx, section: target)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func searchContactsMembers(_ keyword: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.contacts.searchMembers(discovery: discovery, workspace: ctx, keyword: keyword)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func searchContactsExternal(_ keyword: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.contacts.searchExternal(discovery: discovery, workspace: ctx, keyword: keyword)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func drillIntoContactOrg(id: String, name: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let node = ContactOrgNodeView(
            id: id, name: name, code: "", parentId: nil, type: nil, description: nil,
            sort: nil, leaderId: nil, leaderName: nil, directMemberCount: 0, totalMemberCount: 0, hasChildren: false
        )
        try? await runtime.contacts.drillIntoOrg(discovery: discovery, workspace: ctx, org: node)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func navigateContactBreadcrumb(_ index: Int32) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        try? await runtime.contacts.navigateBreadcrumb(discovery: discovery, workspace: ctx, index: index)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func toggleContactFavorite(targetType: String, targetId: String, currentlyFavorite: Bool) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let type: FavoriteTargetType = targetType == "EXTERNAL" ? .external : .member
        try? await runtime.contacts.toggleFavorite(
            discovery: discovery, workspace: ctx, targetType: type, targetId: targetId, currentlyFavorite: currentlyFavorite
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func updateMyContactPrivacy(jobTitle: String?, workLocation: String?, phoneVisibility: String, emailVisibility: String) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        func toVis(_ raw: String) -> FieldVisibility {
            switch raw {
            case "MASKED": return .masked
            case "HIDDEN": return .hidden
            default: return .visible
            }
        }
        let cmd = ContactProfileUpdateCommand(
            jobTitle: jobTitle, employeeNo: nil, workPhone: nil, workEmail: nil,
            workLocation: workLocation, phoneVisibility: toVis(phoneVisibility), emailVisibility: toVis(emailVisibility)
        )
        _ = try? await runtime.contacts.updateMyProfile(discovery: discovery, workspace: ctx, command: cmd)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func createExternalContact(name: String, company: String?, phone: String?, email: String?, groupName: String?, shared: Bool) async {
        #if canImport(SimplePointShared)
        guard let discovery = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let input = ExternalContactInput(
            scopeType: shared ? .shared : .personal,
            name: name, company: company, department: nil, jobTitle: nil,
            phone: phone, email: email, groupName: groupName, address: nil, remark: nil
        )
        _ = try? await runtime.contacts.saveExternalContact(discovery: discovery, workspace: ctx, editingId: nil, input: input)
        syncAllSnapshotsFromKmp()
        #endif
    }

    #if canImport(SimplePointShared)
    private func syncAllSnapshotsFromKmp() {
        let serverState = runtime.serverProfiles.state.value
        servers = serverState.profiles.map {
            ServerProfileItem(serverId: $0.serverId, displayName: $0.displayName, baseUrl: $0.baseUrl, deploymentMode: $0.deploymentMode)
        }
        activeServerId = serverState.activeServerId

        let authState = runtime.auth.sessionState.value
        isAuthenticated = authState is AuthSessionStateAuthenticated
        if let expired = authState as? AuthSessionStateExpired {
            sessionExpiredNotice = "登录凭证已过期（\(expired.reason)），请通过系统浏览器重新认证。"
        } else {
            sessionExpiredNotice = nil
        }

        let ws = runtime.workspace.state.value
        let profile = runtime.userProfile.state.value.profile
        let org = runtime.userProfile.state.value.organization
        userDisplayName = (profile?.nickname?.isEmpty == false ? profile?.nickname : nil)
            ?? (profile?.name?.isEmpty == false ? profile?.name : nil)
            ?? ws.user?.displayName
            ?? "已登录用户"
        userSubtitle = (profile?.email?.isEmpty == false ? profile?.email : nil)
            ?? (profile?.phoneNumber?.isEmpty == false ? profile?.phoneNumber : nil)
            ?? ws.user?.email
            ?? ws.user?.phoneNumber
            ?? activeServer?.displayName
            ?? ""
        userAvatarUrl = (profile?.picture?.isEmpty == false ? profile?.picture : nil)
            ?? (ws.user?.picture?.isEmpty == false ? ws.user?.picture : nil)
        let catalog = runtime.messageCatalog
        let orgParts = (org?.path ?? [])
            .map { catalog.resolveResourceLabel(raw: $0, fallback: "") }
            .filter { !$0.isEmpty }
        let orgFallbackName = org?.name.map { catalog.resolveResourceLabel(raw: $0, fallback: $0) }
        userOrganizationPath = orgParts.isEmpty ? orgFallbackName : orgParts.joined(separator: " / ")
        tenants = ws.tenants.map { TenantItem(tenantId: $0.tenantId, tenantName: $0.tenantName, tenantType: $0.tenantType) }
        activeTenant = ws.activeTenant.map { TenantItem(tenantId: $0.tenantId, tenantName: $0.tenantName, tenantType: $0.tenantType) }
        roles = ws.roles.map {
            RoleItem(
                roleId: $0.resolvedRoleId,
                displayName: catalog.resolveResourceLabel(raw: $0.displayName, fallback: $0.displayName)
            )
        }
        activeRoleId = ws.activeRole?.resolvedRoleId
        visibleTabs = ws.visibleTabs.compactMap { MobileNavigationTab(rawValue: $0.name) }
        if !visibleTabs.contains(activeTab) { activeTab = visibleTabs.first ?? .home }
        hasAnalyticsAccess = ws.hasAnalyticsAccess
        hasAttendanceAccess = serverState.activeDiscovery?.capabilities.attendance ?? false
        appearancePreset = (ws.appearance.preset == .google) ? .google : .classic
        appearanceMode = {
            switch ws.appearance.mode {
            case .dark: return .dark
            case .system: return .system
            default: return .light
            }
        }()
        appearanceSyncPending = ws.appearanceSyncPending
        languagePreference = runtime.languagePreference.value
        activeLocale = runtime.activeLocale.value
        publishedApps = ws.publishedAppEntries.map { entry in
            let parsed = entry.parseAppAndPageIds()
            return PublishedAppItem(
                id: entry.id,
                title: entry.title,
                path: entry.path,
                icon: entry.icon,
                groupTitle: entry.groupTitle ?? "业务应用",
                menuHierarchy: entry.menuHierarchy,
                applicationId: parsed?.first as String?,
                pageId: parsed?.second as String?
            )
        }

        let ps = runtime.personal.state.value
        homeLoading = ps.loading
        homeFromOfflineCache = ps.fromOfflineCache
        homeError = ps.errorMessage
        biometricLockEnabled = runtime.biometricLockEnabled.value.boolValue
        biometricLockTimeoutMinutes = Int(runtime.biometricLockTimeoutMinutes.value.int32Value)
        pinnedAppPaths = runtime.pinnedAppPaths.value as? [String] ?? []
        isNetworkOnline = runtime.isNetworkOnline.value.boolValue
        checkingAppUpdate = runtime.checkingAppUpdate.value.boolValue
        appUpdateFeedback = runtime.appUpdateFeedback.value as String?
        showAppUpdatePrompt = runtime.showAppUpdatePrompt.value.boolValue
        if let rel = runtime.availableAppUpdate.value {
            availableAppUpdateVersion = rel.latestVersion
            availableAppUpdateBuildNumber = rel.latestBuildNumber?.int64Value
            availableAppUpdateNotes = rel.releaseNotes
            let resolved = rel.resolveDownloadUrl(platformTag: "ios")
            availableAppUpdateUrl = resolved.map { runtime.resolveDownloadUrl(rawUrl: $0) }
            availableAppUpdateForced = rel.forceUpdate
        } else {
            availableAppUpdateVersion = nil
            availableAppUpdateBuildNumber = nil
            availableAppUpdateNotes = nil
            availableAppUpdateUrl = nil
            availableAppUpdateForced = false
        }
        activeItemsCount = ps.overview?.activeItems ?? 0
        overdueItemsCount = ps.overview?.overdueItems ?? 0
        pendingTodosCount = ps.overview?.pendingTodos ?? 0
        unreadNotificationsCount = ps.unreadNotifications
        todos = (ps.overview?.todos ?? []).map {
            PersonalTodoItem(
                id: $0.id,
                version: $0.version?.int64Value,
                title: $0.title,
                content: $0.content,
                priority: Int($0.priority),
                status: $0.status,
                source: $0.source,
                dueAt: $0.dueAt,
                linkPath: $0.linkPath
            )
        }
        notifications = ps.notifications.map {
            NotificationItem(id: $0.id, title: $0.title, content: $0.content, category: $0.category, priority: $0.priority, publishAt: $0.publishAt, read: $0.read, linkUrl: $0.linkUrl)
        }
        registeredDevices = ps.registeredDevices.map { device in
            PushDeviceItem(
                deviceId: device.deviceId,
                platform: device.platform.name,
                pushChannel: device.pushChannel.name,
                deviceName: device.osVersion.map { "\(device.platform.name) \($0)" },
                tokenPreview: device.tokenPreview
            )
        }

        let wf = runtime.workflow.state.value
        workflowLoading = wf.loading
        workflowError = wf.errorMessage
        workflowTasks = wf.tasks.map {
            WorkflowTaskItem(
                id: $0.id,
                processInstanceId: $0.processInstanceId,
                title: $0.instanceTitle ?? $0.name ?? $0.definitionName ?? $0.id,
                subtitle: [$0.definitionName, $0.name].compactMap { $0 }.joined(separator: " · "),
                businessKey: $0.businessKey,
                timestamp: $0.completedAt ?? $0.createdAt,
                claimable: $0.claimable,
                actionable: $0.actionable
            )
        }
        workflowInstances = wf.instances.map {
            WorkflowInstanceItem(id: $0.id, title: $0.title ?? $0.definitionName ?? $0.id, definitionName: $0.definitionName ?? "", status: $0.status, startedAt: $0.startedAt)
        }
        if let detail = wf.detail {
            let matter = detail.progress?.matter
            let protectedKeys = detail.runtimeForm?.protectedVariables ?? []
            let entries: [(String, String)] = (detail.runtimeForm?.values ?? [:]).map { key, value in
                let display = protectedKeys.contains(key) ? "••• (字段受权限保护)" : value.description.trimmingCharacters(in: CharacterSet(charactersIn: "\""))
                return (key, display)
            }
            workflowDetail = WorkflowDetailModel(
                loading: detail.loading,
                title: detail.displayTitle,
                status: matter?.status ?? detail.instance?.status ?? (detail.task?.actionable == true ? "PENDING" : "COMPLETED"),
                definitionName: matter?.definitionName ?? detail.task?.definitionName ?? detail.instance?.definitionName ?? "—",
                starterName: matter?.starterName ?? "—",
                businessKey: matter?.businessKey ?? detail.task?.businessKey ?? detail.instance?.businessKey ?? "—",
                startedAt: matter?.startedAt ?? detail.instance?.startedAt ?? detail.task?.createdAt ?? "—",
                taskId: detail.task?.id,
                instanceId: detail.activeInstanceId,
                canClaim: (detail.task?.claimable == true) && wf.permissions.canClaim,
                canApproveOrReject: (detail.task?.actionable == true) && wf.permissions.canComplete,
                canWithdraw: detail.activeInstanceId != nil && (matter?.canWithdraw == true),
                actionInFlight: detail.actionInFlight,
                formEntries: entries,
                auditEvents: detail.auditEvents.map {
                    WorkflowAuditItem(id: $0.id, actionType: $0.actionType, activityName: $0.activityName ?? $0.actionType, actorName: $0.actorName ?? "系统", comment: $0.comment, occurredAt: $0.occurredAt)
                },
                errorMessage: detail.errorMessage
            )
        } else {
            workflowDetail = nil
        }

        let an = runtime.analytics.state.value
        analyticsLoading = an.loading
        analyticsError = an.errorMessage
        analyticsDashboards = an.dashboards.map { AnalyticsDashboardItem(id: $0.id, name: $0.name) }
        activeDashboardId = an.activeDashboardId
        activeAnalyticsDateRange = an.activeDateRange.name
        analyticsDashboardTitle = an.evaluation?.name ?? ""
        analyticsEvaluatedAt = an.evaluation?.evaluatedAt ?? ""
        analyticsWidgets = (an.evaluation?.widgets ?? []).map { widget in
            let kind: AnalyticsWidgetItem.Kind = {
                switch widget.kind {
                case .kpi: return .kpi
                case .breakdown: return .breakdown
                case .trend: return .trend
                case .gauge: return .gauge
                case .alertList: return .alertList
                case .section: return .section
                default: return .unknown
                }
            }()
            let tone = SimplePointSemanticTone(rawValue: widget.tone.name) ?? .neutral
            let buckets = widget.buckets.enumerated().map { idx, b in
                AnalyticsBucketItem(
                    id: "\(widget.widgetId)-\(idx)",
                    label: b.displayLabel,
                    metricText: b.formattedValue,
                    numericValue: b.numericValue,
                    shareFraction: Double(b.shareFraction)
                )
            }
            let rows: [[(String, String)]] = widget.rows.map { row in
                widget.columns.map { col in
                    (col.label, widget.cellText(row: row, fieldId: col.fieldId, columnType: col.type))
                }
            }
            return AnalyticsWidgetItem(
                id: widget.widgetId,
                title: widget.title,
                subtitle: widget.subtitle,
                kind: kind,
                chartType: widget.chartType?.name,
                span: Int(widget.span),
                tone: tone,
                accessible: widget.accessible,
                errorReason: widget.errorReason,
                formattedValue: widget.formattedMetricValue,
                formattedTargetValue: widget.formattedTargetValue,
                targetProgressFraction: Double(widget.targetProgressFraction),
                targetPercentInt: Int(widget.targetPercentInt),
                sourceLabel: widget.sourceLabel,
                truncated: widget.truncated,
                buckets: buckets,
                alertRows: rows
            )
        }

        let ar = runtime.appRuntime.state.value
        let desc = ar.descriptor
        appRuntimePageOpen = desc != nil
        appRuntimeLoading = ar.loading
        appRuntimeTitle = (desc?.pageName.isEmpty == false ? desc?.pageName : desc?.formName) ?? ""
        appRuntimeCanCreate = desc?.capabilities.canCreate ?? false
        appRuntimeCanEdit = desc?.capabilities.canEdit ?? false
        appRuntimeError = ar.errorMessage
        if let doc = desc?.document {
            appRuntimeRecords = ar.records.map { record in
                let titleField = ar.cardConfig.titleFieldId.flatMap { doc.fieldById(fieldId: $0) }
                let titleText = titleField.map {
                    MobileFormLayoutFlattener.shared.formatRecordFieldDisplay(
                        record: record,
                        field: $0,
                        locale: activeLocale,
                        document: doc,
                        resolvedReferenceLabels: ar.resolvedReferenceLabels,
                        resolvedIdentityLabels: ar.resolvedIdentityLabels,
                        resolvedLiveValues: ar.resolvedLiveValues
                    )
                } ?? record.id
                let summaries: [(String, String)] = ar.cardConfig.summaryFieldIds.compactMap { fid in
                    guard let field = doc.fieldById(fieldId: fid) else { return nil }
                    return (
                        field.localizedLabel(locale: activeLocale),
                        MobileFormLayoutFlattener.shared.formatRecordFieldDisplay(
                            record: record,
                            field: field,
                            locale: activeLocale,
                            document: doc,
                            resolvedReferenceLabels: ar.resolvedReferenceLabels,
                            resolvedIdentityLabels: ar.resolvedIdentityLabels,
                            resolvedLiveValues: ar.resolvedLiveValues
                        )
                    )
                }
                return AppRecordSummaryItem(id: record.id, title: titleText, state: record.state.name, summaryFields: summaries)
            }
        } else {
            appRuntimeRecords = []
        }

        if let editor = ar.editor {
            appEditorOpen = true
            appEditorReadOnly = editor.readOnlyView
            appEditorLoading = editor.loading
            appEditorSubmitting = editor.submitting
            appEditorRestoredFromDraft = editor.restoredFromOfflineDraft
            appEditorError = editor.errorMessage
            appEditorTitle = editor.readOnlyView ? "查看单据" : (editor.recordId == nil ? "新增单据" : "编辑单据")
            let displayValues = editor.displayValues()
            appEditorItems = editor.renderItems.compactMap { item in
                if let group = item as? MobileRenderItemGroupHeader {
                    return AppFormRenderItemModel(id: group.key, label: group.title, placeholder: "", kind: .groupHeader)
                }
                if let disp = item as? MobileRenderItemDisplayItem {
                    if disp.component.componentType == "display.divider" {
                        return AppFormRenderItemModel(id: disp.key, label: "", placeholder: "", kind: .divider)
                    }
                    let txt = disp.safeMarkdownText ?? disp.component.description_ ?? disp.component.label ?? ""
                    return AppFormRenderItemModel(id: disp.key, label: disp.component.label ?? "", placeholder: "", kind: .display(text: txt))
                }
                if let unsup = item as? MobileRenderItemUnsupportedFallback {
                    return AppFormRenderItemModel(id: unsup.key, label: unsup.label, placeholder: "", kind: .unsupported(typeId: unsup.component.fullTypeId))
                }
                if let detailItem = item as? MobileRenderItemDetailTableItem {
                    let rows = editor.detailRows[detailItem.detail.detailId] ?? []
                    let summaries = rows.map { row in
                        detailItem.detail.fields.prefix(3).map { col in
                            let formatted = MobileFormLayoutFlattener.shared.formatFieldValueForDisplay(
                                field: col,
                                raw: row.values[col.fieldId],
                                component: nil,
                                valueLabel: nil,
                                resolvedReferenceLabels: ar.resolvedReferenceLabels,
                                resolvedIdentityLabels: ar.resolvedIdentityLabels,
                                locale: activeLocale
                            )
                            return "\(col.localizedLabel(locale: activeLocale)):\(formatted)"
                        }.joined(separator: " · ")
                    }
                    return AppFormRenderItemModel(
                        id: detailItem.key,
                        label: detailItem.detail.localizedLabel(locale: activeLocale),
                        placeholder: "",
                        kind: .detailTable(detailId: detailItem.detail.detailId, rowSummaries: summaries, editable: detailItem.editable)
                    )
                }
                if let fieldItem = item as? MobileRenderItemFieldItem {
                    let fid = fieldItem.field.fieldId
                    let val = MobileFormLayoutFlattener.shared.formatFieldValueForDisplay(
                        field: fieldItem.field,
                        raw: displayValues[fid],
                        component: fieldItem.component,
                        valueLabel: editor.valueLabels[fid],
                        resolvedReferenceLabels: ar.resolvedReferenceLabels,
                        resolvedIdentityLabels: ar.resolvedIdentityLabels,
                        locale: activeLocale
                    )
                    let displayOrRaw = (val == "—") ? "" : val
                    let issue = editor.validationIssues.first(where: { $0.targetId == fid })?.message
                    let choices = fieldItem.field.choices.map {
                        AppFieldChoiceItem(value: $0.value, label: $0.localizedLabel(locale: activeLocale))
                    }
                    return AppFormRenderItemModel(
                        id: fieldItem.key,
                        label: fieldItem.field.localizedLabel(locale: activeLocale),
                        placeholder: fieldItem.component.placeholder ?? "",
                        kind: .field(
                            fieldId: fid,
                            componentType: fieldItem.component.componentType,
                            value: displayOrRaw,
                            writable: fieldItem.policy.writable,
                            required: fieldItem.policy.required,
                            choices: choices,
                            relationId: fieldItem.field.reference?.relationId,
                            errorText: issue
                        )
                    )
                }
                return nil
            }
        } else {
            appEditorOpen = false
            appEditorItems = []
        }

        if let picker = ar.referencePicker {
            activeReferenceRelationId = picker.relationId
            activeReferenceFieldId = picker.targetFieldId
            referenceOptions = picker.options.map { AppReferenceOptionItem(id: $0.id, label: $0.label) }
        } else {
            activeReferenceRelationId = nil
            activeReferenceFieldId = nil
            referenceOptions = []
        }

        let att = runtime.attendance.state.value
        attendanceLoading = att.loading
        attendanceLocating = att.locating
        attendanceSubmitting = att.submitting
        attendanceTimeZone = att.timeZone
        attendanceError = att.errorMessage
        attendanceWorkDate = att.today?.workDate ?? ""
        attendanceGroupName = att.today?.group.name ?? ""
        if let grp = att.today?.group {
            attendanceShiftSummary = "班次 \(grp.shiftStartTime) - \(grp.shiftEndTime) · 宽限 \(grp.graceMinutes) 分钟"
            attendanceRequireFieldWorkPhoto = grp.requireFieldWorkPhoto
        } else {
            attendanceShiftSummary = "正在同步班次与围栏规则"
            attendanceRequireFieldWorkPhoto = false
        }
        attendanceHasCheckIn = att.today?.checkIn != nil
        attendanceHasFix = att.latestFix != nil || att.preflight.matchedWifiSsid != nil
        attendanceInsideRange = att.preflight.insideOfficeRange
        attendanceRequiresFieldWork = att.preflight.requiresFieldWork
        attendanceMockBlocked = att.preflight.mockBlocked
        attendancePreflightSummary = att.preflight.statusSummary
        attendancePreflightBadge = {
            if att.preflight.mockBlocked { return "虚拟定位拦截" }
            if att.preflight.matchedWifiSsid != nil { return "企业 Wi-Fi 已验证" }
            if att.preflight.insideOfficeRange { return "已进入考勤围栏" }
            if att.preflight.requiresFieldWork { return "当前超出考勤范围" }
            return "待按需获取位置"
        }()
        if let fix = att.latestFix {
            attendanceFixCoordinateText = String(
                format: "%.5f, %.5f · %@ · 精度 ±%.0fm",
                fix.latitude,
                fix.longitude,
                fix.coordinateSystem.name,
                fix.accuracyMeters
            )
        } else {
            attendanceFixCoordinateText = ""
        }
        attendanceTodayPunches = (att.today?.punches ?? []).map { p in
            let (label, tone): (String, SimplePointSemanticTone) = {
                switch p.status {
                case .normal: return ("正常", .success)
                case .late: return ("迟到", .warning)
                case .earlyLeave: return ("早退", .warning)
                case .outsideField: return ("外勤", .info)
                default: return ("疑似模拟定位", .danger)
                }
            }()
            var parts: [String] = []
            if let wifi = p.matchedWifiSsid, !wifi.isEmpty { parts.append("Wi-Fi：\(wifi)") }
            if let site = p.matchedSiteName, !site.isEmpty { parts.append("围栏：\(site)") }
            if let dist = p.distanceMeters { parts.append("距中心 \(dist.doubleValue)m") }
            return AttendancePunchItem(
                id: p.id,
                punchType: p.punchType.name,
                statusLabel: label,
                tone: tone,
                punchedAt: p.punchedAt,
                siteSummary: parts.joined(separator: " · ")
            )
        }
        attendanceMonthly = att.monthly.map { m in
            AttendanceMonthlyItem(
                yearMonth: m.yearMonth,
                punchedDays: Int(m.punchedDays),
                normalCount: Int(m.normalCount),
                lateCount: Int(m.lateCount),
                earlyLeaveCount: Int(m.earlyLeaveCount),
                fieldWorkCount: Int(m.fieldWorkCount)
            )
        }

        let ct = runtime.contacts.state.value
        contactsLoading = ct.loading
        contactsOrgEnabled = ct.capabilities?.organizationDirectoryEnabled ?? false
        contactsSharedExternalEnabled = ct.capabilities?.sharedExternalContactsEnabled ?? false
        contactsAllowExport = ct.capabilities?.allowExportToDeviceContacts ?? true
        contactsActiveSection = ct.activeSection.name
        contactsError = ct.errorMessage
        contactsOrgBreadcrumb = ct.orgBreadcrumb.map { ($0.id, $0.name) }
        contactsChildOrgs = ct.childOrgs.map {
            ContactOrgItem(id: $0.id, name: $0.name, leaderName: $0.leaderName, totalMemberCount: Int($0.totalMemberCount), hasChildren: $0.hasChildren)
        }
        contactsMembers = ct.members.map {
            ContactMemberItem(
                userId: $0.userId, name: $0.name, orgName: $0.orgName, jobTitle: $0.jobTitle,
                employeeNo: $0.employeeNo, workLocation: $0.workLocation, phone: $0.phone,
                phoneVisibility: $0.phoneVisibility.name, phoneVisible: $0.phoneVisible,
                email: $0.email, emailVisibility: $0.emailVisibility.name, emailVisible: $0.emailVisible,
                departmentLeader: $0.departmentLeader, isSelf: $0.self_, favorite: $0.favorite
            )
        }
        contactsExternal = ct.externalContacts.map {
            ContactExternalItem(
                id: $0.id, scopeType: $0.scopeType.name, name: $0.name, company: $0.company,
                department: $0.department, jobTitle: $0.jobTitle, phone: $0.phone,
                email: $0.email, groupName: $0.groupName, address: $0.address, remark: $0.remark,
                favorite: $0.favorite, editable: $0.editable
            )
        }
        contactsFavorites = ct.favorites.map {
            ContactFavoriteRowItem(
                targetType: $0.targetType.name, targetId: $0.targetId, name: $0.name,
                subtitle: $0.subtitle, phone: $0.phone, phoneVisible: $0.phoneVisible,
                email: $0.email, emailVisible: $0.emailVisible
            )
        }

        let sec = runtime.accountSecurity.state.value
        accountSecurityLoading = sec.loadingSessions || sec.loadingExternalIdentities
        accountSecurityError = sec.errorMessage
        twoFactorEnabled = runtime.userProfile.state.value.profile?.twoFactorEnabled ?? false
        userEmailVerified = runtime.userProfile.state.value.profile?.emailVerified?.boolValue ?? false
        twoFactorSetupRequired = sec.twoFactorSetupRequired
        twoFactorConfirmedRequiresRelogin = sec.twoFactorConfirmedRequiresRelogin
        twoFactorSetupSecret = sec.twoFactorSetupChallenge?.secret
        twoFactorSetupBusy = sec.twoFactorSetupBusy
        qrLoginTicket = sec.qrLoginPreview?.ticket
        qrLoginDeviceSummary = sec.qrLoginPreview?.deviceSummary
        qrLoginClientIp = sec.qrLoginPreview?.clientIp
        qrLoginSubmitting = sec.qrLoginSubmitting
        onlineSessions = sec.sessions.map {
            OnlineDeviceSessionItem(
                id: $0.id,
                sessionType: $0.sessionType,
                clientType: $0.clientType,
                deviceName: ($0.deviceName?.isEmpty == false ? $0.deviceName! : $0.clientType),
                osName: $0.osName,
                appVersion: $0.appVersion,
                ipAddress: $0.ipAddress,
                createdAt: $0.createdAt,
                lastActiveAt: $0.lastActiveAt,
                current: $0.current
            )
        }
        externalIdentities = sec.externalIdentities.map {
            ExternalIdentityItem(
                registrationId: $0.registrationId,
                displayName: ($0.displayName?.isEmpty == false ? $0.displayName! : $0.registrationId),
                preset: $0.preset,
                enabled: $0.enabled,
                linked: $0.linked,
                email: $0.email,
                lastLoginAt: $0.lastLoginAt ?? $0.linkedAt
            )
        }
    }
    #endif
}
