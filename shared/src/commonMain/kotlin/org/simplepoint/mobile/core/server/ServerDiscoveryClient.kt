package org.simplepoint.mobile.core.server

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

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
    private val json: Json = DEFAULT_JSON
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
                        "实例发现失败（HTTP $code）：目标服务器尚未部署或未放行移动端发现接口（$MOBILE_DISCOVERY_PATH），请先将后端升级至支持移动端的最新版本"
                    else ->
                        "实例发现失败（HTTP $code），请确认后端服务正常运行并已启用移动端支持"
                }
                return ServerDiscoveryResult.Failure("HTTP_$code", detail)
            }
            val rawText = response.body<String>()
            val doc = json.decodeFromString(MobileDiscoveryDocument.serializer(), rawText)
            validateDocument(doc)
        } catch (ex: Exception) {
            classifyDiscoveryException(ex)
        }
    }

    private fun classifyDiscoveryException(ex: Exception): ServerDiscoveryResult.Failure {
        val raw = buildString {
            var cur: Throwable? = ex
            while (cur != null) {
                append(cur::class.simpleName).append(": ").append(cur.message.orEmpty()).append(' ')
                cur = cur.cause
            }
        }
        val lower = raw.lowercase()
        return when {
            lower.contains("certpath") ||
                lower.contains("trust anchor") ||
                lower.contains("sslhandshake") ||
                lower.contains("pkix") ||
                lower.contains("certificate") ->
                ServerDiscoveryResult.Failure(
                    "TLS_UNTRUSTED_CERT",
                    "HTTPS 证书不受系统信任：若服务器使用自签或企业私有 CA，请先在手机「设置 → 安全 → 加密与凭据 → 安装证书 → CA 证书」安装根证书后重试，或换用受信任的 HTTPS 证书"
                )
            lower.contains("cleartext") ->
                ServerDiscoveryResult.Failure(
                    "CLEARTEXT_BLOCKED",
                    "系统已拦截明文 HTTP 连接，请改用 HTTPS 地址"
                )
            lower.contains("unknownhost") || lower.contains("unresolved") ->
                ServerDiscoveryResult.Failure(
                    "DNS_FAILED",
                    "域名解析失败，请检查服务器地址或当前网络（内网域名请确认已连接 VPN/内网 DNS）"
                )
            lower.contains("timeout") || lower.contains("timed out") ->
                ServerDiscoveryResult.Failure(
                    "TIMEOUT",
                    "连接服务器超时，请检查端口放行状态与网络连通性"
                )
            else ->
                ServerDiscoveryResult.Failure(
                    "DISCOVERY_ERROR",
                    ex.message?.takeIf { it.isNotBlank() } ?: "无法连接目标服务器，请检查网络或证书配置"
                )
        }
    }

    private fun validateDocument(doc: MobileDiscoveryDocument): ServerDiscoveryResult {
        if (doc.schemaVersion != "1") {
            return ServerDiscoveryResult.Failure(
                "UNSUPPORTED_SCHEMA",
                "不支持的移动端发现协议版本：${doc.schemaVersion}"
            )
        }
        if (doc.serverId.isBlank() || doc.apiBaseUrl.isBlank() || doc.oauth.clientId.isBlank()) {
            return ServerDiscoveryResult.Failure("MALFORMED_DISCOVERY", "服务端发现文档缺少关键字段")
        }
        if (!doc.oauth.pkceRequired || !doc.capabilities.bearerApi) {
            return ServerDiscoveryResult.Failure(
                "INCOMPATIBLE_SECURITY",
                "目标服务器未启用 OAuth 2.1 PKCE 或 Bearer API 支持"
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
