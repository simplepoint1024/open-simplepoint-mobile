package org.simplepoint.mobile.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.i18n.MessageCatalog

/**
 * Operation context used to produce specific, actionable fallback messages when an error carries
 * no structured user-facing reason.
 */
enum class MobileErrorContext(val fallbackMessageKey: String) {
    GENERAL("error.context.general"),
    SERVER_CONNECT("error.context.serverConnect"),
    LOGIN("error.context.login"),
    SESSION_REFRESH("error.context.sessionRefresh"),
    LOAD("error.context.load"),
    LOAD_MORE("error.context.loadMore"),
    SUBMIT("error.context.submit"),
    UPLOAD("error.context.upload"),
    DOWNLOAD("error.context.download"),
    DELETE("error.context.delete"),
    VERIFY("error.context.verify"),
    SHARE("error.context.share"),
    QR_SCAN("error.context.qrScan"),
    UPDATE_CHECK("error.context.updateCheck"),
    CAMERA("error.context.camera"),
    LOCATION("error.context.location"),
    BIOMETRIC("error.context.biometric")
}

@Serializable
private data class OAuthErrorBody(
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null
)

/**
 * Centralized, multi-locale user-friendly error classifier and sanitizer shared across KMP
 * stores, Android Compose UI, and iOS SwiftUI.
 *
 * <p>Guarantees that raw Java/Kotlin/Ktor/OkHttp/Darwin exception strings, stack traces, HTML
 * gateway error pages, raw HTTP status codes, and bare i18n keys never leak into user-visible
 * banners or toasts.
 */
object MobileErrorFormatter {

