import SwiftUI
import UniformTypeIdentifiers

struct InvoiceWalletView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void

    @State private var selectedScope: String = "MINE"
    @State private var searchText: String = ""
    @State private var showFileImporter: Bool = false
    @State private var showManualEntrySheet: Bool = false
    @State private var sharingInvoice: InvoiceListItem? = nil
    @State private var tracingInvoice: InvoiceListItem? = nil

    private static let supportedInvoiceTypes: [UTType] = {
        var types: [UTType] = [.pdf, .xml, .image, .data]
        if let ofd = UTType(filenameExtension: "ofd") {
            types.append(ofd)
        }
        return types
    }()

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Scope Segmented Tabs
                Picker("票夹范围", selection: $selectedScope) {
                    Text("我的票夹").tag("MINE")
                    Text("同事共享").tag("SHARED")
                    Text("企业池").tag("POOL")
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(theme.palette.surface)
                .onChange(of: selectedScope) { _, next in
                    Task { await controller.loadInvoiceWallet(scope: next, keyword: searchText) }
                }

                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        if controller.invoiceLoading || controller.invoiceUploading || controller.invoiceSubmitting {
                            ProgressView().frame(maxWidth: .infinity)
                        }

                        // Summary Header
                        if let sum = controller.invoiceSummary {
                            HStack(spacing: 8) {
                                SimplePointMetricTile(
                                    label: "可用票数",
                                    value: "\(sum.availableCount)",
                                    tone: .primary
                                )
                                SimplePointMetricTile(
                                    label: "剩余可报销",
                                    value: String(format: "¥%.2f", sum.ownAvailableGross),
                                    tone: .success
                                )
                                SimplePointMetricTile(
                                    label: "他人共享",
                                    value: "\(sum.sharedWithMeCount)",
                                    tone: .info
                                )
                            }
                        }

                        // Quick Actions Row
                        HStack(spacing: 10) {
                            Button {
                                showFileImporter = true
                            } label: {
                                Label(controller.invoiceUploading ? "解析中…" : "导入文件 (PDF/XML/OFD/图)", systemImage: "doc.badge.plus")
                                    .font(.caption.weight(.semibold))
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                            }
                            .buttonStyle(.borderedProminent)
                            .disabled(controller.invoiceUploading)

                            Button {
                                showManualEntrySheet = true
                            } label: {
                                Label("手工录票", systemImage: "square.and.pencil")
                                    .font(.caption.weight(.semibold))
                                    .padding(.vertical, 10)
                                    .padding(.horizontal, 12)
                            }
                            .buttonStyle(.bordered)
                        }

                        // Search Bar
                        HStack(spacing: 8) {
                            Image(systemName: "magnifyingglass")
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                            TextField("搜索票号、销方名称或备注", text: $searchText)
                                .textInputAutocapitalization(.never)
                                .onSubmit {
                                    Task { await controller.loadInvoiceWallet(scope: selectedScope, keyword: searchText) }
                                }
                            if !searchText.isEmpty {
                                Button {
                                    searchText = ""
                                    Task { await controller.loadInvoiceWallet(scope: selectedScope, keyword: "") }
                                } label: {
                                    Image(systemName: "xmark.circle.fill")
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                        }
                        .padding(10)
                        .background(theme.palette.surface)
                        .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))

                        if let status = controller.invoiceStatusMessage, !status.isEmpty {
                            SimplePointCard {
                                HStack(spacing: 8) {
                                    Image(systemName: "checkmark.circle.fill")
                                        .foregroundStyle(.green)
                                    Text(status)
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurface)
                                    Spacer()
                                    Button {
                                        controller.clearInvoiceFeedback()
                                    } label: {
                                        Image(systemName: "xmark")
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        if let err = controller.invoiceError, !err.isEmpty {
                            SimplePointErrorBanner(message: err)
                        }

                        if !controller.invoiceLoading && controller.invoiceItems.isEmpty {
                            SimplePointEmptyState(
                                title: "暂无可用发票",
                                subtitle: "点击上方“导入文件”上传数电 PDF/XML/OFD 或图片，或点击“手工录票”",
                                systemImage: "doc.text.magnifyingglass"
                            )
                        } else {
                            let items = controller.invoiceItems
                            let prefetchThreshold = max(0, items.count - 4)
                            ForEach(Array(items.enumerated()), id: \.element.id) { index, invoice in
                                invoiceCard(invoice)
                                    .onAppear {
                                        if index >= prefetchThreshold,
                                           controller.invoiceHasMore,
                                           !controller.invoiceLoading,
                                           !controller.invoiceLoadingMore,
                                           controller.invoiceLoadMoreError == nil {
                                            Task { await controller.loadMoreInvoiceWallet() }
                                        }
                                    }
                            }

                            // Pagination Footer
                            if controller.invoiceLoadingMore {
                                HStack(spacing: 8) {
                                    Spacer()
                                    ProgressView()
                                    Text("正在加载更多…")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                    Spacer()
                                }
                                .padding(.vertical, 8)
                            } else if let err = controller.invoiceLoadMoreError, !err.isEmpty {
                                Button {
                                    Task { await controller.loadMoreInvoiceWallet() }
                                } label: {
                                    Text("\(err) · 点击重试")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.error)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 8)
                                }
                            } else if controller.invoiceHasMore {
                                Button {
                                    Task { await controller.loadMoreInvoiceWallet() }
                                } label: {
                                    Text("加载更多")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.primary)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 8)
                                }
                            } else if !items.isEmpty {
                                Text("已加载全部 \(max(controller.invoiceTotalElements, Int64(items.count))) 张发票")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                    .frame(maxWidth: .infinity, alignment: .center)
                                    .padding(.vertical, 6)
                            }
                        }
                    }
                    .padding(16)
                }
                .background(theme.palette.workspace)
                .refreshable {
                    await controller.refreshInvoiceWallet()
                }
            }
            .navigationTitle("我的票夹")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await controller.refreshInvoiceWallet() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                }
            }
            .fileImporter(
                isPresented: $showFileImporter,
                allowedContentTypes: Self.supportedInvoiceTypes,
                allowsMultipleSelection: false
            ) { result in
                guard case .success(let urls) = result, let url = urls.first else { return }
                let scoped = url.startAccessingSecurityScopedResource()
                defer { if scoped { url.stopAccessingSecurityScopedResource() } }
                guard let data = try? Data(contentsOf: url) else { return }
                let mime = Self.mimeType(for: url)
                let fileName = url.lastPathComponent
                Task {
                    await controller.uploadInvoiceFile(data: data, fileName: fileName, mimeType: mime)
                }
            }
            .sheet(isPresented: $showManualEntrySheet) {
                InvoiceManualEntrySheetView(controller: controller) {
                    showManualEntrySheet = false
                }
            }
            .sheet(item: $sharingInvoice) { inv in
                InvoiceShareSheetView(controller: controller, invoice: inv) {
                    sharingInvoice = nil
                }
            }
            .sheet(item: $tracingInvoice) { inv in
                InvoiceTraceSheetView(controller: controller, invoice: inv) {
                    tracingInvoice = nil
                }
            }
        }
    }

    @ViewBuilder
    private func invoiceCard(_ invoice: InvoiceListItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 6) {
                            SimplePointStatusBadge(label: invoice.categoryLabel, tone: .primary)
                            if invoice.activeShareCount > 0 {
                                SimplePointStatusBadge(label: "已共享 \(invoice.activeShareCount)", tone: .info)
                            }
                        }
                        Text(invoice.sellerName)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                            .lineLimit(1)
                        Text([invoice.invoiceNo.isEmpty ? nil : "票号 \(invoice.invoiceNo)", invoice.issueDate].compactMap { $0 }.joined(separator: " · "))
                            .font(.caption2)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                            .lineLimit(1)
                    }
                    Spacer()
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(String(format: "¥%.2f", invoice.totalAmount))
                            .font(.headline)
                            .foregroundStyle(theme.palette.onSurface)
                        Text(String(format: "剩余 ¥%.2f", invoice.availableGross))
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(invoice.availableGross > 0 ? theme.palette.primary : theme.palette.onSurfaceVariant)
                    }
                }

                ProgressView(value: invoice.remainingFraction)
                    .tint(invoice.hasAvailableQuota ? theme.palette.primary : theme.palette.onSurfaceVariant)

                HStack(spacing: 6) {
                    SimplePointStatusBadge(label: "真伪:\(invoice.verifyLampLabel)", tone: invoice.verifyLampTone)
                    SimplePointStatusBadge(label: "抬头:\(invoice.buyerLampLabel)", tone: invoice.buyerLampTone)
                    SimplePointStatusBadge(label: "复用:\(invoice.reuseLampLabel)", tone: invoice.reuseLampTone)
                }

                Divider()

                HStack {
                    Button {
                        Task { await controller.verifyInvoice(invoiceId: invoice.id) }
                    } label: {
                        if controller.invoiceVerifyingId == invoice.id {
                            ProgressView().controlSize(.small)
                        } else {
                            Label("验真", systemImage: "checkmark.shield")
                                .font(.caption.weight(.medium))
                        }
                    }
                    .disabled(controller.invoiceVerifyingId == invoice.id)

                    Spacer()

                    if invoice.canShare {
                        Button {
                            sharingInvoice = invoice
                            Task { await controller.loadInvoiceShares(invoiceId: invoice.id) }
                        } label: {
                            Label("分享", systemImage: "square.and.arrow.up")
                                .font(.caption.weight(.medium))
                        }
                        Spacer()
                    }

                    Button {
                        tracingInvoice = invoice
                        Task { await controller.loadInvoiceTrace(invoiceId: invoice.id) }
                    } label: {
                        Label("整票去向", systemImage: "clock.arrow.circlepath")
                            .font(.caption.weight(.medium))
                    }
                }
            }
        }
    }

    private static func mimeType(for url: URL) -> String {
        switch url.pathExtension.lowercased() {
        case "pdf": return "application/pdf"
        case "xml": return "application/xml"
        case "ofd": return "application/ofd"
        case "png": return "image/png"
        case "jpg", "jpeg": return "image/jpeg"
        default: return "application/octet-stream"
        }
    }
}

