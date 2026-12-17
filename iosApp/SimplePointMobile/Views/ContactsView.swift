import SwiftUI
#if canImport(UIKit)
import UIKit
#endif
#if canImport(Contacts)
import Contacts
#endif

/// Feishu / DingTalk inspired Contacts experience for iOS SwiftUI.
struct ContactsView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    @State private var searchText: String = ""
    @State private var selectedMember: ContactMemberItem?
    @State private var showMyPrivacySheet: Bool = false
    @State private var showNewExternalSheet: Bool = false
    @State private var activeSubView: String = "HOME" // HOME, ORGANIZATION, EXTERNAL, FAVORITES

    @State private var myJobTitle: String = ""
    @State private var myLocation: String = ""
    @State private var phoneVisibility: String = "VISIBLE"
    @State private var emailVisibility: String = "VISIBLE"

    @State private var extName: String = ""
    @State private var extCompany: String = ""
    @State private var extPhone: String = ""
    @State private var extEmail: String = ""
    @State private var extGroup: String = ""
    @State private var extShared: Bool = false

    private var effectiveView: String {
        if !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return "SEARCH"
        }
        return controller.contactsOrgEnabled ? activeSubView : (activeSubView == "FAVORITES" ? "FAVORITES" : "EXTERNAL")
    }

    var body: some View {
        List {
            if effectiveView == "HOME" && controller.contactsOrgEnabled {
                // Enterprise Hero Card + Indented Tree Quick Entries
                Section {
                    HStack(spacing: 12) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 10)
                                .fill(theme.palette.primary.opacity(0.14))
                                .frame(width: 42, height: 42)
                            Image(systemName: "building.2.fill")
                                .foregroundStyle(theme.palette.primary)
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            Text(controller.activeTenant?.tenantName ?? "企业通讯录")
                                .font(.headline)
                                .foregroundStyle(theme.palette.onSurface)
                            Text("企业组织通讯录")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                    }
                    .padding(.vertical, 4)

                    feishuEntryButton(title: "组织架构", subtitle: "按部门层级浏览企业成员", icon: "list.bullet.indent", tint: .blue) {
                        activeSubView = "ORGANIZATION"
                        Task {
                            await controller.selectContactsSection("ORGANIZATION")
                            await controller.navigateContactBreadcrumb(-1)
                        }
                    }

                    feishuEntryButton(title: "星标联系人", subtitle: "常用同事与重要外部联系人", icon: "star.fill", tint: .orange) {
                        activeSubView = "FAVORITES"
                        Task { await controller.selectContactsSection("FAVORITES") }
                    }

                    feishuEntryButton(title: "外部联系人", subtitle: "个人名片夹与企业共享联系人", icon: "person.crop.rectangle.stack", tint: .green) {
                        activeSubView = "EXTERNAL"
                        Task { await controller.selectContactsSection("EXTERNAL") }
                    }

                    feishuEntryButton(title: "我的名片与隐私", subtitle: "设置职位及手机号、邮箱可见范围", icon: "person.text.rectangle", tint: .purple) {
                        showMyPrivacySheet = true
                    }
                }

                if !controller.contactsChildOrgs.isEmpty {
                    Section("直属部门") {
                        ForEach(controller.contactsChildOrgs) { org in
                            Button {
                                activeSubView = "ORGANIZATION"
                                Task { await controller.drillIntoContactOrg(id: org.id, name: org.name) }
                            } label: {
                                HStack(spacing: 12) {
                                    ZStack {
                                        RoundedRectangle(cornerRadius: 8)
                                            .fill(theme.palette.primary.opacity(0.12))
                                            .frame(width: 34, height: 34)
                                        Image(systemName: "folder.fill")
                                            .foregroundStyle(theme.palette.primary)
                                    }
                                    Text(org.name).foregroundStyle(theme.palette.onSurface)
                                    Spacer()
                                    Text("\(org.totalMemberCount)人")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                    Image(systemName: "chevron.right")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            } else if effectiveView == "ORGANIZATION" || effectiveView == "SEARCH" {
                if effectiveView == "ORGANIZATION" {
                    Section {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                Button("通讯录") {
                                    activeSubView = "HOME"
                                    Task { await controller.navigateContactBreadcrumb(-1) }
                                }
                                .font(.caption.weight(.medium))
                                Image(systemName: "chevron.right").font(.caption2).foregroundStyle(.secondary)
                                Button(controller.activeTenant?.tenantName ?? "全部") {
                                    Task { await controller.navigateContactBreadcrumb(-1) }
                                }
                                .font(.caption.weight(.medium))
                                ForEach(Array(controller.contactsOrgBreadcrumb.enumerated()), id: \.offset) { idx, item in
                                    Image(systemName: "chevron.right").font(.caption2).foregroundStyle(.secondary)
                                    Button(item.name) {
                                        Task { await controller.navigateContactBreadcrumb(Int32(idx)) }
                                    }
                                    .font(.caption.weight(idx == controller.contactsOrgBreadcrumb.count - 1 ? .semibold : .medium))
                                }
                            }
                        }
                    }

                    if !controller.contactsChildOrgs.isEmpty {
                        Section("下级部门") {
                            ForEach(controller.contactsChildOrgs) { org in
                                Button {
                                    Task { await controller.drillIntoContactOrg(id: org.id, name: org.name) }
                                } label: {
                                    HStack(spacing: 12) {
                                        ZStack {
                                            RoundedRectangle(cornerRadius: 8)
                                                .fill(theme.palette.primary.opacity(0.12))
                                                .frame(width: 34, height: 34)
                                            Image(systemName: "folder.fill")
                                                .foregroundStyle(theme.palette.primary)
                                        }
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(org.name).foregroundStyle(theme.palette.onSurface)
                                            Text("\(org.totalMemberCount) 人").font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                                        }
                                        Spacer()
                                        Image(systemName: "chevron.right").foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                Section("企业成员") {
                    ForEach(controller.contactsMembers) { member in
                        Button {
                            selectedMember = member
                        } label: {
                            HStack(spacing: 12) {
                                feishuAvatar(name: member.name, size: 40)
                                VStack(alignment: .leading, spacing: 2) {
                                    HStack(spacing: 6) {
                                        Text(member.name).foregroundStyle(theme.palette.onSurface)
                                        if member.departmentLeader {
                                            SimplePointStatusBadge(label: "负责人", tone: .warning)
                                        }
                                    }
                                    let sub = [member.jobTitle, member.orgName].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · ")
                                    if !sub.isEmpty {
                                        Text(sub).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                                Spacer()
                                if member.favorite {
                                    Image(systemName: "star.fill").foregroundStyle(.yellow)
                                }
                            }
                        }
                    }
                }
            } else if effectiveView == "EXTERNAL" {
                if controller.contactsOrgEnabled {
                    Section {
                        Button { activeSubView = "HOME" } label: {
                            Label("返回通讯录首页", systemImage: "chevron.left")
                                .font(.caption.weight(.medium))
                        }
                    }
                }
                Section(controller.contactsOrgEnabled ? "外部联系人" : "我的联系人") {
                    ForEach(controller.contactsExternal) { ext in
                        HStack(spacing: 12) {
                            feishuAvatar(name: ext.name, size: 40)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(ext.name).foregroundStyle(theme.palette.onSurface)
                                if let company = ext.company, !company.isEmpty {
                                    Text(company).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                if let phone = ext.phone, !phone.isEmpty {
                                    Text(phone).font(.caption).foregroundStyle(theme.palette.primary)
                                }
                            }
                            Spacer()
                            Button {
                                Task { await controller.toggleContactFavorite(targetType: "EXTERNAL", targetId: ext.id, currentlyFavorite: ext.favorite) }
                            } label: {
                                Image(systemName: ext.favorite ? "star.fill" : "star")
                                    .foregroundStyle(ext.favorite ? .yellow : theme.palette.onSurfaceVariant)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            } else {
                if controller.contactsOrgEnabled {
                    Section {
                        Button { activeSubView = "HOME" } label: {
                            Label("返回通讯录首页", systemImage: "chevron.left")
                                .font(.caption.weight(.medium))
                        }
                    }
                }
                Section("星标联系人") {
                    ForEach(controller.contactsFavorites) { fav in
                        HStack(spacing: 12) {
                            feishuAvatar(name: fav.name, size: 40)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(fav.name).foregroundStyle(theme.palette.onSurface)
                                if let sub = fav.subtitle, !sub.isEmpty {
                                    Text(sub).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                            Spacer()
                            Button {
                                Task { await controller.toggleContactFavorite(targetType: fav.targetType, targetId: fav.targetId, currentlyFavorite: true) }
                            } label: {
                                Image(systemName: "star.fill").foregroundStyle(.yellow)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .searchable(text: $searchText, prompt: "搜索姓名、部门、岗位、手机号")
        .onChange(of: searchText) { _, newValue in
            Task {
                if controller.contactsOrgEnabled {
                    await controller.searchContactsMembers(newValue)
                }
                await controller.searchContactsExternal(newValue)
            }
        }
        .refreshable {
            await controller.refreshContacts()
        }
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                if controller.contactsOrgEnabled {
                    Button { showMyPrivacySheet = true } label: { Image(systemName: "person.text.rectangle") }
                }
                Button { showNewExternalSheet = true } label: { Image(systemName: "plus") }
            }
        }
        .sheet(item: $selectedMember) { member in
            NavigationStack {
                List {
                    Section {
                        HStack(spacing: 14) {
                            feishuAvatar(name: member.name, size: 58)
                            VStack(alignment: .leading, spacing: 4) {
                                Text(member.name).font(.title3.weight(.bold))
                                if let title = member.jobTitle, !title.isEmpty {
                                    Text(title).font(.subheadline).foregroundStyle(.secondary)
                                }
                                if let org = member.orgName, !org.isEmpty {
                                    Text(org).font(.caption).foregroundStyle(.secondary)
                                }
                            }
                        }
                        .padding(.vertical, 4)

                        // Feishu 4-Action Quick Strip
                        HStack(spacing: 0) {
                            quickActionTile(icon: "phone.fill", label: "拨打电话", tint: .blue, enabled: member.phoneVisible && member.phone != nil) {
                                #if canImport(UIKit)
                                if let phone = member.phone, let url = URL(string: "tel:\(phone)") {
                                    UIApplication.shared.open(url)
                                }
                                #endif
                            }
                            quickActionTile(icon: "message.fill", label: "发短信", tint: .green, enabled: member.phoneVisible && member.phone != nil) {
                                #if canImport(UIKit)
                                if let phone = member.phone, let url = URL(string: "sms:\(phone)") {
                                    UIApplication.shared.open(url)
                                }
                                #endif
                            }
                            quickActionTile(icon: "envelope.fill", label: "发邮件", tint: .indigo, enabled: member.emailVisible && member.email != nil) {
                                #if canImport(UIKit)
                                if let email = member.email, let url = URL(string: "mailto:\(email)") {
                                    UIApplication.shared.open(url)
                                }
                                #endif
                            }
                            quickActionTile(
                                icon: "person.crop.circle.badge.plus",
                                label: "存通讯录",
                                tint: .orange,
                                enabled: controller.contactsAllowExport && ((member.phoneVisible && member.phone != nil) || (member.emailVisible && member.email != nil))
                            ) {
                                exportToAppleContacts(
                                    name: member.name,
                                    phone: member.phoneVisible ? member.phone : nil,
                                    email: member.emailVisible ? member.email : nil,
                                    company: controller.activeTenant?.tenantName,
                                    jobTitle: member.jobTitle
                                )
                            }
                        }
                        .padding(.vertical, 6)
                    }
                    Section("基本信息") {
                        LabeledContent("部门", value: member.orgName ?? "-")
                        if let title = member.jobTitle, !title.isEmpty { LabeledContent("职位", value: title) }
                        LabeledContent("手机号", value: member.phone ?? (member.phoneVisibility == "HIDDEN" ? "已隐藏" : "-"))
                        LabeledContent("邮箱", value: member.email ?? (member.emailVisibility == "HIDDEN" ? "已隐藏" : "-"))
                    }
                }
                .navigationTitle("成员名片")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("关闭") { selectedMember = nil }
                    }
                }
            }
        }
        .sheet(isPresented: $showMyPrivacySheet) {
            NavigationStack {
                Form {
                    Section("隐私设置（默认公开，隐藏或脱敏后不可被反查）") {
                        Picker("手机号可见性", selection: $phoneVisibility) {
                            Text("公开显示").tag("VISIBLE")
                            Text("脱敏显示").tag("MASKED")
                            Text("完全隐藏").tag("HIDDEN")
                        }
                        Picker("邮箱可见性", selection: $emailVisibility) {
                            Text("公开显示").tag("VISIBLE")
                            Text("脱敏显示").tag("MASKED")
                            Text("完全隐藏").tag("HIDDEN")
                        }
                    }
                    Section("工作信息") {
                        TextField("职位", text: $myJobTitle)
                        TextField("办公地点", text: $myLocation)
                    }
                }
                .navigationTitle("我的名片与隐私")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("取消") { showMyPrivacySheet = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("保存") {
                            Task {
                                await controller.updateMyContactPrivacy(
                                    jobTitle: myJobTitle.isEmpty ? nil : myJobTitle,
                                    workLocation: myLocation.isEmpty ? nil : myLocation,
                                    phoneVisibility: phoneVisibility,
                                    emailVisibility: emailVisibility
                                )
                                showMyPrivacySheet = false
                            }
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $showNewExternalSheet) {
            NavigationStack {
                Form {
                    TextField("姓名 *", text: $extName)
                    TextField("公司 / 单位", text: $extCompany)
                    TextField("手机号", text: $extPhone)
                    TextField("邮箱", text: $extEmail)
                    TextField("分组标签", text: $extGroup)
                    if controller.contactsSharedExternalEnabled {
                        Toggle("设为企业共享联系人", isOn: $extShared)
                    }
                }
                .navigationTitle("新建联系人")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("取消") { showNewExternalSheet = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("保存") {
                            Task {
                                await controller.createExternalContact(
                                    name: extName,
                                    company: extCompany.isEmpty ? nil : extCompany,
                                    phone: extPhone.isEmpty ? nil : extPhone,
                                    email: extEmail.isEmpty ? nil : extEmail,
                                    groupName: extGroup.isEmpty ? nil : extGroup,
                                    shared: extShared
                                )
                                extName = ""; extCompany = ""; extPhone = ""; extEmail = ""; extGroup = ""
                                showNewExternalSheet = false
                            }
                        }
                        .disabled(extName.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }
            }
        }
    }

    private func feishuEntryButton(title: String, subtitle: String, icon: String, tint: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 9)
                        .fill(tint.opacity(0.14))
                        .frame(width: 36, height: 36)
                    Image(systemName: icon)
                        .foregroundStyle(tint)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.body.weight(.medium)).foregroundStyle(theme.palette.onSurface)
                    Text(subtitle).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                }
                Spacer()
                Image(systemName: "chevron.right").font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
            }
        }
    }

    private func feishuAvatar(name: String, size: CGFloat) -> some View {
        let palette: [Color] = [.blue, .indigo, .teal, .green, .orange, .pink]
        let color = palette[abs(name.hashValue) % palette.count]
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let monogram = clean.count >= 2 && clean.count <= 4 ? String(clean.suffix(2)) : String(clean.prefix(2)).uppercased()
        return ZStack {
            Circle().fill(color).frame(width: size, height: size)
            Text(monogram.isEmpty ? "?" : monogram)
                .font(.system(size: size * 0.34, weight: .semibold))
                .foregroundStyle(.white)
        }
    }

    private func quickActionTile(icon: String, label: String, tint: Color, enabled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 6) {
                ZStack {
                    Circle()
                        .fill(enabled ? tint.opacity(0.14) : Color.secondary.opacity(0.1))
                        .frame(width: 42, height: 42)
                    Image(systemName: icon)
                        .foregroundStyle(enabled ? tint : .secondary)
                }
                Text(label)
                    .font(.caption2)
                    .foregroundStyle(enabled ? theme.palette.onSurface : .secondary)
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }

    private func exportToAppleContacts(name: String, phone: String?, email: String?, company: String?, jobTitle: String?) {
        #if canImport(Contacts)
        let store = CNContactStore()
        store.requestAccess(for: .contacts) { granted, _ in
            guard granted else { return }
            let contact = CNMutableContact()
            contact.givenName = name
            if let company, !company.isEmpty { contact.organizationName = company }
            if let jobTitle, !jobTitle.isEmpty { contact.jobTitle = jobTitle }
            if let phone, !phone.isEmpty {
                contact.phoneNumbers = [CNLabeledValue(label: CNLabelWork, value: CNPhoneNumber(stringValue: phone))]
            }
            if let email, !email.isEmpty {
                contact.emailAddresses = [CNLabeledValue(label: CNLabelWork, value: email as NSString)]
            }
            let saveReq = CNSaveRequest()
            saveReq.add(contact, toContainerWithIdentifier: nil)
            try? store.execute(saveReq)
        }
        #endif
    }
}
