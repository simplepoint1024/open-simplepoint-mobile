package org.simplepoint.mobile.core.push

import io.ktor.http.Url

/** Strongly typed in-app destination resolved from a sanitized push wakeup payload. */
sealed interface MobileDestination {
    val serverId: String
    val tenantId: String?

    data class WorkflowTask(
        override val serverId: String,
        override val tenantId: String?,
        val taskId: String?,
        val instanceId: String?
    ) : MobileDestination

    data class WorkflowInstance(
        override val serverId: String,
        override val tenantId: String?,
        val instanceId: String,
        val view: String? = null
    ) : MobileDestination

    data class AppRecord(
        override val serverId: String,
        override val tenantId: String?,
        val pageId: String,
        val recordId: String?,
        val applicationId: String? = null
    ) : MobileDestination

    data class Analytics(
        override val serverId: String,
        override val tenantId: String?
    ) : MobileDestination

    data class Attendance(
        override val serverId: String,
        override val tenantId: String?
    ) : MobileDestination

    data class PersonalMessages(
        override val serverId: String,
        override val tenantId: String?,
        val notificationId: String? = null,
        val notificationKind: String? = null
    ) : MobileDestination

    data class ContentItem(
        override val serverId: String,
        override val tenantId: String?,
        val kind: String,
        val itemId: String? = null
    ) : MobileDestination

    data class AiAssistant(
        override val serverId: String,
        override val tenantId: String?,
        val agentCode: String? = null,
        val initialPrompt: String? = null
    ) : MobileDestination
}

/**
 * Resolves sanitized internal push routes ({@code /my/todos?...}, {@code /my/items?...},
 * {@code /app/runtime/...}, {@code /app/analytics}) while strictly rejecting external URLs,
 * path traversals, or control-character injection.
 */
object PushDeepLinkRouter {

    fun resolve(target: PushDeepLinkTarget): MobileDestination {
        val fallback = MobileDestination.PersonalMessages(
            serverId = target.serverId,
            tenantId = target.tenantId,
            notificationId = target.notificationId?.takeIf { it.isNotBlank() },
            notificationKind = target.notificationKind?.takeIf { it.isNotBlank() }
        )
        val raw = target.routePath?.trim().orEmpty()
        if (!isSafeInternalRoute(raw)) {
            return fallback
        }
        val parsed = runCatching { Url("https://simplepoint.invalid$raw") }.getOrNull()
            ?: return fallback
        val path = parsed.encodedPath

        return when {
            path == "/my/todos" -> MobileDestination.WorkflowTask(
                serverId = target.serverId,
                tenantId = target.tenantId,
                taskId = parsed.parameters["task"]?.takeIf { it.isNotBlank() },
                instanceId = parsed.parameters["instance"]?.takeIf { it.isNotBlank() }
            )
            path == "/my/items" -> {
                val instanceId = parsed.parameters["instance"]?.takeIf { it.isNotBlank() }
                if (instanceId != null) {
                    MobileDestination.WorkflowInstance(
                        serverId = target.serverId,
                        tenantId = target.tenantId,
                        instanceId = instanceId,
                        view = parsed.parameters["view"]?.takeIf { it.isNotBlank() }
                    )
                } else {
                    fallback
                }
            }
            path == "/my/messages" -> MobileDestination.PersonalMessages(
                serverId = target.serverId,
                tenantId = target.tenantId,
                notificationId = parsed.parameters["id"]?.takeIf { it.isNotBlank() }
                    ?: target.notificationId?.takeIf { it.isNotBlank() },
                notificationKind = target.notificationKind?.takeIf { it.isNotBlank() } ?: "PERSONAL_MESSAGE"
            )
            path.startsWith("/app/runtime/applications/") -> {
                val segments = path.removePrefix("/app/runtime/applications/").split('/').filter { it.isNotBlank() }
                val appId = segments.getOrNull(0) ?: return fallback
                val pageId = if (segments.getOrNull(1) == "pages") segments.getOrNull(2) else null
                if (pageId.isNullOrBlank()) return fallback
                val recordId = if (segments.getOrNull(3) == "records") segments.getOrNull(4) else parsed.parameters["recordId"]
                MobileDestination.AppRecord(
                    serverId = target.serverId,
                    tenantId = target.tenantId,
                    pageId = pageId,
                    recordId = recordId?.takeIf { it.isNotBlank() },
                    applicationId = appId
                )
            }
            path.startsWith("/app/runtime/") -> {
                val segments = path.removePrefix("/app/runtime/").split('/').filter { it.isNotBlank() }
                if (segments.isEmpty()) return fallback
                when {
                    segments.getOrNull(1) == "records" -> MobileDestination.AppRecord(
                        serverId = target.serverId,
                        tenantId = target.tenantId,
                        pageId = segments[0],
                        recordId = segments.getOrNull(2)?.takeIf { it.isNotBlank() }
                    )
                    segments.size >= 2 -> MobileDestination.AppRecord(
                        serverId = target.serverId,
                        tenantId = target.tenantId,
                        pageId = segments[1],
                        recordId = segments.getOrNull(2)?.takeIf { it.isNotBlank() }
                            ?: parsed.parameters["recordId"]?.takeIf { it.isNotBlank() },
                        applicationId = segments[0]
                    )
                    else -> MobileDestination.AppRecord(
                        serverId = target.serverId,
                        tenantId = target.tenantId,
                        pageId = segments[0],
                        recordId = parsed.parameters["recordId"]?.takeIf { it.isNotBlank() }
                    )
                }
            }
            path == "/app/analytics" -> MobileDestination.Analytics(
                serverId = target.serverId,
                tenantId = target.tenantId
            )
            path == "/attendance" || path == "/my/attendance" || path == "/common/attendance" ->
                MobileDestination.Attendance(
                    serverId = target.serverId,
                    tenantId = target.tenantId
                )
            path == "/content" || path.startsWith("/content/") -> {
                val segments = path.removePrefix("/content").split('/').filter { it.isNotBlank() }
                val seg0 = segments.getOrNull(0)?.lowercase().orEmpty()
                val kind = when (seg0) {
                    "policies", "policy" -> "POLICY"
                    "news", "article", "articles" -> "NEWS"
                    else -> "ANNOUNCEMENT"
                }
                val itemId = segments.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: parsed.parameters["id"]?.takeIf { it.isNotBlank() }
                MobileDestination.ContentItem(
                    serverId = target.serverId,
                    tenantId = target.tenantId,
                    kind = kind,
                    itemId = itemId
                )
            }
            path == "/ai/assistant" || path == "/ai/chat" || path.startsWith("/ai/assistant/") ->
                MobileDestination.AiAssistant(
                    serverId = target.serverId,
                    tenantId = target.tenantId,
                    agentCode = parsed.parameters["agent"]?.takeIf { it.isNotBlank() }
                        ?: parsed.parameters["agentCode"]?.takeIf { it.isNotBlank() },
                    initialPrompt = parsed.parameters["q"]?.takeIf { it.isNotBlank() }
                        ?: parsed.parameters["prompt"]?.takeIf { it.isNotBlank() }
                )
            else -> fallback
        }
    }

    fun isSafeInternalRoute(raw: String): Boolean {
        if (raw.isEmpty() || !raw.startsWith("/") || raw.startsWith("//") || raw.length > 512) {
            return false
        }
        if (raw.contains("..") || raw.contains('\\')) {
            return false
        }
        return raw.none { it.isISOControl() }
    }
}