    private val BARE_I18N_KEY_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_-]*(\\.[a-zA-Z0-9_-]+)+$")
    private val UPPER_CODE_REGEX = Regex("^[A-Z0-9_.:/-]{2,}$")
    private val IP_PORT_REGEX = Regex("/?\\d{1,3}(?:\\.\\d{1,3}){3}:\\d+")
    private val CJK_REGEX = Regex("[\\u3040-\\u30FF\\u3400-\\u9FFF\\uF900-\\uFAFF]")
    private val HTTP_STATUS_REGEX = Regex("\\bhttp\\s*[45]\\d\\d\\b", RegexOption.IGNORE_CASE)

    private val TECHNICAL_FRAGMENTS = listOf(
        "exception",
        "throwable",
        "stacktrace",
        "caused by:",
        "\n\tat ",
        "nullpointer",
        "illegalstate",
        "illegalargument",
        "unsupportedoperation",
        "classcast",
        "numberformat",
        "indexoutofbounds",
        "nosuchmethod",
        "unable to resolve host",
        "no address associated with hostname",
        "nodename nor servname",
        "failed to connect to",
        "connection refused",
        "econnrefused",
        "connection reset",
        "econnreset",
        "connection abort",
        "broken pipe",
        "eofexception",
        "unexpected end of stream",
        "stream was reset",
        "no route to host",
        "network is unreachable",
        "enetunreach",
        "ehostunreach",
        "connect timeout",
        "socket timeout",
        "read timed out",
        "request timeout has expired",
        "httprequesttimeout",
        "connecttimeout",
        "sockettimeout",
        "certpath",
        "trust anchor",
        "sslhandshake",
        "sslpeerunverified",
        "pkix",
        "x509",
        "cleartext",
        "app transport security",
        "unexpected json",
        "jsondecoding",
        "json parse error",
        "expected start of",
        "illegal input",
        "fields [",
        "missingfield",
        "kotlinx.serialization",
        "io.ktor",
        "okhttp",
        "java.",
        "javax.",
        "kotlin.",
        "android.",
        "nsurlerror",
        "cfnetwork",
        "posixerror",
        "aswebauthenticationsession",
        "<!doctype",
        "<html",
        "<head",
        "<body",
        "<title",
        "bad gateway",
        "service unavailable",
        "gateway timeout",
        "internal server error",
        "method not allowed",
        "unprocessable entity",
        "too many requests",
        "status code",
        "failed to convert",
        "required request",
        "required string parameter",
        "could not read document",
        "cannot deserialize",
        "access is denied",
        "full authentication is required",
        "constraintviolation",
        "dataintegrityviolation",
        "sqlstate",
        "jdbc",
        "hibernate",
        "org.springframework",
        "org.simplepoint",
        "the internet connection appears to be offline",
        "the request timed out",
        "could not connect to the server",
        "a server with the specified hostname",
        "the operation couldn't be completed",
        "the operation couldn’t be completed",
        "standalonecoroutine",
        "job was cancelled",
        "coroutine was cancelled",
        "http://",
        "https://"
    )

    /**
     * Converts any [Throwable] into a concise, localized, user-friendly message suitable for
     * direct display in mobile banners, dialogs, or toasts.
     */
    fun format(
        throwable: Throwable?,
        catalog: MessageCatalog,
        context: MobileErrorContext = MobileErrorContext.GENERAL,
        isNetworkOnline: Boolean = true
    ): String {
        if (throwable == null) {
            return catalog.translate(context.fallbackMessageKey)
        }
        if (throwable is SimplePointApiException) {
            // Re-translate known message keys in case the user switched app language after capture,
            // or refine offline/network exceptions if connectivity changed.
            if (throwable.isNetworkError && !isNetworkOnline && throwable.code != "TLS_UNTRUSTED_CERT" && throwable.code != "CLEARTEXT_BLOCKED") {
                return catalog.translate("error.offline")
            }
            val direct = throwable.userMessage.trim()
            if (direct.isNotEmpty() && !isTechnicalOrUnfriendly(direct, catalog.locale)) {
                return direct
            }
            if (!throwable.messageKey.isNullOrBlank()) {
                catalog.lookup(throwable.messageKey)?.let { return it }
            }
            if (throwable.statusCode > 0) {
                httpStatusMessageKey(throwable.statusCode)?.let { key ->
                    catalog.lookup(key)?.let { return it }
                }
            }
            return catalog.translate(context.fallbackMessageKey)
        }

        // Check whether this throwable (or its cause chain) is a recognizable transport/network/JSON failure.
        val transport = classifyKnownTransportFailure(
            throwable = throwable,
            catalog = catalog,
            isNetworkOnline = isNetworkOnline,
            connectMode = context == MobileErrorContext.SERVER_CONNECT
        )
        if (transport != null) {
            return transport.userMessage
        }

        // Otherwise check if the throwable already carries a clean, intentional human message
        // (e.g., local validation error like "请输入 6 位数字验证码").
        return formatRawText(
            raw = throwable.message,
            catalog = catalog,
            context = context,
            isNetworkOnline = isNetworkOnline
        )
    }

    /**
     * Sanitizes a raw error string (e.g., from iOS `NSError.localizedDescription`, Android
     * `CameraX`/`BiometricPrompt`, or analytics widget `errorReason`) into friendly user copy.
     */
    fun formatRawText(
        raw: String?,
        catalog: MessageCatalog,
        context: MobileErrorContext = MobileErrorContext.GENERAL,
        isNetworkOnline: Boolean = true
    ): String {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            return if (!isNetworkOnline && isNetworkContext(context)) {
                catalog.translate("error.offline")
            } else {
                catalog.translate(context.fallbackMessageKey)
            }
        }

        // First check if the raw string is actually a bare or prefixed i18n key.
        val normalizedKey = when {
            cleaned.startsWith("i18n:") -> cleaned.removePrefix("i18n:").trim()
            BARE_I18N_KEY_REGEX.matches(cleaned) -> cleaned
            else -> null
        }
        if (normalizedKey != null) {
            catalog.lookup(normalizedKey)?.let { return it }
            return catalog.translate(context.fallbackMessageKey)
        }

        // Check if the raw string describes a recognizable transport/network/HTTP/OAuth failure.
        classifyTransportText(
            rawCombined = cleaned,
            catalog = catalog,
            isNetworkOnline = isNetworkOnline,
            connectMode = context == MobileErrorContext.SERVER_CONNECT
        )?.let { return it.userMessage }

        // Check common bare OAuth error codes.
        oauthErrorKeyOrNull(cleaned)?.let { oauthKey ->
            return catalog.translate(oauthKey)
        }

        // If the message is already clean and human-readable, preserve it.
        if (!isTechnicalOrUnfriendly(cleaned, catalog.locale)) {
            return cleaned
        }

        // Extract embedded HTTP status code if present (e.g. "HTTP 502", "status 403").
        extractHttpStatus(cleaned)?.let { status ->
            httpStatusMessageKey(status)?.let { key ->
                return catalog.translate(key)
            }
        }

        return if (!isNetworkOnline && isNetworkContext(context)) {
            catalog.translate("error.offline")
        } else {
            catalog.translate(context.fallbackMessageKey)
        }
    }

    /**
     * Classifies a transport, TLS, DNS, timeout, offline, or response-decoding failure thrown
     * during an HTTP request into a typed [SimplePointApiException] with `isNetworkError = true`.
     * Always rethrows [CancellationException] so structured concurrency is never broken.
     */
    fun classifyTransportException(
        throwable: Throwable,
        catalog: MessageCatalog,
        isNetworkOnline: Boolean = true,
        connectMode: Boolean = false
    ): SimplePointApiException {
        if (throwable is CancellationException) throw throwable
        if (throwable is SimplePointApiException) return throwable

        classifyKnownTransportFailure(
            throwable = throwable,
            catalog = catalog,
            isNetworkOnline = isNetworkOnline,
            connectMode = connectMode
        )?.let { return it }

        val key = if (!isNetworkOnline) "error.offline" else "error.network"
        val code = if (!isNetworkOnline) "NETWORK_OFFLINE" else "NETWORK_ERROR"
        return SimplePointApiException(
            statusCode = 0,
            code = code,
            messageKey = key,
            userMessage = catalog.translate(key),
            isNetworkError = true,
            cause = throwable
        )
    }

    /**
     * Converts a non-2xx HTTP response body & status into a user-friendly [SimplePointApiException].
     */
    fun fromHttpResponse(
        statusCode: Int,
        rawBody: String,
        catalog: MessageCatalog,
        json: Json,
        requestId: String? = null,
        context: MobileErrorContext = MobileErrorContext.GENERAL
    ): SimplePointApiException {
        val trimmedBody = rawBody.trim()
        val envelope = if (trimmedBody.startsWith("{")) {
            runCatching { json.decodeFromString(ApiErrorEnvelope.serializer(), trimmedBody) }.getOrNull()
        } else {
            null
        }
        val oauthBody = if (trimmedBody.startsWith("{")) {
            runCatching { json.decodeFromString(OAuthErrorBody.serializer(), trimmedBody) }.getOrNull()
        } else {
            null
        }

        val statusKey = httpStatusMessageKey(statusCode)
        val fieldSummary = summarizeFieldErrors(envelope?.fieldErrors.orEmpty(), catalog)
        val candidateText = listOfNotNull(
            envelope?.message?.trim()?.takeIf { it.isNotEmpty() },
            envelope?.detail?.trim()?.takeIf { it.isNotEmpty() },
            oauthBody?.errorDescription?.trim()?.takeIf { it.isNotEmpty() },
            envelope?.errorDescription?.trim()?.takeIf { it.isNotEmpty() }
        ).firstOrNull { !isTechnicalOrUnfriendly(it, catalog.locale) }

        val oauthKey = oauthErrorKeyOrNull(oauthBody?.error ?: envelope?.error)

        val userMessage = when {
            !envelope?.messageKey.isNullOrBlank() && catalog.lookup(envelope?.messageKey) != null -> {
                val base = catalog.lookup(envelope?.messageKey)!!
                if (fieldSummary != null && !base.contains(fieldSummary)) "$base：$fieldSummary" else base
            }
            fieldSummary != null -> {
                val prefix = catalog.translate("app.form.validation.failed")
                if (fieldSummary.length > 48 || fieldSummary.contains("：") || fieldSummary.contains(":")) {
                    fieldSummary
                } else {
                    "$prefix：$fieldSummary"
                }
            }
            candidateText != null -> candidateText
            oauthKey != null -> catalog.translate(oauthKey)
            statusKey != null -> catalog.translate(statusKey)
            else -> catalog.translate(context.fallbackMessageKey)
        }

        return SimplePointApiException(
            statusCode = statusCode,
            code = envelope?.code ?: oauthBody?.error ?: envelope?.error ?: "HTTP_$statusCode",
            messageKey = envelope?.messageKey ?: oauthKey ?: statusKey,
            userMessage = userMessage,
            fieldErrors = envelope?.fieldErrors.orEmpty(),
            requestId = envelope?.requestId ?: requestId,
            isNetworkError = false
        )
    }

    /** Formats an OAuth2 authorization/token error response into natural user copy. */
    fun formatOAuthError(
        errorCode: String?,
        errorDescription: String?,
        statusCode: Int?,
        catalog: MessageCatalog
    ): String {
        oauthErrorKeyOrNull(errorCode)?.let { return catalog.translate(it) }
        val desc = errorDescription?.trim().orEmpty()
        if (desc.isNotEmpty()) {
            oauthErrorKeyOrNull(desc)?.let { return catalog.translate(it) }
            if (!isTechnicalOrUnfriendly(desc, catalog.locale)) {
                return desc
            }
        }
        if (statusCode != null && statusCode > 0) {
            httpStatusMessageKey(statusCode)?.let { return catalog.translate(it) }
        }
        return catalog.translate("error.context.login")
    }

    /** Maps an HTTP status code to its standard [MessageCatalog] key. */
    fun httpStatusMessageKey(statusCode: Int): String? = when (statusCode) {
        400 -> "error.badRequest"
        401 -> "error.unauthorized"
        403 -> "error.forbidden"
        404 -> "error.notFound"
        405 -> "error.methodNotAllowed"
        408 -> "error.requestTimeout"
        409 -> "error.conflict"
        413 -> "error.payloadTooLarge"
        415 -> "error.unsupportedMediaType"
        422 -> "error.unprocessable"
        429 -> "error.tooManyRequests"
        502 -> "error.badGateway"
        503 -> "error.serviceUnavailable"
        504 -> "error.gatewayTimeout"
        in 500..599 -> "error.server"
        else -> null
    }

    /** Returns true when [text] looks like raw technical/developer error prose rather than user copy. */
    fun isTechnicalOrUnfriendly(text: String, locale: String = "zh-CN"): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.length > 260) return true
        if (trimmed.startsWith("i18n:") || BARE_I18N_KEY_REGEX.matches(trimmed)) return true
        if (UPPER_CODE_REGEX.matches(trimmed)) return true
        if (IP_PORT_REGEX.containsMatchIn(trimmed)) return true
        if (HTTP_STATUS_REGEX.containsMatchIn(trimmed)) return true

        val lower = trimmed.lowercase()
        if (TECHNICAL_FRAGMENTS.any { lower.contains(it) }) {
            return true
        }

        // When the UI is in Chinese/Japanese, reject pure non-CJK (untranslated ASCII/English)
        // backend or framework prose so users never see raw English server errors.
        val lang = locale.trim().lowercase()
        if ((lang.startsWith("zh") || lang.startsWith("ja")) && !CJK_REGEX.containsMatchIn(trimmed)) {
            return true
        }
        return false
    }

    private fun summarizeFieldErrors(
        fieldErrors: List<ApiFieldError>,
        catalog: MessageCatalog
    ): String? {
        if (fieldErrors.isEmpty()) return null
        val messages = fieldErrors.mapNotNull { entry ->
            val translated = entry.messageKey?.let { catalog.lookup(it) }
            val safeMsg = entry.message?.trim()?.takeIf {
                it.isNotEmpty() && !isTechnicalOrUnfriendly(it, catalog.locale)
            }
            translated ?: safeMsg
        }.distinct().take(2)
        if (messages.isEmpty()) return null
        val sep = if (catalog.locale.lowercase().startsWith("en")) "; " else "；"
        return messages.joinToString(sep)
    }

    private fun classifyKnownTransportFailure(
        throwable: Throwable,
        catalog: MessageCatalog,
        isNetworkOnline: Boolean,
        connectMode: Boolean
    ): SimplePointApiException? {
        val chainText = collectThrowableChainText(throwable)
        return classifyTransportText(
            rawCombined = chainText,
            catalog = catalog,
            isNetworkOnline = isNetworkOnline,
            connectMode = connectMode,
            cause = throwable
        )
    }

    private fun classifyTransportText(
        rawCombined: String,
        catalog: MessageCatalog,
        isNetworkOnline: Boolean,
        connectMode: Boolean,
        cause: Throwable? = null
    ): SimplePointApiException? {
        val lower = rawCombined.lowercase()

        fun build(code: String, key: String): SimplePointApiException = SimplePointApiException(
            statusCode = 0,
            code = code,
            messageKey = key,
            userMessage = catalog.translate(key),
            isNetworkError = true,
            cause = cause
        )

        return when {
            lower.contains("cleartext") ||
                lower.contains("app transport security") ||
                lower.contains("-1022") ->
                build("CLEARTEXT_BLOCKED", "error.cleartextBlocked")

            lower.contains("certpath") ||
                lower.contains("trust anchor") ||
                lower.contains("sslhandshake") ||
                lower.contains("sslpeerunverified") ||
                lower.contains("pkix") ||
                lower.contains("certificate") ||
                lower.contains("x509") ||
                lower.contains("sslexception") ||
                lower.contains("-1200") ||
                lower.contains("-1201") ||
                lower.contains("-1202") ||
                lower.contains("-1203") ||
                lower.contains("-1204") ||
                lower.contains("-1205") ||
                lower.contains("-1206") ->
                build(
                    "TLS_UNTRUSTED_CERT",
                    if (connectMode) "error.tlsCertificateConnect" else "error.tlsCertificate"
                )

            lower.contains("jsondecoding") ||
                lower.contains("serializationexception") ||
                lower.contains("unexpected json") ||
                lower.contains("expected start of") ||
                lower.contains("missingfieldexception") ||
                lower.contains("illegal input") ->
                SimplePointApiException(
                    statusCode = 0,
                    code = "BAD_RESPONSE",
                    messageKey = "error.badResponse",
                    userMessage = catalog.translate("error.badResponse"),
                    isNetworkError = false,
                    cause = cause
                )

            lower.contains("network is unreachable") ||
                lower.contains("no route to host") ||
                lower.contains("enetunreach") ||
                lower.contains("ehostunreach") ||
                lower.contains("appears to be offline") ||
                lower.contains("not connected to the internet") ||
                lower.contains("-1009") ->
                build("NETWORK_OFFLINE", "error.offline")

            // When the OS explicitly reports no active network, any DNS/connect/socket/timeout error
            // is caused by being offline — show the clearest offline message instead of DNS jargon.
            !isNetworkOnline && (
                lower.contains("unknownhost") ||
                    lower.contains("unable to resolve host") ||
                    lower.contains("unresolved") ||
                    lower.contains("connect") ||
                    lower.contains("socket") ||
                    lower.contains("timeout") ||
                    lower.contains("timed out") ||
                    lower.contains("ioexception") ||
                    lower.contains("nsurlerror")
                ) ->
                build("NETWORK_OFFLINE", "error.offline")

            lower.contains("timeout") ||
                lower.contains("timed out") ||
                lower.contains("sockettimeout") ||
                lower.contains("connecttimeout") ||
                lower.contains("httprequesttimeout") ||
                lower.contains("-1001") ->
                build("NETWORK_TIMEOUT", "error.timeout")

            lower.contains("unknownhost") ||
                lower.contains("unable to resolve host") ||
                lower.contains("unresolved") ||
                lower.contains("nodename nor servname") ||
                lower.contains("eai_nodata") ||
                lower.contains("eai_noname") ||
                lower.contains("cannot find host") ||
                lower.contains("hostname could not be found") ||
                lower.contains("-1003") ->
                build(
                    "DNS_FAILED",
                    if (connectMode) "error.dnsFailedConnect" else "error.dnsFailed"
                )

            lower.contains("connection refused") ||
                lower.contains("econnrefused") ||
                lower.contains("failed to connect") ||
                lower.contains("could not connect to the server") ||
                lower.contains("-1004") ->
                build("CONNECTION_REFUSED", "error.connectionRefused")

            lower.contains("connection reset") ||
                lower.contains("econnreset") ||
                lower.contains("connection abort") ||
                lower.contains("broken pipe") ||
                lower.contains("eofexception") ||
                lower.contains("unexpected end of stream") ||
                lower.contains("stream was reset") ||
                lower.contains("network connection was lost") ||
                lower.contains("-1005") ->
                build("CONNECTION_RESET", "error.connectionReset")

            else -> null
        }
    }

    private fun collectThrowableChainText(throwable: Throwable): String = buildString {
        var cur: Throwable? = throwable
        var depth = 0
        while (cur != null && depth < 10) {
            append(cur::class.simpleName.orEmpty()).append(": ").append(cur.message.orEmpty()).append(' ')
            val next = cur.cause
            if (next === cur) break
            cur = next
            depth++
        }
    }

    private fun oauthErrorKeyOrNull(raw: String?): String? {
        val norm = raw?.trim()?.lowercase().orEmpty()
        if (norm.isEmpty()) return null
        return when {
            norm == "access_denied" -> "oauth.error.accessDenied"
            norm == "invalid_grant" || norm.contains("invalid_grant") || norm.contains("refresh token") -> "oauth.error.invalidGrant"
            norm == "invalid_request" -> "oauth.error.invalidRequest"
            norm == "invalid_client" || norm == "unauthorized_client" -> "oauth.error.invalidClient"
            norm == "server_error" -> "oauth.error.serverError"
            norm == "temporarily_unavailable" -> "oauth.error.temporarilyUnavailable"
            norm == "invalid_token" || norm == "expired_token" -> "error.unauthorized"
            norm.contains("canceledlogin") || norm.contains("user_canceled") || norm == "cancelled" || norm == "canceled" -> "oauth.error.cancelled"
            else -> null
        }
    }

    private fun extractHttpStatus(text: String): Int? {
        val match = HTTP_STATUS_REGEX.find(text) ?: return null
        return match.value.filter { it.isDigit() }.toIntOrNull()
    }

    private fun isNetworkContext(context: MobileErrorContext): Boolean = when (context) {
        MobileErrorContext.CAMERA, MobileErrorContext.LOCATION, MobileErrorContext.BIOMETRIC -> false
        else -> true
    }
}
