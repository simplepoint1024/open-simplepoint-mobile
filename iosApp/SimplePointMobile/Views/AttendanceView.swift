import Combine
import SwiftUI

struct AttendanceView: View {
    @Environment(\.spTheme) private var theme
    @Environment(\.scenePhase) private var scenePhase
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void

    @State private var punchType: String = "CHECK_IN"
    @State private var clockNow: Date = Date()
    @State private var showPrivacyAlert: Bool = false
    @State private var hasConsentedLocation: Bool = false
    @State private var lastAutoRefreshAt: Date? = nil
    @State private var showFieldWorkSheet: Bool = false
    @State private var fieldWorkReason: String = ""
    @State private var fieldWorkPhotoRef: String = ""

    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    private var serverClockText: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "HH:mm:ss"
        formatter.timeZone = TimeZone(identifier: controller.attendanceTimeZone) ?? TimeZone(identifier: "Asia/Shanghai")
        let calibrated = Date(timeIntervalSince1970: Double(controller.calibratedServerNowEpochMs()) / 1000.0)
        return formatter.string(from: calibrated)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    if controller.attendanceLoading || controller.attendanceLocating || controller.attendanceSubmitting {
                        ProgressView().frame(maxWidth: .infinity)
                    }

                    if let error = controller.attendanceError, !error.isEmpty {
                        SimplePointErrorBanner(message: error)
                    }

                    // Shift & Server-Calibrated Check-In Card
                    SimplePointCard {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(controller.attendanceGroupName.isEmpty ? "考勤组同步中..." : controller.attendanceGroupName)
                                    .font(.headline)
                                    .foregroundStyle(theme.palette.onSurface)
                                Text(controller.attendanceShiftSummary)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            Spacer()
                            SimplePointStatusBadge(label: controller.attendanceWorkDate.isEmpty ? "今日" : controller.attendanceWorkDate, tone: .primary)
                        }

                        Picker("打卡类型", selection: $punchType) {
                            Text("上班打卡").tag("CHECK_IN")
                            Text("下班打卡").tag("CHECK_OUT")
                        }
                        .pickerStyle(.segmented)
                        .padding(.vertical, 8)

                        HStack {
                            Spacer()
                            Button {
                                if !controller.attendanceHasFix {
                                    if hasConsentedLocation {
                                        Task {
                                            await controller.captureAttendanceLocation()
                                            lastAutoRefreshAt = Date()
                                        }
                                    } else {
                                        showPrivacyAlert = true
                                    }
                                } else if controller.attendanceRequiresFieldWork {
                                    showFieldWorkSheet = true
                                } else {
                                    Task {
                                        await controller.submitAttendancePunch(
                                            punchType: punchType,
                                            fieldWork: false,
                                            reason: nil,
                                            photoAttachmentId: nil
                                        )
                                    }
                                }
                            } label: {
                                VStack(spacing: 4) {
                                    Text(primaryActionLabel)
                                        .font(.headline.weight(.bold))
                                    Text(serverClockText)
                                        .font(.title2.monospacedDigit().weight(.semibold))
                                    Text("服务端授时")
                                        .font(.caption2)
                                        .opacity(0.85)
                                }
                                .foregroundStyle(theme.palette.onPrimary)
                                .frame(width: 152, height: 152)
                                .background(primaryActionColor)
                                .clipShape(Circle())
                            }
                            .disabled(controller.attendanceSubmitting || controller.attendanceMockBlocked)
                            Spacer()
                        }
                        .padding(.vertical, 6)

                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                HStack(spacing: 6) {
                                    SimplePointStatusBadge(label: controller.attendancePreflightBadge, tone: preflightTone)
                                    Circle()
                                        .fill(controller.attendanceInsideRange ? Color.green : theme.palette.primary)
                                        .frame(width: 7, height: 7)
                                    Text(autoRefreshStatusLabel)
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                Text(controller.attendancePreflightSummary)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            Spacer()
                            Button {
                                if hasConsentedLocation || controller.attendanceHasFix {
                                    Task {
                                        await controller.captureAttendanceLocation()
                                        lastAutoRefreshAt = Date()
                                    }
                                } else {
                                    showPrivacyAlert = true
                                }
                            } label: {
                                Image(systemName: "location.fill")
                                    .font(.callout)
                                    .foregroundStyle(theme.palette.primary)
                            }
                            .disabled(controller.attendanceLocating)
                        }

                        if !controller.attendanceFixCoordinateText.isEmpty {
                            Text(controller.attendanceFixCoordinateText)
                                .font(.caption2.monospaced())
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                    }

