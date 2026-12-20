package org.simplepoint.mobile.core.network

import kotlinx.serialization.Serializable

/** Structured field validation entry returned by SimplePoint domain error envelopes. */
@Serializable
data class ApiFieldError(
    val field: String? = null,
    val messageKey: String? = null,
    val message: String? = null
)

/** Standard public domain error envelope documented in `01-api-and-integration-reference.md`. */
@Serializable
data class ApiErrorEnvelope(
    val code: String? = null,
    val messageKey: String? = null,
    val message: String? = null,
    val detail: String? = null,
    val error: String? = null,
    val errorDescription: String? = null,
    val fieldErrors: List<ApiFieldError> = emptyList(),
    val requestId: String? = null
)

/** Typed API exception preserving diagnostic {@code code} and localized {@code userMessage}. */
class SimplePointApiException(
    val statusCode: Int,
    val code: String?,
    val messageKey: String?,
    val userMessage: String,
    val fieldErrors: List<ApiFieldError> = emptyList(),
    val requestId: String? = null,
    val isNetworkError: Boolean = false,
    cause: Throwable? = null
) : Exception(userMessage, cause)

/**
 * Classifies platform endpoints into global (user-scoped) vs tenant-scoped routes, aligned 1:1
 * with Web `libs/shared/api/contextId.ts`.
 */
object ApiScopeRules {

    const val CONTEXT_ID_PATH: String = "/common/tenants/authorization-context-id"

    private data class ScopeRule(val tenantScoped: Boolean, val prefix: String, val exact: Boolean = false)

    private val rules: List<ScopeRule> = listOf(
        ScopeRule(tenantScoped = false, prefix = "/.well-known/simplepoint-mobile", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/userinfo", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/users/preferences", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/users/me", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/users/me/picture", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/users/me/2fa"),
        ScopeRule(tenantScoped = false, prefix = "/common/users/me/email-verification"),
        ScopeRule(tenantScoped = false, prefix = "/common/users/change-password", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/oidc/account"),
        ScopeRule(tenantScoped = false, prefix = "/common/mobile-releases"),
        ScopeRule(tenantScoped = false, prefix = "/common/system/settings/auth-policy", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/notifications/devices"),
        ScopeRule(tenantScoped = true, prefix = "/common/resources/service-routes"),
        ScopeRule(tenantScoped = false, prefix = "/common/i18n/languages/mapping", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/i18n/messages/mapping", exact = true),
        ScopeRule(tenantScoped = false, prefix = "/common/tenants/current-roles"),
        ScopeRule(tenantScoped = false, prefix = "/common/tenants/current"),
        ScopeRule(tenantScoped = false, prefix = CONTEXT_ID_PATH)
    )

    fun requiresTenantContext(path: String): Boolean {
        val clean = path.substringBefore('?').trim()
        for (rule in rules) {
            val matched = if (rule.exact) {
                clean == rule.prefix
            } else {
                clean == rule.prefix || clean.startsWith("${rule.prefix}/")
            }
            if (matched) return rule.tenantScoped
        }
        return true
    }
}
