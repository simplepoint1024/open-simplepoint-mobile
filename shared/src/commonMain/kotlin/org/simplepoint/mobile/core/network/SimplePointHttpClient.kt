package org.simplepoint.mobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.push.NotificationPushEvent
import org.simplepoint.mobile.core.push.SseConnectionState
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

/** Shared lenient JSON codec used across mobile HTTP and local profile persistence. */
val defaultSimplePointJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
}

/**
 * Authenticated, scope-isolated HTTP client for SimplePoint Mobile.
 *
 * <p>Guarantees:
 * <ul>
 *   <li>Injects {@code Authorization: Bearer}, {@code Accept-Language}, and client header on every call;</li>
 *   <li>Injects {@code X-Tenant-Id}, {@code X-Role-Id}, and auto-resolved {@code X-Context-Id} on tenant routes;</li>
 *   <li>Clears context-id caches immediately when switching server or tenant;</li>
 *   <li>Performs at most one single-flight 401 refresh + retry for idempotent reads or keyed writes;</li>
 *   <li>Translates domain error envelopes strictly via {@code messageKey}, never English regexes.</li>
 * </ul>
 */
class SimplePointHttpClient(
    private val httpClient: HttpClient,
    private val authCoordinator: OAuth2PkceCoordinator,
    private val messageCatalog: MessageCatalog = MessageCatalog(),
    private val platformTag: String = "kmp",
    private val appVersion: String = "1.0.0",
    private val deviceName: String? = null,
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    },
    private val streamHttpClient: HttpClient = httpClient,
    private val isNetworkOnline: () -> Boolean = { true }
) {
    private val contextIdMutex = Mutex()
    private val contextIdCache = mutableMapOf<String, String>()
    private val i18nSyncMutex = Mutex()

    /** Currently active BCP-47 locale sent via {@code Accept-Language}. */
    val activeLocale: String get() = messageCatalog.locale

    /** Shared message catalog holding server-synchronized and built-in translations. */
    val i18nCatalog: MessageCatalog get() = messageCatalog

    /** Formats any runtime or network [Throwable] into localized, user-friendly text. */
    fun formatError(
        throwable: Throwable?,
        context: MobileErrorContext = MobileErrorContext.GENERAL
    ): String = MobileErrorFormatter.format(
        throwable = throwable,
        catalog = messageCatalog,
        context = context,
        isNetworkOnline = isNetworkOnline()
    )

    /** Sanitizes a raw server/platform diagnostic string into localized, user-friendly text. */
    fun formatRawError(
        raw: String?,
        context: MobileErrorContext = MobileErrorContext.GENERAL
    ): String = MobileErrorFormatter.formatRawText(
        raw = raw,
        catalog = messageCatalog,
        context = context,
        isNetworkOnline = isNetworkOnline()
    )

    /**
     * Ensures global i18n messages and the requested namespaces are loaded from the active server
     * for {@code activeLocale}, deduplicating already-loaded namespaces per {@code (serverId, locale)}.
     */
    suspend fun ensureI18nMessages(
        discovery: MobileDiscoveryDocument,
        namespaces: Collection<String> = MessageCatalog.CORE_RESOURCE_NAMESPACES
    ) {
        val locale = messageCatalog.locale.trim().ifEmpty { "zh-CN" }
        val serverId = discovery.serverId
        i18nSyncMutex.withLock {
            if (!messageCatalog.isGlobalLoaded(serverId, locale)) {
                val globalEntries = runCatching {
                    get(
                        discovery = discovery,
                        path = "/common/i18n/messages/mapping",
                        deserializer = MapSerializer(String.serializer(), String.serializer()),
                        queryParams = mapOf("locale" to locale)
                    )
                }.getOrNull()
                if (globalEntries != null) {
                    messageCatalog.registerBundle(locale, globalEntries)
                    messageCatalog.markGlobalLoaded(serverId, locale)
                }
            }
            val missing = messageCatalog.missingNamespaces(serverId, locale, namespaces)
            if (missing.isEmpty()) return
            for (batch in missing.chunked(30)) {
                val entries = runCatching {
                    get(
                        discovery = discovery,
                        path = "/common/i18n/messages/mapping",
                        deserializer = MapSerializer(String.serializer(), String.serializer()),
                        queryParams = mapOf(
                            "locale" to locale,
                            "ns" to batch.joinToString(",")
                        )
                    )
                }.getOrNull()
                if (entries != null) {
                    messageCatalog.registerBundle(locale, entries)
                    messageCatalog.markNamespacesLoaded(serverId, locale, batch)
                } else if (batch.size > 1) {
                    // Isolate any single failing/conflicting namespace so remaining namespaces still load.
                    for (single in batch) {
                        val singleEntries = runCatching {
                            get(
                                discovery = discovery,
                                path = "/common/i18n/messages/mapping",
                                deserializer = MapSerializer(String.serializer(), String.serializer()),
                                queryParams = mapOf("locale" to locale, "ns" to single)
                            )
                        }.getOrNull()
                        if (singleEntries != null) {
                            messageCatalog.registerBundle(locale, singleEntries)
                            messageCatalog.markNamespacesLoaded(serverId, locale, listOf(single))
                        }
                    }
                }
            }
        }
    }

    /** Clears all cached {@code X-Context-Id} values (mandatory on server switch, tenant switch, or logout). */
    suspend fun clearScopedCaches() = contextIdMutex.withLock {
        contextIdCache.clear()
    }

    suspend fun <R> get(
        discovery: MobileDiscoveryDocument,
        path: String,
        deserializer: DeserializationStrategy<R>,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap()
    ): R = execute(
        discovery = discovery,
        method = HttpMethod.Get,
        path = path,
        deserializer = deserializer,
        workspace = workspace,
        queryParams = queryParams,
        retryableOn401 = true
    )

    suspend fun <B, R> post(
        discovery: MobileDiscoveryDocument,
        path: String,
        body: B,
        serializer: SerializationStrategy<B>,
        deserializer: DeserializationStrategy<R>,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        idempotent: Boolean = false
    ): R = execute(
        discovery = discovery,
        method = HttpMethod.Post,
        path = path,
        serializedBody = json.encodeToString(serializer, body),
        deserializer = deserializer,
        workspace = workspace,
        queryParams = queryParams,
        retryableOn401 = idempotent
    )

    suspend fun <B> postNoContent(
        discovery: MobileDiscoveryDocument,
        path: String,
        body: B,
        serializer: SerializationStrategy<B>,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        idempotent: Boolean = false
    ) {
        executeRaw(
            discovery = discovery,
            method = HttpMethod.Post,
            path = path,
            serializedBody = json.encodeToString(serializer, body),
            workspace = workspace,
            queryParams = queryParams,
            retryableOn401 = idempotent
        )
    }

    suspend fun <R> postEmpty(
        discovery: MobileDiscoveryDocument,
        path: String,
        deserializer: DeserializationStrategy<R>,
        workspace: TenantWorkspaceContext? = null,
        idempotent: Boolean = false
    ): R = execute(
        discovery = discovery,
        method = HttpMethod.Post,
        path = path,
        deserializer = deserializer,
        workspace = workspace,
        retryableOn401 = idempotent
    )

    suspend fun <B, R> put(
        discovery: MobileDiscoveryDocument,
        path: String,
        body: B,
        serializer: SerializationStrategy<B>,
        deserializer: DeserializationStrategy<R>,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        idempotent: Boolean = true
    ): R = execute(
        discovery = discovery,
        method = HttpMethod.Put,
        path = path,
        serializedBody = json.encodeToString(serializer, body),
        deserializer = deserializer,
        workspace = workspace,
        queryParams = queryParams,
        retryableOn401 = idempotent
    )

    suspend fun getRawText(
        discovery: MobileDiscoveryDocument,
        path: String,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap()
    ): String = executeRaw(
        discovery = discovery,
        method = HttpMethod.Get,
        path = path,
        serializedBody = null,
        workspace = workspace,
        queryParams = queryParams,
        retryableOn401 = true
    )

    suspend fun <B> putNoContent(
        discovery: MobileDiscoveryDocument,
        path: String,
        body: B,
        serializer: SerializationStrategy<B>,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        idempotent: Boolean = true
    ) {
        executeRaw(
            discovery = discovery,
            method = HttpMethod.Put,
            path = path,
            serializedBody = json.encodeToString(serializer, body),
            workspace = workspace,
            queryParams = queryParams,
            retryableOn401 = idempotent
        )
    }

    suspend fun putEmpty(
        discovery: MobileDiscoveryDocument,
        path: String,
        workspace: TenantWorkspaceContext? = null,
        idempotent: Boolean = true
    ) {
        executeRaw(
            discovery = discovery,
            method = HttpMethod.Put,
            path = path,
            serializedBody = null,
            workspace = workspace,
            queryParams = emptyMap(),
            retryableOn401 = idempotent
        )
    }

    suspend fun delete(
        discovery: MobileDiscoveryDocument,
        path: String,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        idempotent: Boolean = true
    ) {
        executeRaw(
            discovery = discovery,
            method = HttpMethod.Delete,
            path = path,
            serializedBody = null,
            workspace = workspace,
            queryParams = queryParams,
            retryableOn401 = idempotent
        )
    }

    suspend fun <B> deleteWithBody(
        discovery: MobileDiscoveryDocument,
        path: String,
        body: B,
        serializer: SerializationStrategy<B>,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        idempotent: Boolean = true
    ) {
        executeRaw(
            discovery = discovery,
            method = HttpMethod.Delete,
            path = path,
            serializedBody = json.encodeToString(serializer, body),
            workspace = workspace,
            queryParams = queryParams,
            retryableOn401 = idempotent
        )
    }

    suspend fun <R> delete(
        discovery: MobileDiscoveryDocument,
        path: String,
        deserializer: DeserializationStrategy<R>,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        idempotent: Boolean = true
    ): R = execute(
        discovery = discovery,
        method = HttpMethod.Delete,
        path = path,
        deserializer = deserializer,
        workspace = workspace,
        queryParams = queryParams,
        retryableOn401 = idempotent
    )

    /** Uploads a binary file as multipart/form-data to SimplePoint object storage or compatible endpoints. */
    suspend fun <R> uploadMultipartFile(
        discovery: MobileDiscoveryDocument,
        path: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        fields: Map<String, String> = emptyMap(),
        deserializer: DeserializationStrategy<R>,
        workspace: TenantWorkspaceContext? = null
    ): R {
        val requiresTenant = ApiScopeRules.requiresTenantContext(path)
        val tenantId = workspace?.tenantId?.trim()?.takeIf { it.isNotEmpty() }
        if (requiresTenant && tenantId == null) {
            throw SimplePointApiException(
                statusCode = 0,
                code = "TENANT_CONTEXT_REQUIRED",
                messageKey = "error.tenantRequired",
                userMessage = messageCatalog.translate("error.tenantRequired")
            )
        }
        val roleId = if (requiresTenant) workspace?.roleId?.trim()?.takeIf { it.isNotEmpty() } else null
        val accessToken = authCoordinator.getValidAccessToken(discovery).getOrElse { ex ->
            rethrowAccessTokenFailure(ex)
        }
        val contextId = if (requiresTenant && tenantId != null) {
            workspace?.contextId?.takeIf { it.isNotBlank() }
                ?: ensureContextId(discovery, accessToken, tenantId, roleId)
        } else {
            null
        }
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        val url = "${discovery.apiBaseUrl.trimEnd('/')}$normalizedPath"
        val safeName = fileName.replace("\"", "_").ifBlank { "attachment.bin" }
        val safeMime = mimeType.ifBlank { "application/octet-stream" }

        suspend fun sendUpload(token: String): HttpResponse = httpClient.request(url) {
            this.method = HttpMethod.Post
            header(HttpHeaders.Authorization, "Bearer $token")
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.AcceptLanguage, messageCatalog.locale)
            header("X-SimplePoint-Client", "mobile/$platformTag/$appVersion")
            deviceName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                header("X-SimplePoint-Device-Name", it)
            }
            if (requiresTenant && tenantId != null) header("X-Tenant-Id", tenantId)
            roleId?.let { header("X-Role-Id", it) }
            contextId?.let { header("X-Context-Id", it) }
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append(
                            key = "file",
                            value = bytes,
                            headers = Headers.build {
                                append(HttpHeaders.ContentType, safeMime)
                                append(HttpHeaders.ContentDisposition, "filename=\"$safeName\"")
                            }
                        )
                        fields.forEach { (k, v) -> append(k, v) }
                    }
                )
            )
        }

        var response = runTransport { sendUpload(accessToken) }
        if (response.status.value == 401) {
            val refreshed = authCoordinator.forceRefresh(discovery, failedAccessToken = accessToken)
            if (refreshed.isSuccess) {
                response = runTransport { sendUpload(refreshed.getOrThrow()) }
            }
        }
        if (!response.status.isSuccess()) {
            throw toApiException(response, MobileErrorContext.UPLOAD)
        }
        val rawBody: String = runTransport { response.body() }
        return runTransport { json.decodeFromString(deserializer, rawBody) }
    }

    /** Downloads raw binary content (e.g. attachments from `/common/object-storage/objects/{id}/content`). */
    suspend fun getBytes(
        discovery: MobileDiscoveryDocument,
        path: String,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap()
    ): ByteArray {
        val requiresTenant = ApiScopeRules.requiresTenantContext(path)
        val tenantId = workspace?.tenantId?.trim()?.takeIf { it.isNotEmpty() }
        val roleId = if (requiresTenant) workspace?.roleId?.trim()?.takeIf { it.isNotEmpty() } else null
        val accessToken = authCoordinator.getValidAccessToken(discovery).getOrElse { ex ->
            rethrowAccessTokenFailure(ex)
        }
        val contextId = if (requiresTenant && tenantId != null) {
            workspace?.contextId?.takeIf { it.isNotBlank() }
                ?: ensureContextId(discovery, accessToken, tenantId, roleId)
        } else {
            null
        }
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        val url = "${discovery.apiBaseUrl.trimEnd('/')}$normalizedPath"

        suspend fun sendDownload(token: String): HttpResponse = httpClient.request(url) {
            this.method = HttpMethod.Get
            header(HttpHeaders.Authorization, "Bearer $token")
            header(HttpHeaders.Accept, "*/*")
            header(HttpHeaders.AcceptLanguage, messageCatalog.locale)
            header("X-SimplePoint-Client", "mobile/$platformTag/$appVersion")
            deviceName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                header("X-SimplePoint-Device-Name", it)
            }
            if (tenantId != null) header("X-Tenant-Id", tenantId)
            roleId?.let { header("X-Role-Id", it) }
            contextId?.let { header("X-Context-Id", it) }
            queryParams.forEach { (k, v) -> if (v != null) parameter(k, v) }
        }

        var response = runTransport { sendDownload(accessToken) }
        if (response.status.value == 401) {
            val refreshed = authCoordinator.forceRefresh(discovery, failedAccessToken = accessToken)
            if (refreshed.isSuccess) {
                response = runTransport { sendDownload(refreshed.getOrThrow()) }
            }
        }
        if (!response.status.isSuccess()) {
            throw toApiException(response, MobileErrorContext.DOWNLOAD)
        }
        return runTransport { response.body() }
    }

    /**
     * Builds authenticated request headers for SimplePoint's zero-presigned-URL image proxy
     * ({@code /common/object-storage/images/{id}?w=64|128|256|512}).
     */
    suspend fun authenticatedImageHeaders(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext?
    ): Map<String, String> = authenticatedImageHeaders(discovery, workspace, forceRefresh = false)

    /**
     * Builds authenticated image proxy headers with optional forced token refresh (for 401 retry)
     * and complete tenant/role/context headers.
     */
    suspend fun authenticatedImageHeaders(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext?,
        forceRefresh: Boolean
    ): Map<String, String> {
        val initialToken = authCoordinator.getValidAccessToken(discovery).getOrThrow()
        val token = if (forceRefresh) {
            authCoordinator.forceRefresh(discovery, failedAccessToken = initialToken).getOrElse { initialToken }
        } else {
            initialToken
        }
        val headers = linkedMapOf(
            HttpHeaders.Authorization to "Bearer $token",
            HttpHeaders.Accept to "image/*, */*",
            HttpHeaders.AcceptLanguage to messageCatalog.locale,
            "X-SimplePoint-Client" to "mobile/$platformTag/$appVersion"
        )
        deviceName?.trim()?.takeIf { it.isNotEmpty() }?.let { headers["X-SimplePoint-Device-Name"] = it }
        val tenantId = workspace?.tenantId?.trim()?.takeIf { it.isNotEmpty() }
        val roleId = workspace?.roleId?.trim()?.takeIf { it.isNotEmpty() }
        if (tenantId != null) {
            headers["X-Tenant-Id"] = tenantId
            roleId?.let { headers["X-Role-Id"] = it }
            val contextId = workspace.contextId?.takeIf { it.isNotBlank() }
                ?: ensureContextId(discovery, token, tenantId, roleId)
            contextId?.let { headers["X-Context-Id"] = it }
        }
        return headers
    }

    /**
     * Resolves an avatar, logo, or attachment image URL cleanly without duplicating the API base
     * prefix (e.g. avoiding `/api/api/common/object-storage/images/...`).
     */
    fun resolveAuthenticatedImageUrl(
        discovery: MobileDiscoveryDocument,
        rawUrl: String?,
        requestedWidth: Int = 128
    ): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed
        }
        if (trimmed.startsWith("/")) {
            val base = discovery.apiBaseUrl.trimEnd('/')
            val basePath = run {
                val afterScheme = base.substringAfter("://", "")
                val slashIdx = afterScheme.indexOf('/')
                if (slashIdx >= 0) afterScheme.substring(slashIdx).trimEnd('/') else ""
            }
            val normalizedPath = if (basePath.isNotEmpty() &&
                (trimmed == basePath || trimmed.startsWith("$basePath/"))
            ) {
                trimmed.removePrefix(basePath).ifEmpty { "/" }
            } else {
                trimmed
            }
            val withWidth = if (requestedWidth > 0 &&
                normalizedPath.startsWith("/common/object-storage/images/") &&
                !normalizedPath.contains('?')
            ) {
                val snapped = snapImageWidth(requestedWidth)
                "$normalizedPath?w=$snapped"
            } else {
                normalizedPath
            }
            return "$base$withWidth"
        }
        return proxyImageUrl(discovery, trimmed, requestedWidth = requestedWidth)
    }

    /** Builds a compliant thumbnail proxy URL constrained to platform widths {64, 128, 256, 512}. */
    fun proxyImageUrl(discovery: MobileDiscoveryDocument, objectId: String, requestedWidth: Int = 256): String {
        val snapped = snapImageWidth(requestedWidth)
        return "${discovery.apiBaseUrl.trimEnd('/')}/common/object-storage/images/$objectId?w=$snapped"
    }

    /**
     * Opens a long-lived authenticated Server-Sent Events stream against
     * {@code discovery.endpoints.notificationsStream} with exponential backoff reconnection and
     * single-flight 401 refresh handling. Mirrors Web {@code notifications/stream.ts}.
     */
    suspend fun observeNotificationStream(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext?,
        onStatusChanged: (SseConnectionState) -> Unit = {},
        onEvent: suspend (NotificationPushEvent) -> Unit
    ) {
        val streamPath = discovery.endpoints.notificationsStream
            .trim()
            .ifEmpty { "/common/notifications/stream" }
        val normalizedPath = if (streamPath.startsWith("/")) streamPath else "/$streamPath"
        val url = "${discovery.apiBaseUrl.trimEnd('/')}$normalizedPath"
        val tenantId = workspace?.tenantId?.trim()?.takeIf { it.isNotEmpty() }
        val roleId = workspace?.roleId?.trim()?.takeIf { it.isNotEmpty() }
        var reconnectDelayMs = 1_500L
        var forceRefreshNext = false

        try {
            while (currentCoroutineContext().isActive) {
                onStatusChanged(
                    if (reconnectDelayMs <= 1_500L) SseConnectionState.CONNECTING
                    else SseConnectionState.RECONNECTING
                )
                try {
                    val initialToken = authCoordinator.getValidAccessToken(discovery).getOrThrow()
                    val token = if (forceRefreshNext) {
                        forceRefreshNext = false
                        authCoordinator.forceRefresh(discovery, failedAccessToken = initialToken)
                            .getOrElse { initialToken }
                    } else {
                        initialToken
                    }
                    val contextId = if (tenantId != null) {
                        workspace?.contextId?.takeIf { it.isNotBlank() }
                            ?: ensureContextId(discovery, token, tenantId, roleId)
                    } else {
                        null
                    }
                    val statement = streamHttpClient.prepareGet(url) {
                        header(HttpHeaders.Authorization, "Bearer $token")
                        header(HttpHeaders.Accept, "text/event-stream")
                        header(HttpHeaders.CacheControl, "no-cache")
                        header(HttpHeaders.AcceptLanguage, messageCatalog.locale)
                        header("X-SimplePoint-Client", "mobile/$platformTag/$appVersion")
                        deviceName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                            header("X-SimplePoint-Device-Name", it)
                        }
                        if (tenantId != null) header("X-Tenant-Id", tenantId)
                        roleId?.let { header("X-Role-Id", it) }
                        contextId?.let { header("X-Context-Id", it) }
                    }
                    statement.execute { response ->
                        if (response.status.value == 401) {
                            forceRefreshNext = true
                            throw IllegalStateException("SSE stream unauthorized (401)")
                        }
                        if (!response.status.isSuccess()) {
                            throw IllegalStateException("SSE stream failed (${response.status.value})")
                        }
                        reconnectDelayMs = 1_500L
                        onStatusChanged(SseConnectionState.CONNECTED)
                        val channel = response.bodyAsChannel()
                        var eventName = "message"
                        val dataLines = mutableListOf<String>()
                        while (currentCoroutineContext().isActive) {
                            val line = channel.readUTF8Line() ?: break
                            if (line.isEmpty()) {
                                if (eventName == "notification") {
                                    val rawData = dataLines.joinToString("\n").trim()
                                    val parsed = runCatching {
                                        if (rawData.isNotEmpty()) {
                                            json.decodeFromString(NotificationPushEvent.serializer(), rawData)
                                        } else {
                                            NotificationPushEvent()
                                        }
                                    }.getOrDefault(NotificationPushEvent())
                                    onEvent(parsed)
                                }
                                eventName = "message"
                                dataLines.clear()
                                continue
                            }
                            if (line.startsWith(":")) continue
                            when {
                                line.startsWith("event:") -> eventName = line.substring(6).trim()
                                line.startsWith("data:") -> dataLines.add(line.substring(5).trim())
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    // Exponential backoff reconnect below; DB inbox reconciliation covers gaps.
                }
                if (!currentCoroutineContext().isActive) break
                onStatusChanged(SseConnectionState.RECONNECTING)
                delay(reconnectDelayMs)
                reconnectDelayMs = (reconnectDelayMs * 2L).coerceAtMost(30_000L)
            }
        } finally {
            onStatusChanged(SseConnectionState.DISCONNECTED)
        }
    }

    private fun snapImageWidth(requestedWidth: Int): Int = when {
        requestedWidth <= 64 -> 64
        requestedWidth <= 128 -> 128
        requestedWidth <= 256 -> 256
        else -> 512
    }

    private suspend fun <R> execute(
        discovery: MobileDiscoveryDocument,
        method: HttpMethod,
        path: String,
        deserializer: DeserializationStrategy<R>,
        serializedBody: String? = null,
        workspace: TenantWorkspaceContext? = null,
        queryParams: Map<String, String?> = emptyMap(),
        retryableOn401: Boolean = false
    ): R {
        val rawBody = executeRaw(
            discovery = discovery,
            method = method,
            path = path,
            serializedBody = serializedBody,
            workspace = workspace,
            queryParams = queryParams,
            retryableOn401 = retryableOn401
        )
        return runTransport { json.decodeFromString(deserializer, rawBody) }
    }

    private suspend fun executeRaw(
        discovery: MobileDiscoveryDocument,
        method: HttpMethod,
        path: String,
        serializedBody: String?,
        workspace: TenantWorkspaceContext?,
        queryParams: Map<String, String?>,
        retryableOn401: Boolean
    ): String {
        val requiresTenant = ApiScopeRules.requiresTenantContext(path)
        val tenantId = workspace?.tenantId?.trim()?.takeIf { it.isNotEmpty() }
        if (requiresTenant && tenantId == null) {
            throw SimplePointApiException(
                statusCode = 0,
                code = "TENANT_CONTEXT_REQUIRED",
                messageKey = "error.tenantRequired",
                userMessage = messageCatalog.translate("error.tenantRequired")
            )
        }
        val roleId = if (requiresTenant) workspace?.roleId?.trim()?.takeIf { it.isNotEmpty() } else null

        val accessToken = authCoordinator.getValidAccessToken(discovery).getOrElse { ex ->
            rethrowAccessTokenFailure(ex)
        }

        val contextId = if (requiresTenant && tenantId != null) {
            workspace?.contextId?.takeIf { it.isNotBlank() }
                ?: ensureContextId(discovery, accessToken, tenantId, roleId)
        } else {
            null
        }

        var response = runTransport {
            sendOnce(
                discovery = discovery,
                method = method,
                path = path,
                accessToken = accessToken,
                tenantId = if (requiresTenant) tenantId else null,
                roleId = roleId,
                contextId = contextId,
                serializedBody = serializedBody,
                queryParams = queryParams
            )
        }

        if (response.status.value == 401 && retryableOn401) {
            val refreshed = authCoordinator.forceRefresh(discovery, failedAccessToken = accessToken)
            if (refreshed.isSuccess) {
                val newToken = refreshed.getOrThrow()
                response = runTransport {
                    sendOnce(
                        discovery = discovery,
                        method = method,
                        path = path,
                        accessToken = newToken,
                        tenantId = if (requiresTenant) tenantId else null,
                        roleId = roleId,
                        contextId = contextId,
                        serializedBody = serializedBody,
                        queryParams = queryParams
                    )
                }
            } else {
                val refreshErr = refreshed.exceptionOrNull()
                if (refreshErr is SimplePointApiException && refreshErr.isNetworkError) {
                    throw refreshErr
                }
            }
        }

        if (!response.status.isSuccess()) {
            throw toApiException(response)
        }
        return runTransport { response.body() }
    }

    private suspend fun ensureContextId(
        discovery: MobileDiscoveryDocument,
        accessToken: String,
        tenantId: String,
        roleId: String?
    ): String? {
        val cacheKey = "${discovery.serverId}|$tenantId|${roleId.orEmpty()}"
        contextIdMutex.withLock {
            contextIdCache[cacheKey]?.let { return it }
        }
        val params = buildMap {
            put("tenantId", tenantId)
            if (!roleId.isNullOrBlank()) put("roleId", roleId)
        }
        val response = runCatching {
            sendOnce(
                discovery = discovery,
                method = HttpMethod.Get,
                path = ApiScopeRules.CONTEXT_ID_PATH,
                accessToken = accessToken,
                tenantId = null,
                roleId = null,
                contextId = null,
                serializedBody = null,
                queryParams = params
            )
        }.getOrNull() ?: return null

        if (!response.status.isSuccess()) return null
        val raw = response.body<String>().trim()
        val parsed = runCatching { json.decodeFromString(String.serializer(), raw) }
            .getOrElse { raw.trim('"') }
            .trim()
        if (parsed.isEmpty()) return null

        contextIdMutex.withLock {
            contextIdCache[cacheKey] = parsed
        }
        return parsed
    }

    private suspend fun sendOnce(
        discovery: MobileDiscoveryDocument,
        method: HttpMethod,
        path: String,
        accessToken: String,
        tenantId: String?,
        roleId: String?,
        contextId: String?,
        serializedBody: String?,
        queryParams: Map<String, String?>
    ): HttpResponse {
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        val url = "${discovery.apiBaseUrl.trimEnd('/')}$normalizedPath"
        return httpClient.request(url) {
            this.method = method
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.AcceptLanguage, messageCatalog.locale)
            header("X-SimplePoint-Client", "mobile/$platformTag/$appVersion")
            deviceName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                header("X-SimplePoint-Device-Name", it)
            }
            tenantId?.let { header("X-Tenant-Id", it) }
            roleId?.let { header("X-Role-Id", it) }
            contextId?.let { header("X-Context-Id", it) }
            queryParams.forEach { (k, v) -> if (v != null) parameter(k, v) }
            if (serializedBody != null) {
                contentType(ContentType.Application.Json)
                setBody(serializedBody)
            }
        }
    }

    private inline fun <T> runTransport(block: () -> T): T = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (apiEx: SimplePointApiException) {
        throw apiEx
    } catch (ex: Throwable) {
        throw MobileErrorFormatter.classifyTransportException(
            throwable = ex,
            catalog = messageCatalog,
            isNetworkOnline = isNetworkOnline()
        )
    }

    private fun rethrowAccessTokenFailure(ex: Throwable): Nothing {
        if (ex is SimplePointApiException) {
            throw ex
        }
        if (!isNetworkOnline()) {
            throw MobileErrorFormatter.classifyTransportException(
                throwable = ex,
                catalog = messageCatalog,
                isNetworkOnline = false
            )
        }
        throw SimplePointApiException(
            statusCode = 401,
            code = "SECURITY_AUTHENTICATION_REQUIRED",
            messageKey = "common.error.authenticationRequired",
            userMessage = messageCatalog.translate("common.error.authenticationRequired"),
            cause = ex
        )
    }

    private suspend fun toApiException(
        response: HttpResponse,
        context: MobileErrorContext = MobileErrorContext.GENERAL
    ): SimplePointApiException {
        val status = response.status.value
        val raw = runCatching { response.body<String>() }.getOrNull().orEmpty()
        val requestId = response.headers["X-Request-Id"]
            ?: response.headers["X-Trace-Id"]
        return MobileErrorFormatter.fromHttpResponse(
            statusCode = status,
            rawBody = raw,
            catalog = messageCatalog,
            json = json,
            requestId = requestId,
            context = context
        )
    }
}
