package org.simplepoint.mobile.core.i18n

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * Shared business-record localized value contract aligned with SimplePoint's {@code @LocalizedField}
 * and {@code LocalizedText} JSON representation.
 */
@Serializable
data class LocalizedText(
    val defaultValue: String = "",
    val defaultLocale: String? = null,
    val translations: Map<String, String> = emptyMap()
) {
    /**
     * Resolves display text by exact BCP-47 match, language-prefix fallback, default locale, then
     * defaultValue, matching backend {@code LocalizedTexts}.
     */
    fun resolve(locale: String): String {
        val normalized = locale.trim().replace('_', '-')
        if (normalized.isNotEmpty()) {
            translations.entries.firstOrNull { it.key.equals(normalized, ignoreCase = true) }
                ?.value?.takeIf { it.isNotBlank() }?.let { return it }
            val languagePrefix = normalized.substringBefore('-')
            translations.entries.firstOrNull {
                it.key.substringBefore('-').equals(languagePrefix, ignoreCase = true)
            }?.value?.takeIf { it.isNotBlank() }?.let { return it }
        }
        if (!defaultLocale.isNullOrBlank()) {
            translations.entries.firstOrNull { it.key.equals(defaultLocale, ignoreCase = true) }
                ?.value?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return defaultValue
    }
}

/** Supported mobile UI language choices; `"system"` follows the OS locale dynamically. */
enum class AppLanguageOption(val code: String, val nativeLabel: String) {
    SYSTEM("system", "跟随系统 / System"),
    ZH_CN("zh-CN", "简体中文"),
    EN_US("en-US", "English"),
    JA_JP("ja-JP", "日本語");

    companion object {
        fun fromCode(code: String?): AppLanguageOption =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: SYSTEM

        fun resolveEffectiveLocale(preferenceCode: String?, systemLocale: String): String {
            val option = fromCode(preferenceCode)
            if (option != SYSTEM) return option.code
            val norm = systemLocale.trim().replace('_', '-').lowercase()
            return when {
                norm.startsWith("en") -> EN_US.code
                norm.startsWith("ja") -> JA_JP.code
                else -> ZH_CN.code
            }
        }
    }
}

/**
 * Lightweight message catalog translating platform {@code messageKey} error and UI identifiers
 * without matching raw English server exception text.
 */
class MessageCatalog(
    initialLocale: String = "zh-CN"
) {
    private var _locale: String = initialLocale
    var locale: String
        get() = _locale
        set(value) {
            if (_locale != value) {
                _locale = value
                _version.value += 1L
            }
        }

    private val _version = MutableStateFlow(0L)
    /** Monotonic revision incremented whenever server translations are merged or locale changes. */
    val version: StateFlow<Long> = _version.asStateFlow()

    private val serverOverrides = mutableMapOf<String, Map<String, String>>()
    private val loadedGlobalScopes = mutableSetOf<String>()
    private val loadedNamespacesByScope = mutableMapOf<String, MutableSet<String>>()

    fun registerBundle(bundleLocale: String, entries: Map<String, String>) {
        if (entries.isEmpty()) return
        val key = bundleLocale.trim().lowercase()
        serverOverrides[key] = (serverOverrides[key] ?: emptyMap()) + entries
        _version.value += 1L
    }

    /** Clears all server-fetched translation overrides (mandatory on server switch or sign-out). */
    fun clearServerCache() {
        serverOverrides.clear()
        loadedGlobalScopes.clear()
        loadedNamespacesByScope.clear()
        _version.value += 1L
    }

    fun isGlobalLoaded(serverId: String, bundleLocale: String): Boolean =
        scopeKey(serverId, bundleLocale) in loadedGlobalScopes

    fun markGlobalLoaded(serverId: String, bundleLocale: String) {
        loadedGlobalScopes.add(scopeKey(serverId, bundleLocale))
    }

    fun missingNamespaces(
        serverId: String,
        bundleLocale: String,
        requested: Collection<String>
    ): List<String> {
        val loaded = loadedNamespacesByScope[scopeKey(serverId, bundleLocale)].orEmpty()
        return requested
            .map { it.trim() }
            .filter { it.isNotEmpty() && it !in loaded }
            .distinct()
            .sorted()
    }

    fun markNamespacesLoaded(
        serverId: String,
        bundleLocale: String,
        namespaces: Collection<String>
    ) {
        val target = loadedNamespacesByScope.getOrPut(scopeKey(serverId, bundleLocale)) { linkedSetOf() }
        namespaces.map { it.trim() }.filter { it.isNotEmpty() }.forEach { target.add(it) }
    }

    private fun scopeKey(serverId: String, bundleLocale: String): String =
        "${serverId.trim()}|${bundleLocale.trim().lowercase()}"

    /** Returns the translated message for [messageKey], or null if no translation is registered. */
    fun lookup(messageKey: String?): String? {
        val clean = messageKey?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val exactLocale = _locale.trim().lowercase()
        val langPrefix = exactLocale.substringBefore('-')

        serverOverrides[exactLocale]?.get(clean)?.takeIf { it.isNotBlank() }?.let { return it }
        serverOverrides[langPrefix]?.get(clean)?.takeIf { it.isNotBlank() }?.let { return it }

        val builtin = when (langPrefix) {
            "en" -> BUILTIN_EN
            "ja" -> BUILTIN_JA
            else -> BUILTIN_ZH
        }
        return builtin[clean]?.takeIf { it.isNotBlank() }
    }

    fun translate(messageKey: String?, fallback: String? = null): String {
        if (messageKey.isNullOrBlank()) {
            return fallback?.takeIf { it.isNotBlank() } ?: defaultErrorFallback()
        }
        lookup(messageKey)?.let { return it }
        return fallback?.takeIf { it.isNotBlank() } ?: defaultErrorFallback()
    }

    /**
     * Resolves a SimplePoint resource/menu/role/directory label that may be an {@code i18n:<key>}
     * alias or a bare dotted message key (e.g. {@code menu.system.users}, {@code table.button.create})
     * aligned with PC Web {@code resolveResourceLabel.ts}. Never returns an untranslated {@code i18n:}
     * prefix when a fallback is available.
     */
    fun resolveResourceLabel(raw: String?, fallback: String = ""): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback
        if (trimmed.startsWith("i18n:")) {
            val key = trimmed.removePrefix("i18n:").trim()
            if (key.isEmpty()) return fallback
            val translated = lookup(key)
            if (translated != null && translated != key && !translated.startsWith("i18n:")) {
                return translated
            }
            return fallback
        }
        if (BARE_I18N_KEY_REGEX.matches(trimmed)) {
            val translated = lookup(trimmed)
            if (translated != null && !translated.startsWith("i18n:")) {
                return translated
            }
        }
        return trimmed
    }

    private fun defaultErrorFallback(): String = when {
        _locale.lowercase().startsWith("en") -> "Request failed"
        _locale.lowercase().startsWith("ja") -> "リクエストに失敗しました。しばらくしてからもう一度お試しください"
        else -> "请求失败，请稍后重试"
    }

    companion object {
        private val BARE_I18N_KEY_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_-]*(\\.[a-zA-Z0-9_-]+)+$")
        private val CAMEL_BOUNDARY_REGEX = Regex("([a-z0-9])([A-Z])")

        /** Base namespaces always needed for My Permissions, menus, directories, and standard actions. */
        val CORE_RESOURCE_NAMESPACES: List<String> = listOf(
            "menu",
            "table",
            "resources",
            "permissions",
            "profile",
            "personal",
            "common"
        )

        private val PREFIX_NAMESPACE_ALIASES: Map<String, List<String>> = mapOf(
            "app" to listOf("app-workbench", "applications"),
            "ai" to listOf(
                "ai-common", "ai-runtime", "ai-providers", "ai-models", "ai-catalog",
                "ai-knowledge-bases", "ai-mcp", "ai-api-keys", "ai-model-debug",
                "ai-billing", "ai-invocations"
            ),
            "dna" to listOf(
                "dna-dashboard", "dna-data-sources", "dna-data-models", "dna-data-assets",
                "dna-data-quality", "dna-dialects", "dna-drivers", "dna-metadata", "dna-runtime",
                "dna-federation-catalogs", "dna-federation-schemas", "dna-federation-views",
                "dna-federation-jdbc-users", "dna-federation-sql-console",
                "dna-federation-query-policies", "dna-federation-query-templates",
                "dna-federation-query-audits"
            ),
            "monitoring" to listOf(
                "monitoring-login-logs", "monitoring-error-logs", "monitoring-redis",
                "monitoring-resource-grant-logs", "monitoring-endpoint-rate-limit-rules",
                "monitoring-service-rate-limit-rules"
            ),
            "rbac" to listOf(
                "users", "roles", "resources", "permissions", "tenants",
                "organizations", "packages", "data-scopes", "field-scopes"
            ),
            "oauth" to listOf("clients", "credentials", "external-identity-providers"),
            "external-idp" to listOf("external-identity-providers"),
            "i18n" to listOf("languages", "messages", "namespaces", "countries", "regions", "timezones")
        )

        /**
         * Derives candidate SimplePoint i18n namespaces from raw resource labels, directory paths,
         * and permission codes (e.g. {@code i18n:table.button.create}, {@code i18n:menu.workflow.tasks},
         * {@code i18n:workCalendars.button.configDays}, {@code i18n:ai.providers.button.test}).
         */
        fun inferNamespaces(rawValues: Collection<String?>): Set<String> {
            val out = linkedSetOf<String>()
            out.addAll(CORE_RESOURCE_NAMESPACES)
            fun collectFromParts(parts: List<String>) {
                if (parts.isEmpty()) return
                val p0 = parts[0]
                val p0Kebab = toKebabCase(p0)
                out.add(p0)
                out.add(p0Kebab)
                PREFIX_NAMESPACE_ALIASES[p0]?.let { out.addAll(it) }
                PREFIX_NAMESPACE_ALIASES[p0Kebab]?.let { out.addAll(it) }
                if (parts.size >= 2) {
                    val p1Kebab = toKebabCase(parts[1])
                    out.add("$p0-${parts[1]}")
                    out.add("$p0Kebab-$p1Kebab")
                }
                if (parts.size >= 3) {
                    val p1Kebab = toKebabCase(parts[1])
                    val p2Kebab = toKebabCase(parts[2])
                    out.add("$p0-${parts[1]}-${parts[2]}")
                    out.add("$p0Kebab-$p1Kebab-$p2Kebab")
                }
            }
            for (raw in rawValues) {
                val trimmed = raw?.trim().orEmpty()
                if (trimmed.isEmpty()) continue
                val key = when {
                    trimmed.startsWith("i18n:") -> trimmed.removePrefix("i18n:").trim()
                    BARE_I18N_KEY_REGEX.matches(trimmed) -> trimmed
                    else -> continue
                }
                val parts = key.split('.').filter { it.isNotBlank() }
                if (parts.isEmpty()) continue
                collectFromParts(parts)
                if (parts[0].equals("menu", ignoreCase = true) && parts.size >= 2) {
                    collectFromParts(parts.drop(1))
                }
            }
            return out
        }

        private fun toKebabCase(segment: String): String =
            CAMEL_BOUNDARY_REGEX.replace(segment, "$1-$2").lowercase()

        private val BUILTIN_ZH: Map<String, String> = mapOf(
            "permissions.unavailable" to "名称暂不可用",
            "resources.type.GROUP" to "目录",
            "resources.type.MODULE" to "模块",
            "resources.type.PAGE" to "页面",
            "resources.type.FEATURE" to "资源",
            "resources.type.ACTION" to "操作",
            "resources.type.API" to "接口",
            "profile.access.featureType" to "资源",
            "profile.access.otherType" to "其他权限",
            // Auth, HTTP & Transport
            "common.error.authenticationRequired" to "登录状态已失效，请重新登录",
            "error.badRequest" to "提交的内容或参数有误，请检查后重试",
            "error.unauthorized" to "登录状态已失效，请重新登录",
            "error.forbidden" to "暂无权限执行此操作",
            "error.notFound" to "请求的内容不存在或已被删除",
            "error.methodNotAllowed" to "当前操作不受支持，请刷新后重试",
            "error.requestTimeout" to "请求响应超时，请稍后重试",
            "error.conflict" to "数据已被他人修改，请刷新后重试",
            "error.payloadTooLarge" to "上传的内容或文件过大，请压缩或精简后重试",
            "error.unsupportedMediaType" to "不支持的文件格式，请更换文件后重试",
            "error.unprocessable" to "提交的内容未通过校验，请检查后重试",
            "error.tooManyRequests" to "操作过于频繁，请稍后再试",
            "error.server" to "服务暂时不可用，请稍后重试",
            "error.badGateway" to "服务正在启动或维护中，请稍后重试",
            "error.serviceUnavailable" to "服务当前繁忙或正在维护，请稍后重试",
            "error.gatewayTimeout" to "服务器处理超时，请稍后重试",
            "error.network" to "网络连接异常，请检查网络设置后重试",
            "error.offline" to "当前网络不可用，请检查 Wi-Fi 或移动数据连接后重试",
            "error.dnsFailed" to "无法解析服务器地址，请检查当前网络或服务器域名",
            "error.dnsFailedConnect" to "无法解析服务器域名，请核对服务器地址并检查网络（内网地址请先连接企业网络或 VPN）",
            "error.connectionRefused" to "无法连接到服务器，服务可能正在维护或暂未开放，请稍后重试",
            "error.connectionReset" to "与服务器的连接意外中断，请检查网络稳定性后重试",
            "error.timeout" to "连接服务器超时，请检查网络状况后重试",
            "error.tlsCertificate" to "安全连接证书校验失败，请联系管理员检查服务器证书",
            "error.tlsCertificateConnect" to "HTTPS 证书不受系统信任：若服务器使用自签或企业私有 CA，请先在手机「设置 → 安全 → 加密与凭据 → 安装证书 → CA 证书」安装根证书后重试，或换用受信任的 HTTPS 证书",
            "error.cleartextBlocked" to "系统已拦截不安全的明文 HTTP 连接，请改用 HTTPS 服务器地址",
            "error.badResponse" to "服务器返回的数据格式异常，请稍后重试或联系管理员",
            "error.tenantRequired" to "请先选择工作空间后再操作",
            // Contextual fallbacks
            "error.context.general" to "操作未能完成，请稍后重试",
            "error.context.serverConnect" to "无法连接目标服务器，请核对地址与网络后重试",
            "error.context.login" to "登录未能完成，请重新登录",
            "error.context.sessionRefresh" to "登录状态刷新失败，请检查网络后重试",
            "error.context.load" to "加载失败，请下拉刷新或稍后重试",
            "error.context.loadMore" to "加载更多失败，请点击重试",
            "error.context.submit" to "提交失败，请检查填写内容后重试",
            "error.context.upload" to "上传失败，请检查网络或文件后重试",
            "error.context.download" to "下载失败，请检查网络后重试",
            "error.context.delete" to "删除失败，请稍后重试",
            "error.context.verify" to "核验失败，请稍后重试",
            "error.context.share" to "共享操作失败，请稍后重试",
            "error.context.qrScan" to "二维码无效或已过期，请刷新二维码后重试",
            "error.context.updateCheck" to "检查更新失败，请检查网络后重试",
            "error.context.camera" to "无法启动相机，请确认相机未被其他应用占用并已授予权限",
            "error.context.location" to "定位失败，请检查定位权限与系统定位服务后重试",
            "error.context.biometric" to "身份验证未通过，请重试",
            // OAuth / Login
            "oauth.error.cancelled" to "已取消登录",
            "oauth.error.accessDenied" to "已取消或拒绝登录授权",
            "oauth.error.invalidGrant" to "登录授权已过期，请重新登录",
            "oauth.error.invalidRequest" to "登录请求无效，请重新发起登录",
            "oauth.error.invalidClient" to "当前客户端未获该服务器授权，请联系管理员",
            "oauth.error.serverError" to "认证服务暂时异常，请稍后重试",
            "oauth.error.temporarilyUnavailable" to "认证服务暂时不可用，请稍后重试",
            "oauth.error.stateMismatch" to "本次登录安全校验未通过，请重新发起登录",
            "oauth.error.missingCode" to "未获取到有效登录凭证，请重新登录",
            "oauth.error.callbackInvalid" to "登录返回信息无效，请重新登录",
            "oauth.error.expiredSession" to "登录状态已过期",
            "oauth.error.notLoggedIn" to "当前尚未登录，请先登录账号",
            // App / Form Runtime
            "app.form.validation.failed" to "表单数据校验未通过，请核对标注项",
            "app.error.RECORD_NOT_FOUND" to "该单据不存在或已被删除",
            "app.error.RECORD_CONFLICT" to "单据已被他人修改，请刷新后重新编辑",
            "app.error.RECORD_INVALID" to "表单填写内容未通过校验，请核对必填项与格式",
            "app.error.RECORD_OPERATION_REJECTED" to "当前单据状态不允许执行此操作",
            "app.error.RECORD_OPERATION_FAILED" to "单据保存失败，请稍后重试",
            "app.error.RECORD_REFERENCE_CONFLICT" to "该单据已被其他记录引用，暂无法删除",
            "app.error.PAGE_NOT_FOUND" to "应用页面不存在或已下线",
            "app.error.PAGE_NOT_PUBLISHED" to "该应用页面尚未发布，暂无法访问",
            "app.error.APPLICATION_NOT_FOUND" to "所属应用不存在或已停用",
            "app.error.RESOURCE_ACCESS_DENIED" to "您暂无访问该应用页面的权限",
            "app.error.RUNTIME_UNAVAILABLE" to "应用表单服务暂时不可用，请稍后重试",
            "app.error.RUNTIME_VERSION_CONFLICT" to "表单已发布新版本，请重新打开页面后再提交",
            "app.error.TENANT_CONTEXT_REQUIRED" to "请先切换到企业工作空间后再操作",
            "app.error.ACTOR_CONTEXT_REQUIRED" to "登录状态已失效，请重新登录",
            // Discovery & Mobile Release
            "mobile.discovery.upgradeRequired" to "当前客户端版本过低，请更新后继续使用",
            "mobileRelease.error.notFound" to "未找到对应的客户端安装包",
            "mobileRelease.error.packageNotAvailable" to "该版本安装包暂不可下载，请联系管理员",
            "mobileRelease.error.releaseNotPublished" to "该版本尚未正式发布",
            "mobileRelease.error.packageDownloadFailed" to "安装包下载失败，请稍后重试",
            "mobileRelease.error.storageUnavailable" to "文件存储服务暂时不可用，请稍后重试",
            // Invoice
            "invoice.error.notFound" to "发票不存在或已被删除",
            "invoice.error.accessDenied" to "您暂无查看或操作该发票的权限",
            "invoice.error.duplicateExists" to "该发票已在票夹中存在，请勿重复录入",
            "invoice.error.sharedReuseAvailable" to "该发票已在共享票夹中，可直接选择复用剩余额度",
            "invoice.error.quotaExceeded" to "本次分配金额超过发票可用余额，请调小金额",
            "invoice.error.splitModeConflict" to "同一张发票不支持混用不同的拆分方式",
            "invoice.error.complianceBlocked" to "发票未通过合规校验，暂无法提交报销",
            "invoice.error.riskBlocked" to "该发票存在红冲、作废等风险预警，暂不允许使用",
            "invoice.error.parseFailed" to "发票识别失败，请拍摄更清晰的照片或改为手工录入",
            "invoice.error.shareDisabled" to "当前企业暂未开启发票共享功能",
            "invoice.error.shareLimitExceeded" to "共享额度超过发票可用余额，请调整金额",
            "invoice.error.inUse" to "该发票已被报销单占用，暂无法修改或删除",
            "invoice.error.conflict" to "发票可用额度已发生变化，请刷新后重试",
            "invoice.error.invalidRequest" to "发票信息不完整或格式有误，请核对后重试",
            "invoice.error.idempotencyKeyConflict" to "请勿重复提交相同的发票操作",
            "invoice.error.providerNotFound" to "尚未配置可用的发票识别或验真服务，请联系管理员",
            "invoice.error.scopeUnsupported" to "当前工作空间暂不支持发票功能",
            "invoice.error.internalError" to "发票服务暂时异常，请稍后重试",
            // Workflow
            "workflow.error.FORBIDDEN" to "您没有权限处理该审批事项",
            "workflow.error.formPageAccessDenied" to "您暂无权限查看该审批关联的表单详情",
            "workflow.error.REMIND_COOLDOWN" to "催办过于频繁，请稍后再试",
            "workflow.error.DIRECTORY_PREPARING" to "审批数据正在同步准备中，请稍后重试",
            // Contacts
            "contacts.error.memberNotFound" to "未找到该成员信息",
            "contacts.error.externalNotFound" to "未找到该外部联系人",
            "contacts.error.orgDirectoryUnavailable" to "当前工作空间暂未启用组织通讯录",
            "contacts.error.invalidPhone" to "手机号格式不正确，请核对后重试",
            "contacts.error.invalidEmail" to "邮箱格式不正确，请核对后重试",
            "contacts.error.nameRequired" to "请填写联系人姓名",
            "contacts.error.conflict" to "联系人信息已被更新，请刷新后重试",
            "contacts.error.invalidRequest" to "联系人信息填写有误，请检查后重试",
            // Portal
            "portal.error.notFound" to "门户不存在或已下线",
            "portal.error.viewForbidden" to "您暂无查看该门户的权限",
            "portal.error.switchForbidden" to "您暂无切换到该门户的权限",
            "portal.error.customizeForbidden" to "当前门户不支持个人自定义布局",
            "portal.error.customizationDisabled" to "管理员已关闭门户个性化布局功能",
            "portal.error.versionConflict" to "门户配置已更新，请刷新后重试",
            // Mail / Email Verification
            "mail.error.notConfigured" to "系统尚未配置发信邮箱服务，请联系管理员",
            "mail.error.smtpSendFailed" to "验证邮件发送失败，请稍后重试或联系管理员",
            "mail.error.invalidEmail" to "邮箱地址格式不正确，请核对后重试",
            // Attendance
            "attendance.error.invalidCommand" to "考勤打卡参数无效",
            "attendance.error.idempotencyRequired" to "缺少有效的幂等令牌，请重试",
            "attendance.error.replayDetected" to "检测到重复打卡请求，请勿重复提交",
            "attendance.error.mockLocationRejected" to "检测到模拟定位或位置伪造，本次打卡已被拒绝",
            "attendance.error.outsideGeofence" to "当前位置不在考勤围栏或企业 Wi-Fi 范围内，请切换外勤打卡",
            "attendance.error.fieldWorkReasonRequired" to "外勤打卡必须填写外勤事由",
            "attendance.error.fieldWorkPhotoRequired" to "外勤打卡必须上传现场实时拍照附件",
            "attendance.error.invalidCoordinates" to "定位经纬度坐标无效",
            "attendance.error.coordinateSystemRequired" to "定位信息缺少坐标系声明",
            "attendance.error.invalidMonth" to "考勤统计月份格式无效",
            "attendance.error.conflict" to "考勤记录或配置已变更，请刷新后重试",
            "attendance.error.periodLocked" to "该考勤周期已锁定，暂无法提交打卡",
            // Account Security / OIDC / External IDP
            "oidc.account.session.notFound" to "未找到对应的在线设备会话或会话已下线",
            "oidc.account.error.invalidRequest" to "账号安全操作参数无效，请刷新后重试",
            "oidc.error.invalidRequest" to "账号安全请求无效，请刷新后重试",
            "oidc.error.operationConflict" to "操作状态已变更，请刷新后重试",
            "external-idp.binding.INVALID_INPUT" to "第三方账号绑定参数无效",
            "external-idp.binding.PROVIDER_UNAVAILABLE" to "该第三方登录方式暂不可用或未启用",
            "external-idp.binding.SUBJECT_IN_USE" to "该第三方账号已绑定到其他用户",
            "external-idp.binding.ACCOUNT_IN_USE" to "当前账号已绑定该第三方登录方式",
            "external-idp.binding.BINDING_REVOKED" to "第三方账号绑定已失效，请重新绑定",
            "external-idp.binding.NOT_LINKED" to "当前账号尚未绑定该第三方登录方式"
        )

        private val BUILTIN_EN: Map<String, String> = mapOf(
            "permissions.unavailable" to "Name unavailable",
            "resources.type.GROUP" to "Directory",
            "resources.type.MODULE" to "Module",
            "resources.type.PAGE" to "Page",
            "resources.type.FEATURE" to "Resource",
            "resources.type.ACTION" to "Action",
            "resources.type.API" to "API",
            "profile.access.featureType" to "Resource",
            "profile.access.otherType" to "Other",
            // Auth, HTTP & Transport
            "common.error.authenticationRequired" to "Your session has expired. Please sign in again.",
            "error.badRequest" to "Invalid request. Please check your input and try again.",
            "error.unauthorized" to "Your session has expired. Please sign in again.",
            "error.forbidden" to "You do not have permission to perform this action.",
            "error.notFound" to "Requested resource was not found.",
            "error.methodNotAllowed" to "This action is not supported. Please refresh and try again.",
            "error.requestTimeout" to "The request timed out. Please try again.",
            "error.conflict" to "Data was modified concurrently. Please refresh and retry.",
            "error.payloadTooLarge" to "The file or content is too large. Please reduce its size and try again.",
            "error.unsupportedMediaType" to "Unsupported file format. Please choose another file.",
            "error.unprocessable" to "Validation failed. Please review your input and try again.",
            "error.tooManyRequests" to "Too many requests. Please try again shortly.",
            "error.server" to "Service temporarily unavailable. Please try again later.",
            "error.badGateway" to "Service is starting up or under maintenance. Please try again shortly.",
            "error.serviceUnavailable" to "Service is temporarily busy or under maintenance. Please try again shortly.",
            "error.gatewayTimeout" to "Server took too long to respond. Please try again.",
            "error.network" to "Network error. Please check your connection and try again.",
            "error.offline" to "No internet connection. Please check Wi-Fi or mobile data and try again.",
            "error.dnsFailed" to "Could not resolve the server address. Please check your network or server URL.",
            "error.dnsFailedConnect" to "Could not resolve the server hostname. Check the address and network (connect to VPN for intranet hosts).",
            "error.connectionRefused" to "Could not reach the server. It may be down or under maintenance. Please try again later.",
            "error.connectionReset" to "Connection to the server was interrupted. Please check your network and try again.",
            "error.timeout" to "Connection timed out. Please check your network and try again.",
            "error.tlsCertificate" to "Secure certificate verification failed. Please contact your administrator.",
            "error.tlsCertificateConnect" to "HTTPS certificate is not trusted by this device. If your server uses a private CA, install the root CA certificate in system settings first.",
            "error.cleartextBlocked" to "Insecure HTTP connections are blocked. Please use an HTTPS server URL.",
            "error.badResponse" to "Received an unexpected response from the server. Please try again later.",
            "error.tenantRequired" to "Please select a workspace before continuing.",
            // Contextual fallbacks
            "error.context.general" to "Action failed. Please try again.",
            "error.context.serverConnect" to "Could not connect to the server. Please verify the address and network.",
            "error.context.login" to "Sign-in could not be completed. Please try again.",
            "error.context.sessionRefresh" to "Could not refresh your session. Please check your network and try again.",
            "error.context.load" to "Failed to load data. Pull to refresh or try again later.",
            "error.context.loadMore" to "Failed to load more. Tap to retry.",
            "error.context.submit" to "Submission failed. Please check your input and try again.",
            "error.context.upload" to "Upload failed. Please check your network or file and try again.",
            "error.context.download" to "Download failed. Please check your network and try again.",
            "error.context.delete" to "Delete failed. Please try again.",
            "error.context.verify" to "Verification failed. Please try again.",
            "error.context.share" to "Share action failed. Please try again.",
            "error.context.qrScan" to "Invalid or expired QR code. Please refresh it and scan again.",
            "error.context.updateCheck" to "Could not check for updates. Please check your network.",
            "error.context.camera" to "Could not open the camera. Make sure camera permission is granted and not in use.",
            "error.context.location" to "Could not determine your location. Check location permissions and GPS settings.",
            "error.context.biometric" to "Authentication failed. Please try again.",
            // OAuth / Login
            "oauth.error.cancelled" to "Sign-in cancelled.",
            "oauth.error.accessDenied" to "Sign-in authorization was cancelled or denied.",
            "oauth.error.invalidGrant" to "Your sign-in session has expired. Please sign in again.",
            "oauth.error.invalidRequest" to "Invalid sign-in request. Please start again.",
            "oauth.error.invalidClient" to "This app is not authorized for the server. Contact your administrator.",
            "oauth.error.serverError" to "Authentication service encountered an error. Please try again later.",
            "oauth.error.temporarilyUnavailable" to "Authentication service is temporarily unavailable.",
            "oauth.error.stateMismatch" to "Sign-in security check failed. Please sign in again.",
            "oauth.error.missingCode" to "Missing sign-in credentials. Please try signing in again.",
            "oauth.error.callbackInvalid" to "Invalid sign-in callback. Please try signing in again.",
            "oauth.error.expiredSession" to "Your session has expired",
            "oauth.error.notLoggedIn" to "You are not signed in yet. Please sign in first.",
            // App / Form Runtime
            "app.form.validation.failed" to "Form validation failed. Please review highlighted fields.",
            "app.error.RECORD_NOT_FOUND" to "This record does not exist or has been deleted.",
            "app.error.RECORD_CONFLICT" to "This record was updated by someone else. Please refresh and try again.",
            "app.error.RECORD_INVALID" to "Some fields are invalid. Please check required inputs and formats.",
            "app.error.RECORD_OPERATION_REJECTED" to "This action is not allowed in the record's current state.",
            "app.error.RECORD_OPERATION_FAILED" to "Could not save the record. Please try again.",
            "app.error.RECORD_REFERENCE_CONFLICT" to "This record is referenced elsewhere and cannot be deleted.",
            "app.error.PAGE_NOT_FOUND" to "This page does not exist or is offline.",
            "app.error.PAGE_NOT_PUBLISHED" to "This page is not published yet.",
            "app.error.APPLICATION_NOT_FOUND" to "This application does not exist or is disabled.",
            "app.error.RESOURCE_ACCESS_DENIED" to "You do not have access to this page.",
            "app.error.RUNTIME_UNAVAILABLE" to "Form runtime is temporarily unavailable. Please try again.",
            "app.error.RUNTIME_VERSION_CONFLICT" to "A newer version of this form was published. Please reopen the page.",
            "app.error.TENANT_CONTEXT_REQUIRED" to "Please switch to an organization workspace first.",
            "app.error.ACTOR_CONTEXT_REQUIRED" to "Your session has expired. Please sign in again.",
            // Discovery & Mobile Release
            "mobile.discovery.upgradeRequired" to "This app version is no longer supported by the server. Please update.",
            "mobileRelease.error.notFound" to "App installation package was not found.",
            "mobileRelease.error.packageNotAvailable" to "This update package is currently unavailable.",
            "mobileRelease.error.releaseNotPublished" to "This release has not been published yet.",
            "mobileRelease.error.packageDownloadFailed" to "Failed to download the update package. Please try again.",
            "mobileRelease.error.storageUnavailable" to "File storage is temporarily unavailable. Please try again.",
            // Invoice
            "invoice.error.notFound" to "Invoice not found or already deleted.",
            "invoice.error.accessDenied" to "You do not have permission to access this invoice.",
            "invoice.error.duplicateExists" to "This invoice is already in your wallet.",
            "invoice.error.sharedReuseAvailable" to "This invoice is already shared with you and ready to reuse.",
            "invoice.error.quotaExceeded" to "Requested amount exceeds the invoice's remaining balance.",
            "invoice.error.splitModeConflict" to "Different split modes cannot be mixed on the same invoice.",
            "invoice.error.complianceBlocked" to "This invoice did not pass compliance checks.",
            "invoice.error.riskBlocked" to "This invoice has an active risk alert and cannot be used.",
            "invoice.error.parseFailed" to "Could not recognize the invoice. Please retake a clearer photo or enter it manually.",
            "invoice.error.shareDisabled" to "Invoice sharing is disabled in this workspace.",
            "invoice.error.shareLimitExceeded" to "Share limit exceeds the invoice's available balance.",
            "invoice.error.inUse" to "This invoice is already linked to a claim and cannot be modified.",
            "invoice.error.conflict" to "Invoice balance changed concurrently. Please refresh and try again.",
            "invoice.error.invalidRequest" to "Invalid invoice details. Please review and try again.",
            "invoice.error.idempotencyKeyConflict" to "Duplicate invoice submission detected.",
            "invoice.error.providerNotFound" to "No invoice OCR or verification provider is configured.",
            "invoice.error.scopeUnsupported" to "Invoices are not supported in the current workspace.",
            "invoice.error.internalError" to "Invoice service encountered an error. Please try again.",
            // Workflow
            "workflow.error.FORBIDDEN" to "You do not have permission to act on this approval.",
            "workflow.error.formPageAccessDenied" to "You do not have permission to view the linked form.",
            "workflow.error.REMIND_COOLDOWN" to "Reminder sent recently. Please wait before reminding again.",
            "workflow.error.DIRECTORY_PREPARING" to "Workflow data is being prepared. Please try again shortly.",
            // Contacts
            "contacts.error.memberNotFound" to "Member not found.",
            "contacts.error.externalNotFound" to "External contact not found.",
            "contacts.error.orgDirectoryUnavailable" to "Organization directory is not enabled in this workspace.",
            "contacts.error.invalidPhone" to "Invalid phone number format.",
            "contacts.error.invalidEmail" to "Invalid email address format.",
            "contacts.error.nameRequired" to "Contact name is required.",
            "contacts.error.conflict" to "Contact was updated concurrently. Please refresh.",
            "contacts.error.invalidRequest" to "Invalid contact details. Please review and try again.",
            // Portal
            "portal.error.notFound" to "Portal not found or offline.",
            "portal.error.viewForbidden" to "You do not have permission to view this portal.",
            "portal.error.switchForbidden" to "You do not have permission to switch to this portal.",
            "portal.error.customizeForbidden" to "Customizing this portal layout is not allowed.",
            "portal.error.customizationDisabled" to "Portal customization is disabled by your administrator.",
            "portal.error.versionConflict" to "Portal layout changed concurrently. Please refresh.",
            // Mail
            "mail.error.notConfigured" to "Email service is not configured yet. Please contact your administrator.",
            "mail.error.smtpSendFailed" to "Failed to send verification email. Please try again later.",
            "mail.error.invalidEmail" to "Invalid email address format.",
            // Attendance
            "attendance.error.invalidCommand" to "Invalid attendance punch request.",
            "attendance.error.idempotencyRequired" to "Missing idempotency token. Please retry.",
            "attendance.error.replayDetected" to "Duplicate punch replay detected.",
            "attendance.error.mockLocationRejected" to "Mock or simulated location detected. Punch rejected.",
            "attendance.error.outsideGeofence" to "Outside office geofence and corporate Wi-Fi. Use field-work check-in.",
            "attendance.error.fieldWorkReasonRequired" to "Field-work check-in requires a reason.",
            "attendance.error.fieldWorkPhotoRequired" to "Field-work check-in requires a live camera photo.",
            "attendance.error.invalidCoordinates" to "Invalid latitude or longitude coordinates.",
            "attendance.error.coordinateSystemRequired" to "Coordinate system declaration is required.",
            "attendance.error.invalidMonth" to "Invalid attendance month format.",
            "attendance.error.conflict" to "Attendance record changed concurrently. Please refresh.",
            "attendance.error.periodLocked" to "This attendance period is locked.",
            // Account Security / OIDC / External IDP
            "oidc.account.session.notFound" to "Online device session not found or already revoked.",
            "oidc.account.error.invalidRequest" to "Invalid account security request. Please refresh and try again.",
            "oidc.error.invalidRequest" to "Invalid account security request. Please refresh and try again.",
            "oidc.error.operationConflict" to "Operation state changed. Please refresh and try again.",
            "external-idp.binding.INVALID_INPUT" to "Invalid external account linking parameters.",
            "external-idp.binding.PROVIDER_UNAVAILABLE" to "This external sign-in provider is unavailable or disabled.",
            "external-idp.binding.SUBJECT_IN_USE" to "This external account is already linked to another user.",
            "external-idp.binding.ACCOUNT_IN_USE" to "Your account is already linked to this provider.",
            "external-idp.binding.BINDING_REVOKED" to "External account link was revoked. Please link again.",
            "external-idp.binding.NOT_LINKED" to "This external provider is not linked to your account."
        )

        private val BUILTIN_JA: Map<String, String> = mapOf(
            "permissions.unavailable" to "名称未設定",
            "resources.type.GROUP" to "ディレクトリ",
            "resources.type.MODULE" to "モジュール",
            "resources.type.PAGE" to "ページ",
            "resources.type.FEATURE" to "リソース",
            "resources.type.ACTION" to "操作",
            "resources.type.API" to "API",
            "profile.access.featureType" to "リソース",
            "profile.access.otherType" to "その他",
            // Auth, HTTP & Transport
            "common.error.authenticationRequired" to "セッションの有効期限が切れました。再度ログインしてください。",
            "error.badRequest" to "入力内容またはパラメータに誤りがあります。確認して再試行してください。",
            "error.unauthorized" to "セッションの有効期限が切れました。再度ログインしてください。",
            "error.forbidden" to "この操作を行う権限がありません。",
            "error.notFound" to "対象のデータが見つからないか、削除されています。",
            "error.methodNotAllowed" to "この操作はサポートされていません。画面を更新して再試行してください。",
            "error.requestTimeout" to "リクエストがタイムアウトしました。しばらくしてから再試行してください。",
            "error.conflict" to "データが他のユーザーによって更新されました。再読み込みしてください。",
            "error.payloadTooLarge" to "ファイルサイズが大きすぎます。サイズを縮小して再試行してください。",
            "error.unsupportedMediaType" to "対応していないファイル形式です。別のファイルを選択してください。",
            "error.unprocessable" to "入力内容の検証に失敗しました。内容を確認して再試行してください。",
            "error.tooManyRequests" to "リクエストが多すぎます。しばらくしてから再試行してください。",
            "error.server" to "サービスが一時的に利用できません。しばらくしてから再試行してください。",
            "error.badGateway" to "サービスを起動中またはメンテナンス中です。しばらくしてから再試行してください。",
            "error.serviceUnavailable" to "サービスが混雑しているかメンテナンス中です。しばらくしてから再試行してください。",
            "error.gatewayTimeout" to "サーバーの応答がタイムアウトしました。しばらくしてから再試行してください。",
            "error.network" to "ネットワークエラーが発生しました。接続状態を確認してください。",
            "error.offline" to "インターネットに接続されていません。Wi-Fiまたはモバイルデータ通信を確認してください。",
            "error.dnsFailed" to "サーバーアドレスを解決できません。ネットワークまたはサーバーURLを確認してください。",
            "error.dnsFailedConnect" to "サーバーのドメインを解決できません。アドレスとネットワーク（社内環境はVPN）を確認してください。",
            "error.connectionRefused" to "サーバーに接続できません。メンテナンス中または停止中の可能性があります。",
            "error.connectionReset" to "サーバーとの接続が中断されました。通信環境を確認して再試行してください。",
            "error.timeout" to "サーバーへの接続がタイムアウトしました。通信環境を確認して再試行してください。",
            "error.tlsCertificate" to "安全な接続の証明書検証に失敗しました。管理者にお問い合わせください。",
            "error.tlsCertificateConnect" to "HTTPS証明書がシステムに信頼されていません。プライベートCAをご利用の場合は端末にルートCA証明書をインストールしてください。",
            "error.cleartextBlocked" to "安全でないHTTP接続はブロックされました。HTTPSのURLを使用してください。",
            "error.badResponse" to "サーバーから予期しない応答を受信しました。しばらくしてから再試行してください。",
            "error.tenantRequired" to "ワークスペースを選択してから操作してください。",
            // Contextual fallbacks
            "error.context.general" to "操作を完了できませんでした。しばらくしてから再試行してください。",
            "error.context.serverConnect" to "サーバーに接続できませんでした。アドレスとネットワークを確認してください。",
            "error.context.login" to "ログインを完了できませんでした。再度ログインしてください。",
            "error.context.sessionRefresh" to "ログイン状態の更新に失敗しました。ネットワークを確認して再試行してください。",
            "error.context.load" to "読み込みに失敗しました。下に引いて更新するか再試行してください。",
            "error.context.loadMore" to "追加の読み込みに失敗しました。タップして再試行してください。",
            "error.context.submit" to "送信に失敗しました。入力内容を確認して再試行してください。",
            "error.context.upload" to "アップロードに失敗しました。通信環境やファイルを確認してください。",
            "error.context.download" to "ダウンロードに失敗しました。通信環境を確認して再試行してください。",
            "error.context.delete" to "削除に失敗しました。しばらくしてから再試行してください。",
            "error.context.verify" to "検証に失敗しました。しばらくしてから再試行してください。",
            "error.context.share" to "共有操作に失敗しました。しばらくしてから再試行してください。",
            "error.context.qrScan" to "QRコードが無効または期限切れです。更新して再スキャンしてください。",
            "error.context.updateCheck" to "アップデートの確認に失敗しました。通信環境を確認してください。",
            "error.context.camera" to "カメラを起動できません。カメラ権限と他のアプリでの使用状況を確認してください。",
            "error.context.location" to "位置情報を取得できませんでした。位置情報権限と設定を確認してください。",
            "error.context.biometric" to "本人確認に失敗しました。もう一度お試しください。",
            // OAuth / Login
            "oauth.error.cancelled" to "ログインをキャンセルしました。",
            "oauth.error.accessDenied" to "ログイン認証がキャンセルまたは拒否されました。",
            "oauth.error.invalidGrant" to "ログイン認証の有効期限が切れました。再度ログインしてください。",
            "oauth.error.invalidRequest" to "ログインリクエストが無効です。最初からやり直してください。",
            "oauth.error.invalidClient" to "このアプリはサーバーに認可されていません。管理者にお問い合わせください。",
            "oauth.error.serverError" to "認証サービスでエラーが発生しました。しばらくしてから再試行してください。",
            "oauth.error.temporarilyUnavailable" to "認証サービスは一時的に利用できません。",
            "oauth.error.stateMismatch" to "ログインのセキュリティ検証に失敗しました。再度ログインしてください。",
            "oauth.error.missingCode" to "ログイン認証情報を取得できませんでした。再度ログインしてください。",
            "oauth.error.callbackInvalid" to "ログインの応答情報が無効です。再度ログインしてください。",
            "oauth.error.expiredSession" to "セッションの有効期限が切れました",
            "oauth.error.notLoggedIn" to "まだログインしていません。先にログインしてください。",
            // App / Form Runtime
            "app.form.validation.failed" to "フォームの入力検証に失敗しました。",
            "app.error.RECORD_NOT_FOUND" to "対象のデータが見つからないか、削除されています。",
            "app.error.RECORD_CONFLICT" to "他のユーザーによって更新されました。再読み込みしてください。",
            "app.error.RECORD_INVALID" to "入力内容に不備があります。必須項目と形式を確認してください。",
            "app.error.RECORD_OPERATION_REJECTED" to "現在のステータスではこの操作を実行できません。",
            "app.error.RECORD_OPERATION_FAILED" to "保存に失敗しました。しばらくしてから再試行してください。",
            "app.error.RECORD_REFERENCE_CONFLICT" to "他のデータから参照されているため削除できません。",
            "app.error.PAGE_NOT_FOUND" to "ページが見つからないか、公開が停止されています。",
            "app.error.PAGE_NOT_PUBLISHED" to "このページはまだ公開されていません。",
            "app.error.APPLICATION_NOT_FOUND" to "アプリが見つからないか、無効化されています。",
            "app.error.RESOURCE_ACCESS_DENIED" to "このページへアクセスする権限がありません。",
            "app.error.RUNTIME_UNAVAILABLE" to "フォームサービスが一時的に利用できません。",
            "app.error.RUNTIME_VERSION_CONFLICT" to "フォームが更新されました。ページを開き直してください。",
            "app.error.TENANT_CONTEXT_REQUIRED" to "組織ワークスペースに切り替えてから操作してください。",
            "app.error.ACTOR_CONTEXT_REQUIRED" to "セッションの有効期限が切れました。再度ログインしてください。",
            // Discovery & Mobile Release
            "mobile.discovery.upgradeRequired" to "アプリバージョンが古いため、最新バージョンへ更新してください。",
            "mobileRelease.error.notFound" to "インストールパッケージが見つかりません。",
            "mobileRelease.error.packageNotAvailable" to "このバージョンのパッケージは現在ダウンロードできません。",
            "mobileRelease.error.releaseNotPublished" to "このバージョンはまだ公開されていません。",
            "mobileRelease.error.packageDownloadFailed" to "パッケージのダウンロードに失敗しました。",
            "mobileRelease.error.storageUnavailable" to "ストレージサービスが一時的に利用できません。",
            // Invoice
            "invoice.error.notFound" to "請求書・領収書が見つからないか削除されています。",
            "invoice.error.accessDenied" to "この請求書・領収書へのアクセス権限がありません。",
            "invoice.error.duplicateExists" to "この請求書・領収書は既に登録されています。",
            "invoice.error.sharedReuseAvailable" to "共有済みの請求書・領収書として残額を再利用できます。",
            "invoice.error.quotaExceeded" to "指定金額が利用可能残額を超えています。",
            "invoice.error.splitModeConflict" to "同一の請求書で異なる分割方式は混在できません。",
            "invoice.error.complianceBlocked" to "コンプライアンス検証を通過できなかったため申請できません。",
            "invoice.error.riskBlocked" to "リスク警告があるためこの請求書は使用できません。",
            "invoice.error.parseFailed" to "読み取りに失敗しました。鮮明な画像で再撮影するか手動入力してください。",
            "invoice.error.shareDisabled" to "このワークスペースでは請求書の共有が無効です。",
            "invoice.error.shareLimitExceeded" to "共有上限額が利用可能残額を超えています。",
            "invoice.error.inUse" to "精算申請で使用中のため変更・削除できません。",
            "invoice.error.conflict" to "利用可能残額が更新されました。再読み込みしてください。",
            "invoice.error.invalidRequest" to "請求書の内容に不備があります。確認して再試行してください。",
            "invoice.error.idempotencyKeyConflict" to "重複した操作が検出されました。",
            "invoice.error.providerNotFound" to "OCRまたは検証プロバイダが設定されていません。",
            "invoice.error.scopeUnsupported" to "現在のワークスペースでは請求書機能を利用できません。",
            "invoice.error.internalError" to "請求書サービスでエラーが発生しました。再試行してください。",
            // Workflow
            "workflow.error.FORBIDDEN" to "この承認タスクを操作する権限がありません。",
            "workflow.error.formPageAccessDenied" to "関連するフォームを表示する権限がありません。",
            "workflow.error.REMIND_COOLDOWN" to "リマインド送信の頻度が制限されています。しばらくお待ちください。",
            "workflow.error.DIRECTORY_PREPARING" to "ワークフローデータを準備中です。しばらくしてから再試行してください。",
            // Contacts
            "contacts.error.memberNotFound" to "メンバーが見つかりません。",
            "contacts.error.externalNotFound" to "外部連絡先が見つかりません。",
            "contacts.error.orgDirectoryUnavailable" to "このワークスペースでは組織連絡先が無効です。",
            "contacts.error.invalidPhone" to "電話番号の形式が正しくありません。",
            "contacts.error.invalidEmail" to "メールアドレスの形式が正しくありません。",
            "contacts.error.nameRequired" to "氏名を入力してください。",
            "contacts.error.conflict" to "連絡先が更新されました。再読み込みしてください。",
            "contacts.error.invalidRequest" to "連絡先の入力内容を確認してください。",
            // Portal
            "portal.error.notFound" to "ポータルが見つからないか非公開です。",
            "portal.error.viewForbidden" to "このポータルを閲覧する権限がありません。",
            "portal.error.switchForbidden" to "このポータルへ切り替える権限がありません。",
            "portal.error.customizeForbidden" to "このポータルのレイアウト変更は許可されていません。",
            "portal.error.customizationDisabled" to "管理者によりレイアウト変更が無効化されています。",
            "portal.error.versionConflict" to "ポータル設定が更新されました。再読み込みしてください。",
            // Mail
            "mail.error.notConfigured" to "メール送信サービスが未設定です。管理者にお問い合わせください。",
            "mail.error.smtpSendFailed" to "確認メールの送信に失敗しました。しばらくしてから再試行してください。",
            "mail.error.invalidEmail" to "メールアドレスの形式が正しくありません。",
            // Attendance
            "attendance.error.invalidCommand" to "打刻リクエストのパラメータが無効です。",
            "attendance.error.idempotencyRequired" to "冪等性トークンが不足しています。再試行してください。",
            "attendance.error.replayDetected" to "重複した打刻リクエストが検出されました。",
            "attendance.error.mockLocationRejected" to "擬似位置情報が検出されたため打刻を拒否しました。",
            "attendance.error.outsideGeofence" to "勤務地エリア外です。外勤打刻に切り替えてください。",
            "attendance.error.fieldWorkReasonRequired" to "外勤打刻には事由の入力が必須です。",
            "attendance.error.fieldWorkPhotoRequired" to "外勤打刻には現地撮影写真の添付が必須です。",
            "attendance.error.invalidCoordinates" to "位置座標が無効です。",
            "attendance.error.coordinateSystemRequired" to "座標系の指定が必須です。",
            "attendance.error.invalidMonth" to "月指定の形式が無効です。",
            "attendance.error.conflict" to "勤怠データが変更されました。再読み込みしてください。",
            "attendance.error.periodLocked" to "この勤怠期間はロックされています。",
            // Account Security / OIDC / External IDP
            "oidc.account.session.notFound" to "対象のログイン端末セッションが見つからないか、すでにログアウト済みです。",
            "oidc.account.error.invalidRequest" to "アカウントセキュリティ操作のパラメータが無効です。",
            "oidc.error.invalidRequest" to "アカウントセキュリティ操作のパラメータが無効です。",
            "oidc.error.operationConflict" to "操作状態が変更されました。再読み込みしてください。",
            "external-idp.binding.INVALID_INPUT" to "外部アカウント連携のパラメータが無効です。",
            "external-idp.binding.PROVIDER_UNAVAILABLE" to "この外部ログインプロバイダは現在利用できません。",
            "external-idp.binding.SUBJECT_IN_USE" to "この外部アカウントは既に他のユーザーと連携されています。",
            "external-idp.binding.ACCOUNT_IN_USE" to "この外部プロバイダは既に連携済みです。",
            "external-idp.binding.BINDING_REVOKED" to "外部アカウント連携が無効になりました。再度連携してください。",
            "external-idp.binding.NOT_LINKED" to "この外部プロバイダはまだ連携されていません。"
        )
    }
}
