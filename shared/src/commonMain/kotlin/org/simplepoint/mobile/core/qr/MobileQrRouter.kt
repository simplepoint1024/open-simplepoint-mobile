package org.simplepoint.mobile.core.qr

/**
 * Typed action parsed from a scanned QR code or barcode payload.
 * Rejects dangerous URI schemes ({@code javascript:}, {@code file:}, {@code data:}) cleanly.
 */
sealed interface MobileQrAction {
    data class ConnectServer(val serverUrl: String) : MobileQrAction
    data class QrLogin(val ticket: String, val serverUrl: String? = null) : MobileQrAction
    data class OpenAppPage(
        val applicationId: String,
        val pageId: String,
        val recordId: String? = null
    ) : MobileQrAction
    data class OpenWorkflowTask(val taskId: String) : MobileQrAction
    data class OpenWorkflowInstance(val instanceId: String) : MobileQrAction
    data class OpenWorkflowTab(val tab: String) : MobileQrAction
    data class OpenPersonalSection(
        val section: String,
        val filter: String? = null,
        val itemId: String? = null
    ) : MobileQrAction
    data object OpenAnalytics : MobileQrAction
    data class OpenAnalyticsDashboard(val dashboardId: String) : MobileQrAction
    data class OpenPortalView(val portalId: String) : MobileQrAction
    data object OpenAttendance : MobileQrAction
    data class OpenContent(val kind: String, val itemId: String? = null) : MobileQrAction
    data class OpenAiAssistant(
        val agentCode: String? = null,
        val initialPrompt: String? = null
    ) : MobileQrAction
    data class OpenExternalUrl(val url: String) : MobileQrAction
    data class PlainValue(val value: String) : MobileQrAction
}

/**
 * Shared QR & barcode payload parser supporting:
 * <ul>
 *   <li>{@code simplepoint://connect?server=<encodedOrigin>} (PC Web top-bar connect QR)</li>
 *   <li>{@code simplepoint://open?route=/app/runtime/{appId}/{pageId}[&recordId=...]}</li>
 *   <li>{@code simplepoint://open?workflowTaskId=...} / {@code workflowInstanceId=...}</li>
 *   <li>Direct SimplePoint HTTPS URLs (server root, published app page, or workflow detail)</li>
 *   <li>Plain asset/SKU/employee barcodes for filling form inputs or list search filters</li>
 * </ul>
 */
object MobileQrRouter {

    private val APP_PAGE_PATTERNS = listOf(
        Regex("/app/runtime/applications/([^/?#]+)/pages/([^/?#]+)(?:/records/([^/?#]+))?"),
        Regex("/app/runtime/([^/?#]+)/([^/?#]+)(?:/([^/?#]+))?"),
        Regex("/apps?/([^/?#]+)/pages/([^/?#]+)(?:/([^/?#]+))?")
    )
    private val WORKFLOW_TASK_REGEX = Regex("/workflow/tasks/([^/?#]+)")
    private val WORKFLOW_INSTANCE_REGEX = Regex("/workflow/instances/([^/?#]+)")
    private val PORTAL_VIEW_REGEX = Regex("/portal/view/([^/?#]+)")
    private val ANALYTICS_DASHBOARD_VIEW_REGEX = Regex("/app/analytics/view/([^/?#]+)")
    private val DISALLOWED_SCHEMES = listOf("javascript:", "data:", "file:", "vbscript:", "about:")

    fun parse(rawPayload: String): MobileQrAction {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return MobileQrAction.PlainValue("")
        val lower = trimmed.lowercase()
        if (DISALLOWED_SCHEMES.any { lower.startsWith(it) }) {
            return MobileQrAction.PlainValue(trimmed)
        }

        if (lower.startsWith("simplepoint://")) {
            return parseSimplePointScheme(trimmed) ?: MobileQrAction.PlainValue(trimmed)
        }

        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            parseRoutePath(trimmed)?.let { return it }
            val origin = extractOrigin(trimmed)
            if (origin != null) {
                return MobileQrAction.ConnectServer(origin)
            }
        }