private struct InvoiceManualEntrySheetView: View {
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void

    @State private var categoryCode: String = "DIGITAL_VAT_NORMAL"
    @State private var invoiceNo: String = ""
    @State private var sellerName: String = ""
    @State private var buyerName: String = ""
    @State private var issueDate: String = ""
    @State private var totalAmount: String = ""
    @State private var taxAmount: String = ""
    @State private var remark: String = ""
    @State private var autoVerify: Bool = true

    var body: some View {
        NavigationStack {
            Form {
                Picker("发票类型", selection: $categoryCode) {
                    Text("数电专票").tag("DIGITAL_VAT_SPECIAL")
                    Text("数电普票").tag("DIGITAL_VAT_NORMAL")
                    Text("铁路电子客票").tag("RAIL")
                    Text("航空行程单").tag("AIR")
                    Text("定额发票").tag("QUOTA")
                    Text("其他").tag("OTHER")
                }
                TextField("发票号码 *", text: $invoiceNo)
                TextField("价税合计（元）*", text: $totalAmount)
                    .keyboardType(.decimalPad)
                TextField("税额（可选）", text: $taxAmount)
                    .keyboardType(.decimalPad)
                TextField("开票日期 (YYYY-MM-DD)", text: $issueDate)
                TextField("销方名称", text: $sellerName)
                TextField("购方抬头（可选）", text: $buyerName)
                TextField("备注", text: $remark)
                Toggle("入夹后自动触发验真", isOn: $autoVerify)
            }
            .navigationTitle("手工录票")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消", action: onClose)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        guard let gross = Double(totalAmount.trimmingCharacters(in: .whitespaces)), gross > 0 else { return }
                        let tax = Double(taxAmount.trimmingCharacters(in: .whitespaces))
                        Task {
                            let ok = await controller.createManualInvoice(
                                categoryCode: categoryCode,
                                invoiceNo: invoiceNo.trimmingCharacters(in: .whitespaces),
                                sellerName: sellerName.isEmpty ? nil : sellerName,
                                buyerName: buyerName.isEmpty ? nil : buyerName,
                                issueDate: issueDate.isEmpty ? nil : issueDate,
                                totalAmount: gross,
                                taxAmount: tax,
                                remark: remark.isEmpty ? nil : remark,
                                autoVerify: autoVerify
                            )
                            if ok { onClose() }
                        }
                    }
                    .disabled(controller.invoiceSubmitting || invoiceNo.trimmingCharacters(in: .whitespaces).isEmpty || (Double(totalAmount) ?? 0) <= 0)
                }
            }
        }
        .presentationDetents([.large])
    }
}

