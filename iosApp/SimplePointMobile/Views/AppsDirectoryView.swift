import SwiftUI

private struct AppMenuSubGroupModel: Identifiable {
    let id: String
    let title: String?
    let entries: [PublishedAppItem]
}

private struct AppMenuGroupModel: Identifiable {
    let id: String
    let title: String
    let subGroups: [AppMenuSubGroupModel]
    var totalCount: Int { subGroups.reduce(0) { $0 + $1.entries.count } }
}

struct AppsDirectoryView: View {
    @Environment(\.spTheme) private var theme
    let apps: [PublishedAppItem]
    var hasContentAccess: Bool = false
    var hasAiAccess: Bool = false
    var onOpenContentCenter: (ContentCategoryTab) -> Void = { _ in }
    var onOpenAiAssistant: () -> Void = {}
    let onOpenPage: (String, String) -> Void

    @State private var keyword: String = ""

    private let gridColumns = Array(repeating: GridItem(.flexible(), spacing: 8, alignment: .top), count: 4)

    private var filteredApps: [PublishedAppItem] {
        let trimmed = keyword.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return apps }
        return apps.filter { item in
            item.title.localizedCaseInsensitiveContains(trimmed)
                || item.groupTitle.localizedCaseInsensitiveContains(trimmed)
                || item.menuHierarchy.contains { $0.localizedCaseInsensitiveContains(trimmed) }
        }
    }

    private var menuGroups: [AppMenuGroupModel] {
        var topOrder: [String] = []
        var bucket: [String: (subOrder: [String], subs: [String: [PublishedAppItem]], direct: [PublishedAppItem])] = [:]

        for item in filteredApps {
            let hierarchy = item.menuHierarchy.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
            let top = hierarchy.first ?? (item.groupTitle.isEmpty ? "业务应用" : item.groupTitle)
            let sub: String? = hierarchy.count > 1 ? hierarchy.dropFirst().joined(separator: " / ") : nil

            if bucket[top] == nil {
                topOrder.append(top)
                bucket[top] = ([], [:], [])
            }
            if let subTitle = sub {
                if bucket[top]!.subs[subTitle] == nil {
                    bucket[top]!.subOrder.append(subTitle)
                    bucket[top]!.subs[subTitle] = []
                }
                bucket[top]!.subs[subTitle]!.append(item)
            } else {
                bucket[top]!.direct.append(item)
            }
        }

        return topOrder.compactMap { top in
            guard let entry = bucket[top] else { return nil }
            var subGroups: [AppMenuSubGroupModel] = []
            if !entry.direct.isEmpty {
                subGroups.append(AppMenuSubGroupModel(id: "\(top)__direct", title: nil, entries: entry.direct))
            }
            for subTitle in entry.subOrder {
                if let items = entry.subs[subTitle], !items.isEmpty {
                    subGroups.append(AppMenuSubGroupModel(id: "\(top)__\(subTitle)", title: subTitle, entries: items))
                }
            }
            return AppMenuGroupModel(id: top, title: top, subGroups: subGroups)
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            if apps.count > 6 {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    TextField("搜索应用名称或菜单分组", text: $keyword)
                        .textFieldStyle(.plain)
                    if !keyword.isEmpty {
                        Button { keyword = "" } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .background(theme.palette.surfaceContainer)
                .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(theme.palette.surface)
                Divider()
            }

            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    if (hasContentAccess || hasAiAccess) && keyword.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        HStack(spacing: 10) {
                            if hasContentAccess {
                                Button {
                                    onOpenContentCenter(.announcement)
                                } label: {
                                    SimplePointCard {
                                        HStack(spacing: 8) {
                                            Image(systemName: "megaphone")
                                                .foregroundStyle(theme.palette.primary)
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text("企业内容中心")
                                                    .font(.subheadline.weight(.semibold))
                                                    .foregroundStyle(theme.palette.onSurface)
                                                    .lineLimit(1)
                                                Text("公告 · 制度 · 新闻")
                                                    .font(.caption2)
                                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                                    .lineLimit(1)
                                            }
                                            Spacer(minLength: 0)
                                        }
                                    }
                                }
                                .buttonStyle(.plain)
                            }
                            if hasAiAccess {
                                Button(action: onOpenAiAssistant) {
                                    SimplePointCard {
                                        HStack(spacing: 8) {
                                            Image(systemName: "sparkles")
                                                .foregroundStyle(theme.palette.primary)
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text("AI 全局助手")
                                                    .font(.subheadline.weight(.semibold))
                                                    .foregroundStyle(theme.palette.onSurface)
                                                    .lineLimit(1)
                                                Text("制度问答 · 协作")
                                                    .font(.caption2)
                                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                                    .lineLimit(1)
                                            }
                                            Spacer(minLength: 0)
                                        }
                                    }
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    if apps.isEmpty {
                        SimplePointEmptyState(
                            title: "当前空间暂无已发布移动业务应用",
                            subtitle: "所有 PC 端管理与设计菜单已按平台规范自动隐藏",
                            systemImage: "square.grid.2x2"
                        )
                    } else if menuGroups.isEmpty {
                        SimplePointEmptyState(
                            title: "未找到匹配的应用",
                            subtitle: "请尝试其他应用名称或分组关键词",
                            systemImage: "magnifyingglass"
                        )
                    } else {
                        ForEach(menuGroups) { group in
                            SimplePointCard {
                                HStack(spacing: 8) {
                                    RoundedRectangle(cornerRadius: 2, style: .continuous)
                                        .fill(theme.palette.primary)
                                        .frame(width: 3.5, height: 15)
                                    Text(group.title)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                        .lineLimit(1)
                                    Spacer()
                                    Text("\(group.totalCount)")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }

                                ForEach(Array(group.subGroups.enumerated()), id: \.element.id) { idx, subGroup in
                                    if idx > 0 {
                                        Divider().padding(.vertical, 4)
                                    }
                                    if let subTitle = subGroup.title, !subTitle.isEmpty {
                                        HStack(spacing: 5) {
                                            Image(systemName: "folder")
                                                .font(.caption2)
                                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                            Text(subTitle)
                                                .font(.caption.weight(.medium))
                                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                                .lineLimit(1)
                                        }
                                        .padding(.top, 2)
                                    }

                                    LazyVGrid(columns: gridColumns, spacing: 14) {
                                        ForEach(subGroup.entries) { entry in
                                            Button {
                                                if let appId = entry.applicationId, let pageId = entry.pageId {
                                                    onOpenPage(appId, pageId)
                                                }
                                            } label: {
                                                let visual = resolveAppVisual(icon: entry.icon, title: entry.title, key: entry.id)
                                                VStack(spacing: 6) {
                                                    ZStack {
                                                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                                                            .fill(visual.tint.opacity(0.14))
                                                            .frame(width: 46, height: 46)
                                                        Image(systemName: visual.symbol)
                                                            .font(.system(size: 20, weight: .medium))
                                                            .foregroundStyle(visual.tint)
                                                    }
                                                    Text(entry.title)
                                                        .font(.caption2.weight(.medium))
                                                        .foregroundStyle(theme.palette.onSurface)
                                                        .multilineTextAlignment(.center)
                                                        .lineLimit(2)
                                                        .frame(maxWidth: .infinity)
                                                }
                                                .padding(.vertical, 4)
                                            }
                                            .buttonStyle(.plain)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                .padding(16)
            }
            .background(theme.palette.workspace.ignoresSafeArea())
        }
    }

    private func resolveAppVisual(icon: String?, title: String, key: String) -> (symbol: String, tint: Color) {
        let palette: [Color] = [
            Color(red: 0.09, green: 0.47, blue: 1.00),
            Color(red: 0.06, green: 0.62, blue: 0.35),
            Color(red: 0.36, green: 0.36, blue: 0.90),
            Color(red: 0.85, green: 0.47, blue: 0.02),
            Color(red: 0.03, green: 0.57, blue: 0.70),
            Color(red: 0.92, green: 0.35, blue: 0.05),
            Color(red: 0.88, green: 0.11, blue: 0.28)
        ]
        let normalized = icon?
            .replacingOccurrences(of: "Outlined", with: "")
            .replacingOccurrences(of: "Filled", with: "")
            .replacingOccurrences(of: "TwoTone", with: "")
            .lowercased()

        let symbol: String
        if let n = normalized, !n.isEmpty, n != "appstore" {
            switch n {
            case "shoppingcart", "shopping": symbol = "cart"
            case "shop": symbol = "storefront"
            case "team", "group", "user", "contacts": symbol = "person.2"
            case "dollar", "creditcard", "wallet": symbol = "creditcard"
            case "calendar", "schedule", "carryout": symbol = "calendar"
            case "audit", "solution": symbol = "checkmark.seal"
            case "barchart", "piechart", "dashboard": symbol = "chart.bar"
            case "container", "inbox": symbol = "shippingbox"
            case "filetext", "file", "form", "edit": symbol = "doc.text"
            case "folder", "folderopen": symbol = "folder"
            case "aim": symbol = "location"
            case "bell", "notification": symbol = "bell"
            case "setting", "control", "tool": symbol = "gearshape"
            default: symbol = inferSymbol(title: title)
            }
        } else {
            symbol = inferSymbol(title: title)
        }
        let hash = abs(key.unicodeScalars.reduce(0) { ($0 &* 31) &+ Int($1.value) })
        return (symbol, palette[hash % palette.count])
    }

    private func inferSymbol(title: String) -> String {
        let t = title.lowercased()
        if t.contains("采购") || t.contains("订单") || t.contains("order") { return "cart" }
        if t.contains("库存") || t.contains("仓库") || t.contains("入库") || t.contains("出库") { return "shippingbox" }
        if t.contains("客户") || t.contains("crm") || t.contains("联系人") { return "person.crop.rectangle" }
        if t.contains("财务") || t.contains("报销") || t.contains("费用") || t.contains("发票") { return "yensign.circle" }
        if t.contains("员工") || t.contains("人事") || t.contains("组织") || t.contains("部门") { return "person.2" }
        if t.contains("考勤") || t.contains("打卡") || t.contains("请假") || t.contains("日程") { return "calendar.badge.clock" }
        if t.contains("审批") || t.contains("流程") || t.contains("申请") { return "checkmark.seal" }
        if t.contains("报表") || t.contains("统计") || t.contains("分析") || t.contains("看板") { return "chart.bar" }
        if t.contains("合同") || t.contains("档案") || t.contains("文档") { return "doc.text" }
        if t.contains("项目") || t.contains("任务") || t.contains("工单") { return "checklist" }
        return "square.grid.2x2"
    }
}