        return MobileQrAction.PlainValue(trimmed)
    }

    /** Extracts a server URL specifically for the onboarding "Scan to connect" flow. */
    fun extractServerUrl(rawPayload: String): String? = when (val action = parse(rawPayload)) {
        is MobileQrAction.ConnectServer -> action.serverUrl
        else -> {
            val trimmed = rawPayload.trim()
            if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
                extractOrigin(trimmed)
            } else {
                null
            }
        }
    }

    /**
     * Parses a notification or message {@code linkUrl}/{@code linkPath} safely without ever
     * misinterpreting an external HTTPS announcement link as a SimplePoint server-connect action.
     */
    fun parseNotificationLink(rawLink: String?): MobileQrAction? {
        val trimmed = rawLink?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (DISALLOWED_SCHEMES.any { lower.startsWith(it) }) return null
        if (lower.startsWith("simplepoint://")) {
            return parseSimplePointScheme(trimmed)
        }
        parseRoutePath(trimmed)?.let { return it }
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return MobileQrAction.OpenExternalUrl(trimmed)
        }
        return null
    }

    /** Parses an internal route path (such as notification {@code linkUrl} or {@code linkPath}). */
    fun parseRoutePath(pathOrUrl: String): MobileQrAction? {
        val queryParams = parseQueryParams(pathOrUrl.substringAfter('?', "").substringBefore('#'))
        val pathOnly = pathOrUrl
            .substringBefore('?')
            .substringBefore('#')
            .let { raw ->
                if (raw.contains("://")) {
                    val afterScheme = raw.substringAfter("://")
                    val slashIdx = afterScheme.indexOf('/')
                    if (slashIdx >= 0) afterScheme.substring(slashIdx) else ""
                } else {
                    raw
                }
            }

        for (pattern in APP_PAGE_PATTERNS) {
            val match = pattern.find(pathOnly) ?: continue
            val appId = match.groupValues[1].takeIf { it.isNotBlank() } ?: continue
            val pageId = match.groupValues[2].takeIf { it.isNotBlank() } ?: continue
            val recordId = match.groupValues.getOrNull(3)?.takeIf { it.isNotBlank() }
                ?: queryParams["recordId"]?.takeIf { it.isNotBlank() }
            return MobileQrAction.OpenAppPage(appId, pageId, recordId)
        }

        PORTAL_VIEW_REGEX.find(pathOnly)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?.let { return MobileQrAction.OpenPortalView(percentDecode(it)) }

        ANALYTICS_DASHBOARD_VIEW_REGEX.find(pathOnly)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?.let { return MobileQrAction.OpenAnalyticsDashboard(percentDecode(it)) }

        WORKFLOW_TASK_REGEX.find(pathOnly)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() && it != "pending" && it != "completed" }
            ?.let { return MobileQrAction.OpenWorkflowTask(it) }

        WORKFLOW_INSTANCE_REGEX.find(pathOnly)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() && it != "started" && it != "copied" }
            ?.let { return MobileQrAction.OpenWorkflowInstance(it) }

        val normalizedPath = pathOnly.trimEnd('/').lowercase()
        when {
            normalizedPath == "/my/todos" || normalizedPath.endsWith("/my/todos") -> {
                queryParams["task"]?.takeIf { it.isNotBlank() }?.let { return MobileQrAction.OpenWorkflowTask(it) }
                queryParams["instance"]?.takeIf { it.isNotBlank() }?.let { return MobileQrAction.OpenWorkflowInstance(it) }
                val view = queryParams["view"]?.lowercase()
                return if (view == "completed") {
                    MobileQrAction.OpenWorkflowTab("COMPLETED")
                } else {
                    MobileQrAction.OpenPersonalSection("todos")
                }
            }
            normalizedPath == "/my/items" || normalizedPath.endsWith("/my/items") -> {
                queryParams["instance"]?.takeIf { it.isNotBlank() }?.let { return MobileQrAction.OpenWorkflowInstance(it) }
                queryParams["item"]?.takeIf { it.isNotBlank() }?.let {
                    return MobileQrAction.OpenPersonalSection("items", itemId = it)
                }
                return MobileQrAction.OpenPersonalSection("items")
            }
            normalizedPath == "/my/messages" || normalizedPath.endsWith("/my/messages") -> {
                return MobileQrAction.OpenPersonalSection("messages", itemId = queryParams["id"]?.takeIf { it.isNotBlank() })
            }
            normalizedPath == "/workflow/tasks" || normalizedPath.endsWith("/workflow/tasks/pending") -> {
                val view = queryParams["view"]?.lowercase()
                return MobileQrAction.OpenWorkflowTab(if (view == "completed") "COMPLETED" else "PENDING")
            }
            normalizedPath.endsWith("/workflow/tasks/completed") -> {
                return MobileQrAction.OpenWorkflowTab("COMPLETED")
            }
            normalizedPath == "/workflow/instances" || normalizedPath.endsWith("/workflow/instances/started") -> {
                val view = queryParams["view"]?.lowercase()
                return MobileQrAction.OpenWorkflowTab(if (view == "copied") "COPIED" else "STARTED")
            }
            normalizedPath.endsWith("/workflow/instances/copied") -> {
                return MobileQrAction.OpenWorkflowTab("COPIED")
            }
            normalizedPath == "/app/analytics" || normalizedPath.endsWith("/app/analytics") -> {
                return MobileQrAction.OpenAnalytics
            }
            normalizedPath == "/attendance" || normalizedPath == "/my/attendance" || normalizedPath == "/common/attendance" -> {
                return MobileQrAction.OpenAttendance
            }
            normalizedPath == "/content" || normalizedPath.startsWith("/content/") -> {
                val segments = pathOnly.trimEnd('/').removePrefix("/content").split('/').filter { it.isNotBlank() }
                val seg0 = segments.getOrNull(0)?.lowercase().orEmpty()
                val kind = when (seg0) {
                    "policies", "policy" -> "POLICY"
                    "news", "article", "articles" -> "NEWS"
                    else -> "ANNOUNCEMENT"
                }
                val itemId = segments.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: queryParams["id"]?.takeIf { it.isNotBlank() }
                return MobileQrAction.OpenContent(kind = kind, itemId = itemId?.let { percentDecode(it) })
            }
            normalizedPath == "/ai/assistant" || normalizedPath == "/ai/chat" || normalizedPath.startsWith("/ai/assistant/") -> {
                val agentCode = queryParams["agent"]?.takeIf { it.isNotBlank() }
                    ?: queryParams["agentCode"]?.takeIf { it.isNotBlank() }
                val initialPrompt = queryParams["q"]?.takeIf { it.isNotBlank() }
                    ?: queryParams["prompt"]?.takeIf { it.isNotBlank() }
                return MobileQrAction.OpenAiAssistant(agentCode = agentCode, initialPrompt = initialPrompt)
            }
        }

        return null
    }

    private fun parseSimplePointScheme(uri: String): MobileQrAction? {
        val withoutScheme = uri.substringAfter("://")
        val host = withoutScheme.substringBefore('/').substringBefore('?').lowercase()
        val query = withoutScheme.substringAfter('?', "").substringBefore('#')
        val params = parseQueryParams(query)

        return when (host) {
            "connect" -> {
                val server = params["server"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
                val serverLower = server.lowercase()
                if (!serverLower.startsWith("https://") && !serverLower.startsWith("http://")) {
                    return null
                }
                MobileQrAction.ConnectServer(server.trimEnd('/'))
            }
            "qr-login" -> {
                val ticket = params["ticket"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
                val rawServer = params["server"]?.trim()?.takeIf { it.isNotEmpty() }
                val validServer = rawServer?.takeIf {
                    val lower = it.lowercase()
                    lower.startsWith("https://") || lower.startsWith("http://")
                }?.trimEnd('/')
                MobileQrAction.QrLogin(ticket = ticket, serverUrl = validServer)
            }
            "open" -> {
                params["workflowTaskId"]?.takeIf { it.isNotBlank() }?.let {
                    return MobileQrAction.OpenWorkflowTask(it)
                }
                params["workflowInstanceId"]?.takeIf { it.isNotBlank() }?.let {
                    return MobileQrAction.OpenWorkflowInstance(it)
                }
                val appId = params["applicationId"]?.takeIf { it.isNotBlank() }
                val pageId = params["pageId"]?.takeIf { it.isNotBlank() }
                if (appId != null && pageId != null) {
                    return MobileQrAction.OpenAppPage(appId, pageId, params["recordId"]?.takeIf { it.isNotBlank() })
                }
                params["route"]?.takeIf { it.isNotBlank() }?.let { parseRoutePath(it) }
            }
            else -> null
        }
    }

    private fun extractOrigin(url: String): String? {
        val scheme = url.substringBefore("://").lowercase()
        if (scheme != "https" && scheme != "http") return null
        val afterScheme = url.substringAfter("://")
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.isBlank() || authority.contains('@')) return null
        return "$scheme://$authority"
    }

    internal fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return buildMap {
            query.split('&').forEach { part ->
                if (part.isBlank()) return@forEach
                val eq = part.indexOf('=')
                if (eq <= 0) return@forEach
                val key = percentDecode(part.substring(0, eq))
                val value = percentDecode(part.substring(eq + 1))
                put(key, value)
            }
        }
    }

    internal fun percentDecode(input: String): String {
        val bytes = mutableListOf<Byte>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == '+' -> {
                    bytes.add(' '.code.toByte())
                    i++
                }
                c == '%' && i + 2 < input.length -> {
                    val hi = input[i + 1].digitToIntOrNull(16)
                    val lo = input[i + 2].digitToIntOrNull(16)
                    if (hi != null && lo != null) {
                        bytes.add(((hi shl 4) or lo).toByte())
                        i += 3
                    } else {
                        bytes.add(c.code.toByte())
                        i++
                    }
                }
                else -> {
                    c.toString().encodeToByteArray().forEach { bytes.add(it) }
                    i++
                }
            }
        }
        return bytes.toByteArray().decodeToString()
    }
}
