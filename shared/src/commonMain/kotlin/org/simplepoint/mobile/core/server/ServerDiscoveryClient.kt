package org.simplepoint.mobile.core.server

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.MobileErrorFormatter

/** Discovery path shared across gateway and standalone SimplePoint deployments. */
const val MOBILE_DISCOVERY_PATH: String = "/.well-known/simplepoint-mobile"

/** Outcome of probing a user-supplied SimplePoint server address. */
sealed interface ServerDiscoveryResult {
    data class Success(val document: MobileDiscoveryDocument) : ServerDiscoveryResult
    data class UpgradeRequired(
        val document: MobileDiscoveryDocument,
        val currentAppVersion: String,
        val minSupportedAppVersion: String
    ) : ServerDiscoveryResult
    data class Failure(val code: String, val message: String) : ServerDiscoveryResult
}

/** Semantic version comparator used to enforce {@code minSupportedAppVersion}. */
object SemVer {
    fun isAtLeast(current: String, minimum: String): Boolean {
        val cur = parse(current)
        val min = parse(minimum)
        for (i in 0 until 3) {
            if (cur[i] != min[i]) return cur[i] > min[i]
        }
        return true
    }

    private fun parse(raw: String): IntArray {
        val core = raw.trim().substringBefore('-').substringBefore('+')
        val parts = core.split('.')
        return IntArray(3) { idx -> parts.getOrNull(idx)?.toIntOrNull() ?: 0 }
    }
}

/**
 * Discovers and validates any self-hosted SimplePoint instance from a single server URL.
 */
class ServerDiscoveryClient(
    private val httpClient: HttpClient,
    private val currentAppVersion: String = "1.0.0",
    private val allowInsecureHttp: Boolean = false,
    private val json: Json = DEFAULT_JSON,
    private val messageCatalog: MessageCatalog = MessageCatalog(),
    private val isNetworkOnline: () -> Boolean = { true }
) {

    /**
     * Normalizes user-supplied server input (e.g. {@code erp.example.com} -> {@code https://erp.example.com})
     * and validates transport security policy before issuing a discovery probe.
     */
    fun normalizeBaseUrl(rawInput: String): Result<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("服务器地址不能为空"))
        }
        val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val scheme = withScheme.substringBefore("://").lowercase()
        val afterScheme = withScheme.substringAfter("://")
        val hostPort = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (hostPort.isBlank() || hostPort.contains('@')) {
            return Result.failure(IllegalArgumentException("服务器地址格式不合法"))
        }
        val host = hostPort.substringBefore(':').lowercase()
        val isLocalDevHost = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
        if (scheme != "https" && !(scheme == "http" && (allowInsecureHttp || isLocalDevHost))) {
            return Result.failure(IllegalArgumentException("生产环境仅支持 HTTPS 服务器地址"))
        }
        val path = afterScheme.substringAfter(hostPort, "")
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')
        return Result.success("$scheme://$hostPort$path")
    }

    suspend fun discover(rawServerUrl: String): ServerDiscoveryResult {
        val normalized = normalizeBaseUrl(rawServerUrl).getOrElse { ex ->
            return ServerDiscoveryResult.Failure("INVALID_URL", ex.message ?: "服务器地址无效")
        }
        val target = "$normalized$MOBILE_DISCOVERY_PATH"
        return try {
            val response = httpClient.get(target) {
                header(HttpHeaders.Accept, "application/json")
                header(HttpHeaders.CacheControl, "no-store")
            }
            if (!response.status.isSuccess()) {
                val code = response.status.value
                val detail = when (code) {
                    401, 404 ->
                        "该服务器暂未启用移动端接入支持（未开放 $MOBILE_DISCOVERY_PATH），请联系管理员确认服务器地址或升级服务端版本"
                    502, 503 ->
                        messageCatalog.translate("error.badGateway")
                    504 ->
                        messageCatalog.translate("error.gatewayTimeout")
                    in 500..599 ->
                        messageCatalog.translate("error.server")
                    else ->
                        messageCatalog.translate("error.context.serverConnect")
                }
                return ServerDiscoveryResult.Failure("HTTP_$code", detail)
            }
            val rawText = response.body<String>()
            val doc = json.decodeFromString(MobileDiscoveryDocument.serializer(), rawText)
            validateDocument(doc)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ex: Exception) {
            classifyDiscoveryException(ex)
        }
    }

    private fun classifyDiscoveryException(ex: Exception): ServerDiscoveryResult.Failure {
        val classified = MobileErrorFormatter.classifyTransportException(
            throwable = ex,
            catalog = messageCatalog,
            isNetworkOnline = isNetworkOnline(),
            connectMode = true
        )
        val normalizedCode = when (classified.code) {
            "TLS_UNTRUSTED_CERT", "CLEARTEXT_BLOCKED", "DNS_FAILED", "NETWORK_OFFLINE",
            "CONNECTION_REFUSED", "CONNECTION_RESET", "BAD_RESPONSE" -> classified.code
            "NETWORK_TIMEOUT" -> "TIMEOUT"
            else -> "DISCOVERY_ERROR"
        }
        val msg = if (normalizedCode == "DISCOVERY_ERROR") {
            MobileErrorFormatter.format(
                throwable = ex,
                catalog = messageCatalog,
                context = MobileErrorContext.SERVER_CONNECT,
                isNetworkOnline = isNetworkOnline()
            )
        } else {
            classified.userMessage
        }
        return ServerDiscoveryResult.Failure(normalizedCode, msg)
    }

    private fun validateDocument(doc: MobileDiscoveryDocument): ServerDiscoveryResult {
        if (doc.schemaVersion != "1") {
            return ServerDiscoveryResult.Failure(
                "UNSUPPORTED_SCHEMA",
                "当前客户端暂不支持该服务器版本，请更新客户端或联系管理员"
            )
        }
        if (doc.serverId.isBlank() || doc.apiBaseUrl.isBlank() || doc.oauth.clientId.isBlank()) {
            return ServerDiscoveryResult.Failure("MALFORMED_DISCOVERY", "服务器配置信息不完整，请联系管理员核对移动端设置")
        }
        if (!doc.oauth.pkceRequired || !doc.capabilities.bearerApi) {
            return ServerDiscoveryResult.Failure(
                "INCOMPATIBLE_SECURITY",
                "该服务器尚未开启移动端安全认证支持，请联系管理员开启后重试"
            )
        }
        if (!SemVer.isAtLeast(currentAppVersion, doc.minSupportedAppVersion)) {
            return ServerDiscoveryResult.UpgradeRequired(
                document = doc,
                currentAppVersion = currentAppVersion,
                minSupportedAppVersion = doc.minSupportedAppVersion
            )
        }
        return ServerDiscoveryResult.Success(doc)
    }

    companion object {
        val DEFAULT_JSON: Json = Json {
            ignoreUnknownKeys = true
            isLenient = false
        }
    }
}
