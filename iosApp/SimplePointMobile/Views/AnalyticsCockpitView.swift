import SwiftUI

private struct AnalyticsDateRangeOption: Identifiable {
    let id: String
    let label: String
}

private enum AnalyticsLayoutRow: Identifiable {
    case compactPair(AnalyticsWidgetItem, AnalyticsWidgetItem?)
    case full(AnalyticsWidgetItem)

    var id: String {
        switch self {
        case let .compactPair(first, second):
            return "pair-\(first.id)-\(second?.id ?? "solo")"
        case let .full(widget):
            return "full-\(widget.id)"
        }
    }
}

struct AnalyticsCockpitView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void

    private let dateRangeOptions: [AnalyticsDateRangeOption] = [
        AnalyticsDateRangeOption(id: "ALL", label: "全部"),
        AnalyticsDateRangeOption(id: "LAST_7_DAYS", label: "近 7 天"),
        AnalyticsDateRangeOption(id: "LAST_30_DAYS", label: "近 30 天"),
        AnalyticsDateRangeOption(id: "THIS_MONTH", label: "本月"),
        AnalyticsDateRangeOption(id: "THIS_QUARTER", label: "本季度"),
        AnalyticsDateRangeOption(id: "THIS_YEAR", label: "今年")
    ]

    private var layoutRows: [AnalyticsLayoutRow] {
        var rows: [AnalyticsLayoutRow] = []
        var pending: [AnalyticsWidgetItem] = []

        func flushPending() {
            var idx = 0
            while idx < pending.count {
                let first = pending[idx]
                let second = (idx + 1 < pending.count) ? pending[idx + 1] : nil
                rows.append(.compactPair(first, second))
                idx += 2
            }
            pending.removeAll()
        }

        for widget in controller.analyticsWidgets {
            let isCompact = (widget.kind == .kpi || widget.kind == .gauge) && widget.span <= 12
            if isCompact {
                pending.append(widget)
            } else {
                flushPending()
                rows.append(.full(widget))
            }
        }
        flushPending()
        return rows
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if !controller.analyticsDashboards.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(controller.analyticsDashboards) { dash in
                                let selected = dash.id == controller.activeDashboardId
                                Button {
                                    Task { await controller.selectAnalyticsDashboard(dash.id) }
                                } label: {
                                    Text(dash.name)
                                        .font(.caption.weight(selected ? .semibold : .regular))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 6)
                                        .background(selected ? theme.palette.selected : theme.palette.surfaceContainer)
                                        .foregroundStyle(selected ? theme.palette.onSelected : theme.palette.onSurface)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                    }
                    .background(theme.palette.surface)

                    Divider()

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(dateRangeOptions) { option in
                                let selected = option.id == controller.activeAnalyticsDateRange
                                Button {
                                    Task { await controller.selectAnalyticsDateRange(option.id) }
                                } label: {
                                    Text(option.label)
                                        .font(.caption2.weight(selected ? .semibold : .regular))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(selected ? theme.palette.selected : theme.palette.surfaceContainer)
                                        .foregroundStyle(selected ? theme.palette.onSelected : theme.palette.onSurfaceVariant)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 6)
                    }
                    .background(theme.palette.surface)
                }

                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        if controller.analyticsLoading {
                            ProgressView().frame(maxWidth: .infinity)
                        }
                        if let error = controller.analyticsError, !error.isEmpty {
                            SimplePointErrorBanner(message: error)
                        }

                        if controller.analyticsWidgets.isEmpty && !controller.analyticsLoading {
                            SimplePointEmptyState(
                                title: "暂无可查看的驾驶舱",
                                subtitle: "请联系业务管理员在 PC 端发布并授权跨应用驾驶舱",
                                systemImage: "chart.bar"
                            )
                        } else {
                            HStack {
                                Text(controller.analyticsDashboardTitle)
                                    .font(.headline)
                                    .foregroundStyle(theme.palette.onSurface)
                                Spacer()
                                Text(controller.analyticsEvaluatedAt)
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }

                            ForEach(layoutRows) { row in
                                switch row {
                                case let .compactPair(first, second):
                                    HStack(alignment: .top, spacing: 10) {
                                        compactWidget(first)
                                            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                                        if let second {
                                            compactWidget(second)
                                                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                                        } else {
                                            Spacer().frame(maxWidth: .infinity)
                                        }
                                    }
                                    .fixedSize(horizontal: false, vertical: true)
                                case let .full(widget):
                                    fullWidget(widget)
                                }
                            }
                        }
                    }
                    .padding(16)
                }
                .background(theme.palette.workspace)
                .refreshable {
                    await controller.refreshAnalytics()
                }
            }
            .navigationTitle("跨应用数据驾驶舱")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await controller.refreshAnalytics() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func compactWidget(_ widget: AnalyticsWidgetItem) -> some View {
        switch widget.kind {
        case .gauge:
            gaugeCard(widget)
        default:
            kpiCard(widget)
        }
    }

    @ViewBuilder
    private func fullWidget(_ widget: AnalyticsWidgetItem) -> some View {
        switch widget.kind {
        case .section:
            sectionHeader(widget)
        case .kpi:
            kpiCard(widget)
        case .gauge:
            gaugeCard(widget)
        case .trend:
            trendCard(widget)
        case .breakdown:
            breakdownCard(widget)
        case .alertList:
            alertListCard(widget)
        case .unknown:
            SimplePointCard {
                Text(widget.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                Text("当前客户端暂不支持该组件类型")
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
            }
        }
    }

    private func sectionHeader(_ widget: AnalyticsWidgetItem) -> some View {
        let pair = theme.palette.toneColors(for: widget.tone)
        let accent = widget.tone == .neutral ? theme.palette.primary : pair.foreground
        return VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                RoundedRectangle(cornerRadius: 2)
                    .fill(accent)
                    .frame(width: 4, height: 16)
                Text(widget.title)
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(theme.palette.onSurface)
            }
            if let subtitle = widget.subtitle, !subtitle.isEmpty {
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
                    .padding(.leading, 12)
            }
        }
        .padding(.top, 4)
    }

    private func kpiCard(_ widget: AnalyticsWidgetItem) -> some View {
        let pair = theme.palette.toneColors(for: widget.tone)
        let accent = widget.tone == .neutral ? theme.palette.primary : pair.foreground
        return SimplePointCard {
            Text(widget.title)
                .font(.caption)
                .foregroundStyle(theme.palette.onSurfaceVariant)
                .lineLimit(1)
            if !widget.accessible {
                failClosedNotice(widget.errorReason)
            } else {
                Text(widget.formattedValue)
                    .font(.title2.bold())
                    .foregroundStyle(widget.tone == .neutral ? theme.palette.onSurface : pair.foreground)
                    .lineLimit(1)
                if widget.chartType == "SPARKLINE", widget.buckets.count >= 2 {
                    sparklinePath(widget.buckets, color: accent)
                        .frame(height: 28)
                }
                if let source = widget.sourceLabel, !source.isEmpty {
                    Text(source)
                        .font(.caption2)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                        .lineLimit(1)
                }
            }
        }
    }

    private func sparklinePath(_ buckets: [AnalyticsBucketItem], color: Color) -> some View {
        GeometryReader { geo in
            let vals = buckets.map { $0.numericValue }
            let minV = vals.min() ?? 0
            let maxV = vals.max() ?? 1
            let span = max(maxV - minV, 0.0001)
            let stepX = geo.size.width / CGFloat(max(vals.count - 1, 1))
            Path { path in
                for (i, v) in vals.enumerated() {
                    let x = CGFloat(i) * stepX
                    let frac = (v - minV) / span
                    let y = geo.size.height - CGFloat(frac) * (geo.size.height - 4) - 2
                    if i == 0 { path.move(to: CGPoint(x: x, y: y)) }
                    else { path.addLine(to: CGPoint(x: x, y: y)) }
                }
            }
            .stroke(color, style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))
        }
    }

    private func gaugeCard(_ widget: AnalyticsWidgetItem) -> some View {
        let pair = theme.palette.toneColors(for: widget.tone)
        let accent = widget.tone == .neutral ? theme.palette.primary : pair.foreground
        return SimplePointCard {
            Text(widget.title)
                .font(.caption)
                .foregroundStyle(theme.palette.onSurfaceVariant)
                .lineLimit(1)
            if !widget.accessible {
                failClosedNotice(widget.errorReason)
            } else {
                ZStack {
                    Circle()
                        .stroke(theme.palette.surfaceContainerHigh, lineWidth: 9)
                    Circle()
                        .trim(from: 0, to: CGFloat(min(max(widget.targetProgressFraction, 0), 1)))
                        .stroke(accent, style: StrokeStyle(lineWidth: 9, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    VStack(spacing: 2) {
                        Text("\(widget.targetPercentInt)%")
                            .font(.subheadline.bold())
                            .foregroundStyle(accent)
                        Text(widget.formattedValue)
                            .font(.caption2)
                            .foregroundStyle(theme.palette.onSurface)
                            .lineLimit(1)
                    }
                }
                .frame(width: 80, height: 80)
                .frame(maxWidth: .infinity)
                if let target = widget.formattedTargetValue {
                    Text("目标 \(target)")
                        .font(.caption2)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                        .frame(maxWidth: .infinity)
                }
            }
        }
    }

    private func trendCard(_ widget: AnalyticsWidgetItem) -> some View {
        let pair = theme.palette.toneColors(for: widget.tone)
        let accent = widget.tone == .neutral ? theme.palette.primary : pair.foreground
        return SimplePointCard {
            HStack {
                Text(widget.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                Spacer()
                if widget.accessible, let latest = widget.buckets.last {
                    SimplePointStatusBadge(label: latest.metricText, tone: widget.tone)
                }
            }
            if !widget.accessible {
                failClosedNotice(widget.errorReason)
            } else if widget.buckets.isEmpty {
                Text("暂无趋势数据")
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
            } else {
                sparklinePath(widget.buckets, color: accent)
                    .frame(height: 110)
                HStack {
                    Text(widget.buckets.first?.label ?? "")
                        .font(.caption2)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    Spacer()
                    if widget.buckets.count >= 2 {
                        Text(widget.buckets.last?.label ?? "")
                            .font(.caption2)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                }
            }
        }
    }

    private func breakdownCard(_ widget: AnalyticsWidgetItem) -> some View {
        let pair = theme.palette.toneColors(for: widget.tone)
        return SimplePointCard {
            HStack {
                Text(widget.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                Spacer()
                if widget.accessible && widget.truncated {
                    SimplePointStatusBadge(label: "仅展示前列", tone: .info)
                }
            }
            if !widget.accessible {
                failClosedNotice(widget.errorReason)
            } else if widget.buckets.isEmpty {
                Text("暂无分组数据")
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
            } else {
                ForEach(widget.buckets) { bucket in
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(bucket.label)
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurface)
                            Spacer()
                            Text("\(bucket.metricText) (\(Int(bucket.shareFraction * 100))%)")
                                .font(.caption2.weight(.medium))
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule()
                                    .fill(theme.palette.surfaceContainerHigh)
                                Capsule()
                                    .fill(pair.foreground)
                                    .frame(width: max(6, geo.size.width * min(max(bucket.shareFraction, 0.02), 1.0)))
                            }
                        }
                        .frame(height: 8)
                    }
                }
            }
        }
    }

    private func alertListCard(_ widget: AnalyticsWidgetItem) -> some View {
        SimplePointCard {
            HStack {
                Text(widget.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                Spacer()
                if widget.accessible {
                    SimplePointStatusBadge(label: "\(widget.alertRows.count) 条", tone: widget.tone)
                }
            }
            if !widget.accessible {
                failClosedNotice(widget.errorReason)
            } else if widget.alertRows.isEmpty {
                Text("当前无预警记录")
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
            } else {
                ForEach(Array(widget.alertRows.enumerated()), id: \.offset) { idx, row in
                    VStack(spacing: 4) {
                        ForEach(Array(row.enumerated()), id: \.offset) { _, cell in
                            HStack {
                                Text(cell.label)
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                Spacer()
                                Text(cell.value)
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(theme.palette.onSurface)
                            }
                        }
                    }
                    if idx < widget.alertRows.count - 1 {
                        Divider()
                    }
                }
            }
        }
    }

    /// Fail-Closed isolation notice when `accessible == false`.
    private func failClosedNotice(_ reason: String?) -> some View {
        HStack(spacing: 6) {
            Image(systemName: "lock")
                .font(.caption)
                .foregroundStyle(theme.palette.onSurfaceVariant)
            Text((reason?.isEmpty == false) ? reason! : "无权限查看此组件数据")
                .font(.caption)
                .foregroundStyle(theme.palette.onSurfaceVariant)
        }
    }
}
