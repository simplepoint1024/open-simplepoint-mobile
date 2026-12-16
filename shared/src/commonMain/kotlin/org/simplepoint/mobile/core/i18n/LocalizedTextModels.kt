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
            "common.error.authenticationRequired" to "登录状态已失效，请重新登录",
            "error.unauthorized" to "登录状态已失效，请重新登录",
            "error.forbidden" to "暂无访问权限",
            "error.notFound" to "请求的资源不存在",
            "error.conflict" to "数据已被他人修改，请刷新后重试",
            "error.tooManyRequests" to "请求过于频繁，请稍后再试",
            "error.server" to "服务暂时不可用，请稍后重试",
            "error.network" to "网络连接异常，请检查网络或服务器地址",
            "error.tenantRequired" to "请先选择工作空间后再操作",
            "app.form.validation.failed" to "表单数据校验未通过",
            "mobile.discovery.upgradeRequired" to "当前客户端版本过低，请更新后继续使用",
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
            "oidc.account.session.notFound" to "未找到对应的在线设备会话或会话已下线",
            "oidc.account.error.invalidRequest" to "账号安全操作参数无效，请刷新后重试",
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
            "common.error.authenticationRequired" to "Your session has expired. Please sign in again.",
            "error.unauthorized" to "Your session has expired. Please sign in again.",
            "error.forbidden" to "You do not have permission to perform this action.",
            "error.notFound" to "Requested resource was not found.",
            "error.conflict" to "Data was modified concurrently. Please refresh and retry.",
            "error.tooManyRequests" to "Too many requests. Please try again shortly.",
            "error.server" to "Service temporarily unavailable.",
            "error.network" to "Network error. Please check your connection or server URL.",
            "error.tenantRequired" to "Please select a workspace before continuing.",
            "app.form.validation.failed" to "Form validation failed.",
            "mobile.discovery.upgradeRequired" to "This app version is no longer supported by the server. Please update.",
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
            "oidc.account.session.notFound" to "Online device session not found or already revoked.",
            "oidc.account.error.invalidRequest" to "Invalid account security request. Please refresh and try again.",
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
            "common.error.authenticationRequired" to "セッションの有効期限が切れました。再度ログインしてください。",
            "error.unauthorized" to "セッションの有効期限が切れました。再度ログインしてください。",
            "error.forbidden" to "この操作を行う権限がありません。",
            "error.notFound" to "対象のリソースが見つかりません。",
            "error.conflict" to "データが他のユーザーによって更新されました。再読み込みしてください。",
            "error.tooManyRequests" to "リクエストが多すぎます。しばらくしてから再試行してください。",
            "error.server" to "サービスが一時的に利用できません。",
            "error.network" to "ネットワークエラーが発生しました。接続またはサーバーURLを確認してください。",
            "error.tenantRequired" to "ワークスペースを選択してから操作してください。",
            "app.form.validation.failed" to "フォームの入力検証に失敗しました。",
            "mobile.discovery.upgradeRequired" to "アプリバージョンが古いため、最新バージョンへ更新してください。",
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
            "oidc.account.session.notFound" to "対象のログイン端末セッションが見つからないか、すでにログアウト済みです。",
            "oidc.account.error.invalidRequest" to "アカウントセキュリティ操作のパラメータが無効です。",
            "external-idp.binding.INVALID_INPUT" to "外部アカウント連携のパラメータが無効です。",
            "external-idp.binding.PROVIDER_UNAVAILABLE" to "この外部ログインプロバイダは現在利用できません。",
            "external-idp.binding.SUBJECT_IN_USE" to "この外部アカウントは既に他のユーザーと連携されています。",
            "external-idp.binding.ACCOUNT_IN_USE" to "この外部プロバイダは既に連携済みです。",
            "external-idp.binding.BINDING_REVOKED" to "外部アカウント連携が無効になりました。再度連携してください。",
            "external-idp.binding.NOT_LINKED" to "この外部プロバイダはまだ連携されていません。"
        )
    }
}