                    // Today's Punch Timeline
                    Text("今日打卡记录")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)

                    if controller.attendanceTodayPunches.isEmpty {
                        SimplePointEmptyState(
                            title: "今日暂无打卡记录",
                            subtitle: "点击上方圆环按需获取定位并完成打卡",
                            systemImage: "clock"
                        )
                    } else {
                        ForEach(controller.attendanceTodayPunches) { punch in
                            SimplePointCard {
                                HStack {
                                    Text(punch.punchType == "CHECK_IN" ? "上班打卡" : "下班打卡")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                    Spacer()
                                    SimplePointStatusBadge(label: punch.statusLabel, tone: punch.tone)
                                }
                                Text("服务端时间：\(punch.punchedAt)")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurface)
                                if !punch.siteSummary.isEmpty {
                                    Text(punch.siteSummary)
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // Monthly Summary
                    HStack {
                        Text("月度考勤统计")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                        Spacer()
                        Button(controller.attendanceMonthly == nil ? "加载本月统计" : "刷新统计") {
                            Task { await controller.loadMonthlyAttendance() }
                        }
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                    }

                    if let monthly = controller.attendanceMonthly {
                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                            SimplePointMetricTile(label: "出勤天数 (\(monthly.yearMonth))", value: "\(monthly.punchedDays)", tone: .primary)
                            SimplePointMetricTile(label: "正常打卡", value: "\(monthly.normalCount)", tone: .success)
                            SimplePointMetricTile(label: "迟到 / 早退", value: "\(monthly.lateCount) / \(monthly.earlyLeaveCount)", tone: (monthly.lateCount + monthly.earlyLeaveCount) > 0 ? .warning : .neutral)
                            SimplePointMetricTile(label: "外勤打卡", value: "\(monthly.fieldWorkCount)", tone: .info)
                        }
                    }
                }
                .padding(16)
            }
            .background(theme.palette.workspace.ignoresSafeArea())
            .navigationTitle("考勤打卡")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await controller.refreshAttendance() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                }
            }
            .refreshable {
                await controller.refreshAttendance()
                if hasConsentedLocation || controller.attendanceHasFix {
                    await controller.captureAttendanceLocation()
                    lastAutoRefreshAt = Date()
                }
            }
            .onReceive(timer) { now in
                clockNow = now
            }
            .onAppear {
                if controller.attendanceHasCheckIn {
                    punchType = "CHECK_OUT"
                }
                if controller.attendanceHasFix {
                    hasConsentedLocation = true
                }
            }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active {
                    Task {
                        await controller.refreshAttendance()
                        if hasConsentedLocation || controller.attendanceHasFix {
                            await controller.captureAttendanceLocation()
                            lastAutoRefreshAt = Date()
                        }
                    }
                }
            }
            .task {
                await controller.refreshAttendance()
                if hasConsentedLocation || controller.attendanceHasFix {
                    await controller.captureAttendanceLocation()
                    lastAutoRefreshAt = Date()
                }
                while !Task.isCancelled {
                    let intervalNs: UInt64 = controller.attendanceInsideRange ? 20_000_000_000 : 8_000_000_000
                    try? await Task.sleep(nanoseconds: intervalNs)
                    if Task.isCancelled { break }
                    if scenePhase == .active && !controller.attendanceSubmitting && !controller.attendanceLocating && (hasConsentedLocation || controller.attendanceHasFix) {
                        await controller.captureAttendanceLocation()
                        lastAutoRefreshAt = Date()
                    }
                }
            }
            .alert("按需获取前台定位说明", isPresented: $showPrivacyAlert) {
                Button("继续获取定位") {
                    hasConsentedLocation = true
                    Task {
                        await controller.captureAttendanceLocation()
                        lastAutoRefreshAt = Date()
                    }
                }
                Button("取消", role: .cancel) {}
            } message: {
                Text("SimplePoint 仅在您点击打卡或刷新定位时使用一次前台位置（When In Use），不进行后台持续定位，并检测系统模拟定位状态。")
            }
            .sheet(isPresented: $showFieldWorkSheet) {
                NavigationStack {
                    Form {
                        Section("定位范围提示") {
                            Text(controller.attendancePreflightSummary)
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        Section("外勤申报") {
                            TextField("外勤事由（必填）", text: $fieldWorkReason)
                            if controller.attendanceRequireFieldWorkPhoto {
                                TextField("现场防翻拍照片附件编号（必填）", text: $fieldWorkPhotoRef)
                                SimplePointStatusBadge(label: "仅限现场拍摄 + 时间/位置水印", tone: .info)
                            }
                        }
                    }
                    .navigationTitle("外勤打卡")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("取消") { showFieldWorkSheet = false }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("提交") {
                                showFieldWorkSheet = false
                                Task {
                                    await controller.submitAttendancePunch(
                                        punchType: punchType,
                                        fieldWork: true,
                                        reason: fieldWorkReason,
                                        photoAttachmentId: fieldWorkPhotoRef.isEmpty ? nil : fieldWorkPhotoRef
                                    )
                                }
                            }
                            .disabled(fieldWorkReason.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || (controller.attendanceRequireFieldWorkPhoto && fieldWorkPhotoRef.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty))
                        }
                    }
                }
                .presentationDetents([.medium])
            }
        }
    }

    private var autoRefreshStatusLabel: String {
        if controller.attendanceLocating { return "自动定位中..." }
        guard let last = lastAutoRefreshAt else {
            return hasConsentedLocation || controller.attendanceHasFix ? "自动刷新" : "点击授权定位"
        }
        let sec = max(0, Int(clockNow.timeIntervalSince(last)))
        return sec < 5 ? "自动刷新 · 刚刚更新" : "自动刷新 · \(sec)秒前"
    }

    private var primaryActionLabel: String {
        if controller.attendanceSubmitting { return "提交中..." }
        if controller.attendanceMockBlocked { return "模拟定位禁用" }
        if !controller.attendanceHasFix { return "定位并打卡" }
        if controller.attendanceRequiresFieldWork { return "外勤打卡" }
        return punchType == "CHECK_IN" ? "上班打卡" : "下班打卡"
    }

    private var primaryActionColor: Color {
        if controller.attendanceMockBlocked { return theme.palette.error }
        if controller.attendanceRequiresFieldWork { return Color.orange }
        return theme.palette.primary
    }

    private var preflightTone: SimplePointSemanticTone {
        if controller.attendanceMockBlocked { return .danger }
        if controller.attendanceInsideRange { return .success }
        if controller.attendanceRequiresFieldWork { return .warning }
        return .info
    }
}
