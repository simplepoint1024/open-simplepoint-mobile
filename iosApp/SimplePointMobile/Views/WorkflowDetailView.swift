import SwiftUI

struct WorkflowDetailView: View {
    @Environment(\.spTheme) private var theme
    let detail: WorkflowDetailModel
    let onClose: () -> Void
    let onClaim: (String) -> Void
    let onApprove: (String, String?) -> Void
    let onReject: (String, String) -> Void
    let onWithdraw: (String, String) -> Void

    private enum DialogAction: String, Identifiable {
        case approve, reject, withdraw
        var id: String { rawValue }
    }

    @State private var activeDialog: DialogAction?
    @State private var commentInput: String = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 14) {
                        if detail.loading || detail.actionInFlight {
                            ProgressView().frame(maxWidth: .infinity)
                        }
                        if let error = detail.errorMessage, !error.isEmpty {
                            SimplePointErrorBanner(message: error)
                        }

                        // Header Summary
                        SimplePointCard {
                            HStack {
                                Text(detail.title)
                                    .font(.headline)
                                    .foregroundStyle(theme.palette.onSurface)
                                Spacer()
                                SimplePointStatusBadge(label: detail.status, tone: .fromStatus(detail.status))
                            }
                            metaRow("流程名称", detail.definitionName)
                            metaRow("发起人", detail.starterName)
                            metaRow("业务单号", detail.businessKey)
                            metaRow("发起时间", detail.startedAt)
                        }

                        // Read-Only Form Snapshot (protected variables already masked by controller)
                        if !detail.formEntries.isEmpty {
                            Text("业务表单摘要")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(theme.palette.onSurface)
                            SimplePointCard {
                                ForEach(Array(detail.formEntries.enumerated()), id: \.offset) { idx, entry in
                                    metaRow(entry.key, entry.value)
                                    if idx < detail.formEntries.count - 1 {
                                        Divider()
                                    }
                                }
                            }
                        }

                        // Audit Trail Timeline
                        Text("审批操作记录")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                        if detail.auditEvents.isEmpty {
                            SimplePointCard {
                                Text("暂无审批操作记录")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        } else {
                            ForEach(detail.auditEvents) { event in
                                SimplePointCard {
                                    HStack {
                                        Text(event.activityName)
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                        Spacer()
                                        SimplePointStatusBadge(label: event.actionType, tone: .fromStatus(event.actionType))
                                    }
                                    Text("操作人：\(event.actorName) · \(event.occurredAt ?? "")")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                    if let comment = event.comment, !comment.isEmpty {
                                        Text(comment)
                                            .font(.caption)
                                            .foregroundStyle(theme.palette.onSurface)
                                    }
                                }
                            }
                        }
                    }
                    .padding(16)
                }
                .background(theme.palette.workspace)

                // Sticky Bottom Action Bar
                if detail.canClaim || detail.canApproveOrReject || detail.canWithdraw {
                    HStack(spacing: 10) {
                        if detail.canClaim, let taskId = detail.taskId {
                            Button {
                                onClaim(taskId)
                            } label: {
                                Text("认领任务")
                                    .fontWeight(.semibold)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(theme.palette.primary)
                                    .foregroundStyle(theme.palette.onPrimary)
                                    .clipShape(RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous))
                            }
                            .disabled(detail.actionInFlight)
                        }
                        if detail.canApproveOrReject {
                            Button {
                                commentInput = ""
                                activeDialog = .reject
                            } label: {
                                Text("驳回")
                                    .fontWeight(.semibold)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .foregroundStyle(theme.palette.error)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous)
                                            .stroke(theme.palette.error, lineWidth: 1)
                                    )
                            }
                            .disabled(detail.actionInFlight)

                            Button {
                                commentInput = ""
                                activeDialog = .approve
                            } label: {
                                Text("同意通过")
                                    .fontWeight(.semibold)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(theme.palette.primary)
                                    .foregroundStyle(theme.palette.onPrimary)
                                    .clipShape(RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous))
                            }
                            .disabled(detail.actionInFlight)
                        } else if detail.canWithdraw {
                            Button {
                                commentInput = ""
                                activeDialog = .withdraw
                            } label: {
                                Text("撤回申请")
                                    .fontWeight(.semibold)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .foregroundStyle(theme.palette.error)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous)
                                            .stroke(theme.palette.error, lineWidth: 1)
                                    )
                            }
                            .disabled(detail.actionInFlight)
                        }
                    }
                    .padding(16)
                    .background(theme.palette.surface)
                }
            }
            .navigationTitle("审批详情")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
            }
            .sheet(item: $activeDialog) { action in
                NavigationStack {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(action == .approve ? "可填写审批意见（选填）" : "请填写原因（将记入不可篡改审批日志）")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                        let phrases: [String] = action == .approve
                            ? ["同意", "已阅同意", "情况属实，同意办理"]
                            : (action == .reject ? ["请补充相关材料", "信息有误，请修改后重提", "不符合规定，暂不通过"] : [])
                        if !phrases.isEmpty {
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(phrases, id: \.self) { phrase in
                                        Button(phrase) { commentInput = phrase }
                                            .font(.caption)
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(theme.palette.surfaceContainer)
                                            .foregroundStyle(theme.palette.onSurface)
                                            .clipShape(Capsule())
                                    }
                                }
                            }
                        }
                        TextEditor(text: $commentInput)
                            .frame(minHeight: 110)
                            .padding(8)
                            .background(theme.palette.surfaceContainer)
                            .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))
                        Spacer()
                    }
                    .padding(16)
                    .navigationTitle(action == .approve ? "确认同意通过" : (action == .reject ? "确认驳回" : "确认撤回"))
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("取消") { activeDialog = nil }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("确认提交") {
                                let trimmed = commentInput.trimmingCharacters(in: .whitespacesAndNewlines)
                                switch action {
                                case .approve:
                                    if let taskId = detail.taskId {
                                        onApprove(taskId, trimmed.isEmpty ? nil : trimmed)
                                    }
                                case .reject:
                                    if let taskId = detail.taskId { onReject(taskId, trimmed) }
                                case .withdraw:
                                    if let instanceId = detail.instanceId { onWithdraw(instanceId, trimmed) }
                                }
                                activeDialog = nil
                            }
                            .disabled(action != .approve && commentInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                        }
                    }
                }
                .presentationDetents([.medium])
            }
        }
    }

    private func metaRow(_ label: String, _ value: String) -> some View {
        HStack(alignment: .top) {
            Text(label)
                .font(.caption)
                .foregroundStyle(theme.palette.onSurfaceVariant)
            Spacer()
            Text(value)
                .font(.caption.weight(.medium))
                .foregroundStyle(theme.palette.onSurface)
                .multilineTextAlignment(.trailing)
        }
    }
}
