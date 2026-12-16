import SwiftUI

struct AppRuntimeFormView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void
    @State private var refKeyword: String = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        if controller.appEditorLoading || controller.appEditorSubmitting {
                            ProgressView().frame(maxWidth: .infinity)
                        }
                        if controller.appEditorRestoredFromDraft {
                            SimplePointCard {
                                HStack(spacing: 8) {
                                    SimplePointStatusBadge(label: "Keychain 加密草稿", tone: .info)
                                    Text("已从本机安全缓存恢复上次未提交内容")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                        }
                        if let error = controller.appEditorError, !error.isEmpty {
                            SimplePointErrorBanner(message: error)
                        }

                        ForEach(controller.appEditorItems) { item in
                            renderItem(item)
                        }
                    }
                    .padding(16)
                }
                .background(theme.palette.workspace)

                if !controller.appEditorReadOnly {
                    HStack(spacing: 10) {
                        Button {
                            Task { await controller.savePublishedRecord(submit: false) }
                        } label: {
                            Text("保存草稿")
                                .fontWeight(.semibold)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .foregroundStyle(theme.palette.primary)
                                .overlay(
                                    RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous)
                                        .stroke(theme.palette.primary, lineWidth: 1)
                                )
                        }
                        .disabled(controller.appEditorSubmitting)

                        Button {
                            Task { await controller.savePublishedRecord(submit: true) }
                        } label: {
                            Text(controller.appEditorSubmitting ? "提交中..." : "确认提交")
                                .fontWeight(.semibold)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(theme.palette.primary)
                                .foregroundStyle(theme.palette.onPrimary)
                                .clipShape(RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous))
                        }
                        .disabled(controller.appEditorSubmitting)
                    }
                    .padding(16)
                    .background(theme.palette.surface)
                }
            }
            .navigationTitle(controller.appEditorTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
                if !controller.appEditorReadOnly {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            Task { await controller.previewPublishedCalculation() }
                        } label: {
                            Image(systemName: "function")
                        }
                    }
                }
            }
            .sheet(isPresented: Binding(
                get: { controller.activeReferenceFieldId != nil },
                set: { if !$0 { controller.closeReferencePicker() } }
            )) {
                NavigationStack {
                    VStack(spacing: 10) {
                        TextField("输入编码或名称检索", text: $refKeyword)
                            .textFieldStyle(.roundedBorder)
                            .padding(.horizontal, 16)
                            .onSubmit {
                                if let rel = controller.activeReferenceRelationId,
                                   let fid = controller.activeReferenceFieldId {
                                    Task { await controller.searchReferences(relationId: rel, fieldId: fid, keyword: refKeyword) }
                                }
                            }
                        List(controller.referenceOptions) { opt in
                            Button {
                                if let fid = controller.activeReferenceFieldId {
                                    Task { await controller.selectReference(fieldId: fid, option: opt) }
                                }
                            } label: {
                                Text(opt.label.isEmpty ? opt.id : opt.label)
                            }
                        }
                    }
                    .navigationTitle("选择关联记录")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("关闭") { controller.closeReferencePicker() }
                        }
                    }
                }
                .presentationDetents([.medium, .large])
            }
        }
    }

    @ViewBuilder
    private func renderItem(_ item: AppFormRenderItemModel) -> some View {
        switch item.kind {
        case .groupHeader:
            Text(item.label)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(theme.palette.onSurface)
                .padding(.top, 4)

        case .divider:
            Divider()

        case .display(let text):
            SimplePointCard {
                Text(text)
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurface)
            }

        case .unsupported(let typeId):
            SimplePointCard {
                HStack(spacing: 8) {
                    Image(systemName: "info.circle")
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.label).font(.subheadline.weight(.medium))
                        Text("组件 \(typeId) 暂仅支持只读预览，请在桌面端编辑此字段。")
                            .font(.caption2)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                }
            }

        case .detailTable(let detailId, let rowSummaries, let editable):
            SimplePointCard {
                HStack {
                    Text("\(item.label) (\(rowSummaries.count) 行)")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    if editable {
                        Button("新增行") {
                            controller.appendEmptyDetailRow(detailId: detailId)
                        }
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                    }
                }
                if rowSummaries.isEmpty {
                    Text("暂无明细记录")
                        .font(.caption)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                } else {
                    ForEach(Array(rowSummaries.enumerated()), id: \.offset) { idx, summary in
                        Divider()
                        HStack {
                            Text("第 \(idx + 1) 行：\(summary)")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurface)
                            Spacer()
                            if editable {
                                Button(role: .destructive) {
                                    controller.removeDetailRow(detailId: detailId, rowIndex: idx)
                                } label: {
                                    Image(systemName: "trash")
                                        .font(.caption)
                                }
                            }
                        }
                    }
                }
            }

        case .field(let fieldId, let componentType, let value, let writable, let required, let choices, let relationId, let errorText):
            let displayLabel = item.label + (required ? " *" : "")
            SimplePointCard {
                switch componentType {
                case "field.switch":
                    Toggle(displayLabel, isOn: Binding(
                        get: { value.lowercased() == "true" },
                        set: { controller.updatePublishedField(fieldId: fieldId, value: $0 ? "true" : "false", isBoolean: true) }
                    ))
                    .disabled(!writable)

                case "field.select", "field.cascader", "field.transfer":
                    Text(displayLabel).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(choices, id: \.value) { opt in
                                let selected = value == opt.value
                                Button {
                                    if writable {
                                        controller.updatePublishedField(fieldId: fieldId, value: opt.value)
                                    }
                                } label: {
                                    Text(opt.label)
                                        .font(.caption.weight(selected ? .semibold : .regular))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(selected ? theme.palette.selected : theme.palette.surfaceContainer)
                                        .foregroundStyle(selected ? theme.palette.onSelected : theme.palette.onSurface)
                                        .clipShape(Capsule())
                                }
                                .disabled(!writable)
                            }
                        }
                    }

                case "field.rating":
                    let stars = Int(value) ?? 0
                    Text(displayLabel).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                    HStack(spacing: 8) {
                        ForEach(1...5, id: \.self) { star in
                            Button {
                                if writable { controller.updatePublishedField(fieldId: fieldId, value: "\(star)") }
                            } label: {
                                Image(systemName: star <= stars ? "star.fill" : "star")
                                    .foregroundStyle(star <= stars ? theme.palette.primary : theme.palette.onSurfaceVariant)
                            }
                            .disabled(!writable)
                        }
                    }

                case "field.reference":
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(displayLabel).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                            Text(value.isEmpty ? "点击选择关联记录" : value)
                                .font(.subheadline)
                                .foregroundStyle(theme.palette.onSurface)
                        }
                        Spacer()
                        if writable, let rel = relationId, !rel.isEmpty {
                            Button("选择") {
                                refKeyword = ""
                                Task { await controller.searchReferences(relationId: rel, fieldId: fieldId, keyword: "") }
                            }
                            .font(.caption.weight(.medium))
                            .foregroundStyle(theme.palette.primary)
                        }
                    }

                case "field.location":
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(displayLabel).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                            Text(value.isEmpty ? "点击右侧按需获取当前定位" : value)
                                .font(.subheadline)
                                .foregroundStyle(theme.palette.onSurface)
                        }
                        Spacer()
                        if writable {
                            Button(value.isEmpty ? "获取定位" : "重定位") {
                                Task { await controller.captureLocationForFormField(fieldId: fieldId) }
                            }
                            .font(.caption.weight(.medium))
                            .foregroundStyle(theme.palette.primary)
                        }
                    }

                case "field.serial-number":
                    HStack {
                        Text(displayLabel).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                        Spacer()
                        SimplePointStatusBadge(label: value.isEmpty ? "提交后自动生成" : value, tone: .info)
                    }

                default:
                    Text(displayLabel).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                    TextField(item.placeholder, text: Binding(
                        get: { value },
                        set: { controller.updatePublishedField(fieldId: fieldId, value: $0) }
                    ))
                    .disabled(!writable)
                    .keyboardType(
                        componentType == "field.number"
                            ? .decimalPad
                            : (componentType == "field.phone" ? .phonePad : .default)
                    )
                    .padding(10)
                    .background(theme.palette.surfaceContainer)
                    .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))
                }

                if let errorText, !errorText.isEmpty {
                    Text(errorText)
                        .font(.caption2)
                        .foregroundStyle(theme.palette.error)
                }
            }
        }
    }
}