private struct InvoiceShareSheetView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let invoice: InvoiceListItem
    let onClose: () -> Void

    @State private var targetType: String = "USER"
    @State private var targetId: String = ""
    @State private var targetName: String = ""
    @State private var maxShareText: String = ""

    var body: some View {
        NavigationStack {
            List {
                Section("新增共享授权") {
                    Picker("对象类型", selection: $targetType) {
                        Text("指定同事").tag("USER")
                        Text("指定部门").tag("DEPARTMENT")
                        Text("企业池").tag("TENANT_POOL")
                    }
                    .pickerStyle(.segmented)
                    if targetType != "TENANT_POOL" {
                        TextField(targetType == "USER" ? "同事账号 / 用户ID *" : "部门ID *", text: $targetId)
                        TextField("显示名称（可选）", text: $targetName)
                    }
                    TextField("最大共享金额（可选，留空不限）", text: $maxShareText)
                        .keyboardType(.decimalPad)
                    Button("确认分享") {
                        let cap = Double(maxShareText.trimmingCharacters(in: .whitespaces))
                        let tid = targetType == "TENANT_POOL" ? nil : targetId.trimmingCharacters(in: .whitespaces)
                        let tname = targetName.trimmingCharacters(in: .whitespaces)
                        Task {
                            await controller.shareInvoice(
                                invoiceId: invoice.id,
                                targetType: targetType,
                                targetId: tid,
                                targetName: tname.isEmpty ? nil : tname,
                                maxShareGross: cap
                            )
                            targetId = ""
                            targetName = ""
                            maxShareText = ""
                        }
                    }
                    .disabled(controller.invoiceSubmitting || (targetType != "TENANT_POOL" && targetId.trimmingCharacters(in: .whitespaces).isEmpty))
                }

                Section("已授权记录") {
                    if controller.invoiceSharesLoading {
                        ProgressView()
                    } else if controller.invoiceShares.isEmpty {
                        Text("暂未共享给其他同事或部门")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    } else {
                        ForEach(controller.invoiceShares) { grant in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(grant.targetLabel).font(.subheadline.weight(.medium))
                                    let cap = grant.maxShareGross.map { String(format: "上限 ¥%.2f", $0) } ?? "全部剩余额度"
                                    Text("\(grant.targetType) · \(cap)")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                Spacer()
                                SimplePointStatusBadge(label: grant.active ? "生效中" : "已撤回", tone: grant.active ? .success : .neutral)
                                if grant.active {
                                    Button("撤回", role: .destructive) {
                                        Task { await controller.revokeInvoiceShare(invoiceId: invoice.id, grantId: grant.id) }
                                    }
                                    .font(.caption)
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("分享发票")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭", action: onClose)
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

private struct InvoiceTraceSheetView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let invoice: InvoiceListItem
    let onClose: () -> Void

    var body: some View {
        NavigationStack {
            List {
                if controller.invoiceTraceLoading {
                    ProgressView()
                } else if let trace = controller.invoiceTrace {
                    Section("账目守恒概览") {
                        HStack {
                            Text(trace.invoiceSeller)
                                .font(.subheadline.weight(.semibold))
                            Spacer()
                            SimplePointStatusBadge(label: trace.balanced ? "账目守恒" : "存在差异", tone: trace.balanced ? .success : .danger)
                        }
                        if !trace.balanceSummary.isEmpty {
                            Text(trace.balanceSummary)
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        HStack {
                            Text(String(format: "已核销 ¥%.2f", trace.consumedTotal)).font(.caption)
                            Spacer()
                            Text(String(format: "预占 ¥%.2f", trace.reservedTotal)).font(.caption)
                            Spacer()
                            Text(String(format: "剩余 ¥%.2f", trace.availableTotal)).font(.caption.weight(.semibold))
                        }
                    }

                    Section("关联单据与分摊明细 (\(trace.allocations.count))") {
                        if trace.allocations.isEmpty {
                            Text("该发票尚未关联任何报销或付款单据")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        } else {
                            ForEach(trace.allocations) { row in
                                VStack(alignment: .leading, spacing: 4) {
                                    HStack {
                                        Text("单据 \(row.sourceRecordId)").font(.subheadline.weight(.medium))
                                        Spacer()
                                        SimplePointStatusBadge(label: row.status, tone: .fromStatus(row.status))
                                    }
                                    Text(String(format: "分摊 ¥%.2f · 计入费用 ¥%.2f · 进项税 ¥%.2f", row.allocatedGross, row.expenseBookAmount, row.deductibleTaxAmount))
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("整票去向溯源")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭", action: onClose)
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

// MARK: - Embedded `field.invoice@1` Picker & Split Sheet for AppRuntimeFormView

struct InvoicePickerSheetView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let fieldId: String
    let title: String
    let onClose: () -> Void

    @State private var scope: String = "MINE"
    @State private var keyword: String = ""
    @State private var selectedIds: Set<String> = []
    @State private var splitModes: [String: String] = [:] // FULL | BY_LINE | BY_AMOUNT
    @State private var selectedLinesByInvoice: [String: Set<String>] = [:]
    @State private var partialAmountByInvoice: [String: String] = [:]
    @State private var showFileImporter: Bool = false

    private func buildCurrentDraftItems() -> [InvoiceSplitDraftInput] {
        var result: [InvoiceSplitDraftInput] = []
        for inv in controller.invoiceItems where selectedIds.contains(inv.id) {
            let mode = splitModes[inv.id] ?? "FULL"
            switch mode {
            case "BY_LINE":
                let chosen = selectedLinesByInvoice[inv.id] ?? Set(inv.lines.map(\.id))
                for line in inv.lines where chosen.contains(line.id) && line.availableGross > 0 {
                    result.append(InvoiceSplitDraftInput(
                        invoiceId: inv.id,
                        invoiceLineId: line.id,
                        splitMode: "BY_LINE",
                        requestedGross: line.availableGross
                    ))
                }
            case "BY_AMOUNT":
                let amt = min(max(Double(partialAmountByInvoice[inv.id] ?? "") ?? 0, 0), inv.availableGross)
                if amt > 0 {
                    result.append(InvoiceSplitDraftInput(
                        invoiceId: inv.id,
                        invoiceLineId: nil,
                        splitMode: "BY_AMOUNT",
                        requestedGross: amt
                    ))
                }
            default:
                result.append(InvoiceSplitDraftInput(
                    invoiceId: inv.id,
                    invoiceLineId: nil,
                    splitMode: "FULL",
                    requestedGross: inv.availableGross
                ))
            }
        }
        return result
    }

    private func triggerPreview() {
        let items = buildCurrentDraftItems()
        Task {
            if items.isEmpty {
                controller.clearInvoicePreview()
            } else {
                await controller.previewInvoiceSplit(items: items)
            }
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("来源", selection: $scope) {
                    Text("我的票夹").tag("MINE")
                    Text("同事共享").tag("SHARED")
                    Text("企业池").tag("POOL")
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .onChange(of: scope) { _, next in
                    Task { await controller.loadInvoiceWallet(scope: next, keyword: keyword) }
                }

                HStack(spacing: 8) {
                    TextField("搜索票号或销方", text: $keyword)
                        .textFieldStyle(.roundedBorder)
                        .onSubmit {
                            Task { await controller.loadInvoiceWallet(scope: scope, keyword: keyword) }
                        }
                    Button {
                        showFileImporter = true
                    } label: {
                        Label("传票", systemImage: "doc.badge.plus")
                            .font(.caption.weight(.medium))
                    }
                    .buttonStyle(.bordered)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 8)

                List {
                    let items = controller.invoiceItems
                    let threshold = max(0, items.count - 4)
                    ForEach(Array(items.enumerated()), id: \.element.id) { index, inv in
                        let isSelected = selectedIds.contains(inv.id)
                        VStack(alignment: .leading, spacing: 8) {
                            Button {
                                guard inv.hasAvailableQuota || isSelected else { return }
                                if isSelected {
                                    selectedIds.remove(inv.id)
                                } else {
                                    selectedIds.insert(inv.id)
                                    splitModes[inv.id] = "FULL"
                                    selectedLinesByInvoice[inv.id] = Set(inv.lines.filter { $0.availableGross > 0 }.map(\.id))
                                    partialAmountByInvoice[inv.id] = String(format: "%.2f", inv.availableGross)
                                }
                                triggerPreview()
                            } label: {
                                HStack {
                                    Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                                        .foregroundStyle(isSelected ? theme.palette.primary : theme.palette.onSurfaceVariant)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(inv.sellerName)
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                        Text("\(inv.categoryLabel) · \(inv.invoiceNo)")
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                    Spacer()
                                    Text(String(format: "余 ¥%.2f", inv.availableGross))
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(theme.palette.primary)
                                }
                            }
                            .buttonStyle(.plain)

                            if isSelected {
                                Picker("拆分方式", selection: Binding(
                                    get: { splitModes[inv.id] ?? "FULL" },
                                    set: {
                                        splitModes[inv.id] = $0
                                        triggerPreview()
                                    }
                                )) {
                                    Text("整票报销").tag("FULL")
                                    if !inv.lines.isEmpty {
                                        Text("按明细行").tag("BY_LINE")
                                    }
                                    Text("部分金额").tag("BY_AMOUNT")
                                }
                                .pickerStyle(.segmented)

                                let mode = splitModes[inv.id] ?? "FULL"
                                if mode == "BY_LINE" {
                                    ForEach(inv.lines) { line in
                                        let lineChecked = (selectedLinesByInvoice[inv.id] ?? []).contains(line.id)
                                        Button {
                                            var cur = selectedLinesByInvoice[inv.id] ?? []
                                            if lineChecked { cur.remove(line.id) } else { cur.insert(line.id) }
                                            selectedLinesByInvoice[inv.id] = cur
                                            triggerPreview()
                                        } label: {
                                            HStack {
                                                Image(systemName: lineChecked ? "checkmark.square.fill" : "square")
                                                    .foregroundStyle(lineChecked ? theme.palette.primary : theme.palette.onSurfaceVariant)
                                                Text(line.goodsName).font(.caption)
                                                Spacer()
                                                Text(String(format: "¥%.2f", line.availableGross)).font(.caption.weight(.medium))
                                            }
                                        }
                                        .buttonStyle(.plain)
                                    }
                                } else if mode == "BY_AMOUNT" {
                                    TextField("输入本次报销金额", text: Binding(
                                        get: { partialAmountByInvoice[inv.id] ?? "" },
                                        set: {
                                            partialAmountByInvoice[inv.id] = $0
                                            triggerPreview()
                                        }
                                    ))
                                    .keyboardType(.decimalPad)
                                    .textFieldStyle(.roundedBorder)
                                }
                            }
                        }
                        .onAppear {
                            if index >= threshold, controller.invoiceHasMore, !controller.invoiceLoading, !controller.invoiceLoadingMore {
                                Task { await controller.loadMoreInvoiceWallet() }
                            }
                        }
                    }
                }

                // Live Preview Summary Bar
                VStack(alignment: .leading, spacing: 6) {
                    if let preview = controller.invoicePreview {
                        HStack {
                            Text(String(format: "含税合计 ¥%.2f", preview.grossTotal))
                                .font(.subheadline.weight(.semibold))
                            Spacer()
                            if controller.invoicePreviewLoading {
                                ProgressView().controlSize(.small)
                            }
                        }
                        Text(String(format: "计入费用/预算 ¥%.2f · 可抵扣进项税 ¥%.2f", preview.expenseBookTotal, preview.deductibleTaxTotal))
                            .font(.caption)
                            .foregroundStyle(theme.palette.primary)
                        if let warn = preview.warningMessage, !warn.isEmpty {
                            Text(warn)
                                .font(.caption2)
                                .foregroundStyle(preview.blocked ? theme.palette.error : .orange)
                        }
                    }
                    Button {
                        let items = buildCurrentDraftItems()
                        controller.confirmInvoiceFieldSelection(fieldId: fieldId, items: items)
                        onClose()
                    } label: {
                        Text("确认选用 (\(selectedIds.count) 张)")
                            .fontWeight(.semibold)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(buildCurrentDraftItems().isEmpty || controller.invoicePreviewLoading || (controller.invoicePreview?.blocked == true))
                }
                .padding(14)
                .background(theme.palette.surface)
            }
            .navigationTitle(title.isEmpty ? "从票夹选票" : title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") {
                        controller.clearInvoicePreview()
                        onClose()
                    }
                }
            }
            .task {
                controller.clearInvoicePreview()
                await controller.loadInvoiceWallet(scope: "MINE", keyword: "")
            }
            .fileImporter(
                isPresented: $showFileImporter,
                allowedContentTypes: [.pdf, .xml, .image, .data],
                allowsMultipleSelection: false
            ) { result in
                guard case .success(let urls) = result, let url = urls.first else { return }
                let scoped = url.startAccessingSecurityScopedResource()
                defer { if scoped { url.stopAccessingSecurityScopedResource() } }
                guard let data = try? Data(contentsOf: url) else { return }
                Task {
                    await controller.uploadInvoiceFile(data: data, fileName: url.lastPathComponent, mimeType: "application/octet-stream")
                }
            }
        }
        .presentationDetents([.large])
    }
}
