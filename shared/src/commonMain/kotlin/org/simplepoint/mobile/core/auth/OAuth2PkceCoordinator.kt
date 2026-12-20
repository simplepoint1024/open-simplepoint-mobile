package org.simplepoint.mobile.core.auth

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.crypto.PkceChallenge
import org.simplepoint.mobile.core.crypto.Sha256Pkce
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.network.MobileErrorFormatter
import org.simplepoint.mobile.core.network.SimplePointApiException
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

/** Ephemeral PKCE state held in memory only while the system browser authorization tab is open. */
data class PendingAuthorizationRequest(
    val serverId: String,
    val authorizeUrl: String,
    val redirectUri: String,
    val state: String,
    val nonce: String,
    val pkce: PkceChallenge
)

/** High-level session lifecycle for the active SimplePoint server. */
sealed interface AuthSessionState {
    data object SignedOut : AuthSessionState
    data class Authenticated(val serverId: String, val tokens: AuthSessionTokens) : AuthSessionState
    data class Expired(val serverId: String, val reason: String) : AuthSessionState
}

@Serializable
internal data class OAuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("id_token") val idToken: String? = null,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Long = 1800,
    val scope: String? = null
)

@Serializable
internal data class OAuthErrorResponse(
    val error: String = "oauth_error",
    @SerialName("error_description") val errorDescription: String? = null
)

/** In-memory token store for tests; production builds inject Keychain (iOS) / Keystore (Android). */
class InMemorySecureTokenStore : SecureTokenStore {
    private val map = mutableMapOf<String, AuthSessionTokens>()
    override suspend fun read(serverId: String): AuthSessionTokens? = map[serverId]
    override suspend fun write(tokens: AuthSessionTokens) {
        map[tokens.serverId] = tokens
    }
    override suspend fun clear(serverId: String) {
        map.remove(serverId)
    }
}

/**
 * Coordinates OAuth 2.1 Authorization Code + PKCE (S256), single-flight rotating refresh tokens,
 * and RFC 7009 logout revocation for native mobile clients.
 */
class OAuth2PkceCoordinator(
    private val httpClient: HttpClient,
    private val tokenStore: SecureTokenStore,
    private val clock: Clock = Clock.System,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val platformTag: String = "kmp",
    private val appVersion: String = "1.0.0",
    private val deviceName: String? = null,
    private val messageCatalog: MessageCatalog = MessageCatalog(),
    private val isNetworkOnline: () -> Boolean = { true }
) {
    private val refreshMutex = Mutex()
    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.SignedOut)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    /** Restores any saved token bundle for {@code serverId} from secure platform storage. */
    suspend fun restoreSession(serverId: String): AuthSessionTokens? {
        val tokens = tokenStore.read(serverId)
        _sessionState.value = if (tokens != null) {
            AuthSessionState.Authenticated(serverId, tokens)
        } else {
            AuthSessionState.SignedOut
        }
        return tokens
    }

    /** Builds a system-browser OAuth 2.1 PKCE S256 authorization request URL. */
    fun createAuthorizationRequest(
        discovery: MobileDiscoveryDocument,
        pkce: PkceChallenge = Sha256Pkce.createChallenge(),
        state: String = Sha256Pkce.randomUrlSafeToken(24),
        nonce: String = Sha256Pkce.randomUrlSafeToken(24)
    ): PendingAuthorizationRequest {
        val oauth = discovery.oauth
        val url = URLBuilder(oauth.authorizationEndpoint).apply {
            parameters.append("response_type", "code")
            parameters.append("client_id", oauth.clientId)
            parameters.append("redirect_uri", oauth.redirectUri)
            parameters.append("scope", oauth.scopes.joinToString(" "))
            parameters.append("code_challenge", pkce.challenge)
            parameters.append("code_challenge_method", pkce.method)
            parameters.append("state", state)
            parameters.append("nonce", nonce)
        }.buildString()
        return PendingAuthorizationRequest(
            serverId = discovery.serverId,
            authorizeUrl = url,
            redirectUri = oauth.redirectUri,
            state = state,
            nonce = nonce,
            pkce = pkce
        )
    }

    /** Validates callback {@code state} and exchanges {@code code} + {@code code_verifier} for tokens. */
    suspend fun completeAuthorization(
        discovery: MobileDiscoveryDocument,
        pending: PendingAuthorizationRequest,
        callbackUri: String
    ): Result<AuthSessionTokens> {
        val parsed = runCatching { Url(callbackUri) }.getOrElse {
            return Result.failure(IllegalArgumentException(messageCatalog.translate("oauth.error.callbackInvalid")))
        }
        val error = parsed.parameters["error"]
        if (!error.isNullOrBlank()) {
            val friendly = MobileErrorFormatter.formatOAuthError(
                errorCode = error,
                errorDescription = parsed.parameters["error_description"],
                statusCode = null,
                catalog = messageCatalog
            )
            return Result.failure(IllegalStateException(friendly))
        }
        val returnedState = parsed.parameters["state"]
        if (returnedState != pending.state) {
            return Result.failure(IllegalStateException(messageCatalog.translate("oauth.error.stateMismatch")))
        }
        val code = parsed.parameters["code"]
        if (code.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException(messageCatalog.translate("oauth.error.missingCode")))
        }

        val response = try {
            httpClient.submitForm(
                url = discovery.oauth.tokenEndpoint,
                formParameters = Parameters.build {
                    append("grant_type", "authorization_code")
                    append("client_id", discovery.oauth.clientId)
                    append("code", code)
                    append("redirect_uri", pending.redirectUri)
                    append("code_verifier", pending.pkce.verifier)
                }
            ) {
                header(HttpHeaders.Accept, "application/json")
                header("X-SimplePoint-Client", "mobile/$platformTag/$appVersion")
                deviceName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    header("X-SimplePoint-Device-Name", it)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ex: Throwable) {
            return Result.failure(
                MobileErrorFormatter.classifyTransportException(
                    throwable = ex,
                    catalog = messageCatalog,
                    isNetworkOnline = isNetworkOnline()
                )
            )
        }

        if (!response.status.isSuccess()) {
            val raw = runCatching { response.body<String>() }.getOrDefault("")
            return Result.failure(parseOAuthError(raw, response.status.value))
        }
        val tokenBody = try {
            json.decodeFromString(OAuthTokenResponse.serializer(), response.body())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ex: Throwable) {
            return Result.failure(
                MobileErrorFormatter.classifyTransportException(
                    throwable = ex,
                    catalog = messageCatalog,
                    isNetworkOnline = isNetworkOnline()
                )
            )
        }
        val tokens = toSessionTokens(discovery.serverId, tokenBody, previousRefreshToken = null)
        tokenStore.write(tokens)
        _sessionState.value = AuthSessionState.Authenticated(discovery.serverId, tokens)
        return Result.success(tokens)
    }

    /**
     * Returns a valid access token for {@code discovery}, proactively refreshing when within the
     * leeway window using a single-flight coroutine mutex so concurrent callers never replay a
     * single-use rotating refresh token.
     */
    suspend fun getValidAccessToken(
        discovery: MobileDiscoveryDocument,
        leewaySeconds: Long = 60L
    ): Result<String> {
        val current = tokenStore.read(discovery.serverId)
            ?: return Result.failure(
                SimplePointApiException(
                    statusCode = 401,
                    code = "SECURITY_AUTHENTICATION_REQUIRED",
                    messageKey = "oauth.error.notLoggedIn",
                    userMessage = messageCatalog.translate("oauth.error.notLoggedIn")
                )
            )
        val nowMs = clock.now().toEpochMilliseconds()
        if (current.expiresAtEpochMs - (leewaySeconds * 1000L) > nowMs) {
            return Result.success(current.accessToken)
        }
        return forceRefresh(discovery, failedAccessToken = current.accessToken)
    }

    /**
     * Proactively rotates the stored access/refresh token pair when nearing expiry (default 5 min
     * leeway), extending the sliding refresh-token window on the server. Transient network errors
     * are swallowed without clearing local credentials so offline launches keep the session intact.
     */
    suspend fun refreshIfNeeded(
        discovery: MobileDiscoveryDocument,
        leewaySeconds: Long = 300L
    ): Boolean {
        val current = tokenStore.read(discovery.serverId) ?: return false
        val nowMs = clock.now().toEpochMilliseconds()
        if (current.expiresAtEpochMs - (leewaySeconds * 1000L) > nowMs) {
            return true
        }
        return forceRefresh(discovery, failedAccessToken = current.accessToken).isSuccess
    }

    /**
     * Single-flight refresh after receiving HTTP 401 or nearing expiry.
     * If another coroutine already rotated the token past {@code failedAccessToken}, immediately
     * returns the fresh token without issuing a duplicate refresh call.
     */
    suspend fun forceRefresh(
        discovery: MobileDiscoveryDocument,
        failedAccessToken: String
    ): Result<String> = refreshMutex.withLock {
        val stored = tokenStore.read(discovery.serverId)
            ?: run {
                val reason = messageCatalog.translate("oauth.error.expiredSession")
                _sessionState.value = AuthSessionState.Expired(discovery.serverId, reason)
                return@withLock Result.failure(
                    SimplePointApiException(
                        statusCode = 401,
                        code = "SECURITY_AUTHENTICATION_REQUIRED",
                        messageKey = "error.unauthorized",
                        userMessage = messageCatalog.translate("error.unauthorized")
                    )
                )
            }

        // Another concurrent request already rotated the token while we waited for the lock.
        if (stored.accessToken != failedAccessToken &&
            stored.expiresAtEpochMs > clock.now().toEpochMilliseconds()
        ) {
            return@withLock Result.success(stored.accessToken)
        }

        val refreshToken = stored.refreshToken
        if (refreshToken.isNullOrBlank()) {
            tokenStore.clear(discovery.serverId)
            val reason = messageCatalog.translate("oauth.error.expiredSession")
            _sessionState.value = AuthSessionState.Expired(discovery.serverId, reason)
            return@withLock Result.failure(
                SimplePointApiException(
                    statusCode = 401,
                    code = "SECURITY_AUTHENTICATION_REQUIRED",
                    messageKey = "error.unauthorized",
                    userMessage = messageCatalog.translate("error.unauthorized")
                )
            )
        }

        val response = try {
            httpClient.submitForm(
                url = discovery.oauth.tokenEndpoint,
                formParameters = Parameters.build {
                    append("grant_type", "refresh_token")
                    append("client_id", discovery.oauth.clientId)
                    append("refresh_token", refreshToken)
                }
            ) {
                header(HttpHeaders.Accept, "application/json")
                header("X-SimplePoint-Client", "mobile/$platformTag/$appVersion")
                deviceName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    header("X-SimplePoint-Device-Name", it)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ex: Throwable) {
            // Transient network failure must NEVER clear stored refresh tokens or sign the user out.
            return@withLock Result.failure(
                MobileErrorFormatter.classifyTransportException(
                    throwable = ex,
                    catalog = messageCatalog,
                    isNetworkOnline = isNetworkOnline()
                )
            )
        }

        if (!response.status.isSuccess()) {
            val raw = runCatching { response.body<String>() }.getOrDefault("")
            val err = parseOAuthError(raw, response.status.value)
            if (response.status.value == 400 || response.status.value == 401) {
                tokenStore.clear(discovery.serverId)
                _sessionState.value = AuthSessionState.Expired(
                    discovery.serverId,
                    messageCatalog.translate("oauth.error.expiredSession")
                )
            }
            return@withLock Result.failure(err)
        }

        val tokenBody = try {
            json.decodeFromString(OAuthTokenResponse.serializer(), response.body())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ex: Throwable) {
            return@withLock Result.failure(
                MobileErrorFormatter.classifyTransportException(
                    throwable = ex,
                    catalog = messageCatalog,
                    isNetworkOnline = isNetworkOnline()
                )
            )
        }
        val rotated = toSessionTokens(discovery.serverId, tokenBody, previousRefreshToken = refreshToken)
        tokenStore.write(rotated)
        _sessionState.value = AuthSessionState.Authenticated(discovery.serverId, rotated)
        Result.success(rotated.accessToken)
    }

    /**
     * Revokes the mobile session on the server (propagating into Redis JWT revocation) and clears
     * local secure token storage. Optionally unregisters mobile push binding first.
     */
    suspend fun logout(
        discovery: MobileDiscoveryDocument,
        onBeforeRevoke: (suspend (accessToken: String) -> Unit)? = null
    ) {
        val stored = tokenStore.read(discovery.serverId)
        if (stored != null) {
            runCatching { onBeforeRevoke?.invoke(stored.accessToken) }
            val tokenToRevoke = stored.refreshToken ?: stored.accessToken
            runCatching {
                httpClient.submitForm(
                    url = discovery.oauth.revocationEndpoint,
                    formParameters = Parameters.build {
                        append("client_id", discovery.oauth.clientId)
                        append("token", tokenToRevoke)
                    }
                )
            }
        }
        tokenStore.clear(discovery.serverId)
        _sessionState.value = AuthSessionState.SignedOut
    }

    /** Clears locally stored credentials for a server without issuing network revocation. */
    suspend fun clearLocalSession(serverId: String) {
        tokenStore.clear(serverId)
        val current = _sessionState.value
        if (current is AuthSessionState.Authenticated && current.serverId == serverId ||
            current is AuthSessionState.Expired && current.serverId == serverId
        ) {
            _sessionState.value = AuthSessionState.SignedOut
        }
    }

    private fun toSessionTokens(
        serverId: String,
        body: OAuthTokenResponse,
        previousRefreshToken: String?
    ): AuthSessionTokens {
        val nowMs = clock.now().toEpochMilliseconds()
        val ttlMs = body.expiresIn.coerceAtLeast(60L) * 1000L
        return AuthSessionTokens(
            serverId = serverId,
            accessToken = body.accessToken,
            refreshToken = body.refreshToken ?: previousRefreshToken,
            idToken = body.idToken,
            tokenType = body.tokenType,
            expiresAtEpochMs = nowMs + ttlMs,
            scope = body.scope
        )
    }

    private fun parseOAuthError(rawBody: String, statusCode: Int): SimplePointApiException {
        val parsed = runCatching { json.decodeFromString(OAuthErrorResponse.serializer(), rawBody) }.getOrNull()
        val friendly = MobileErrorFormatter.formatOAuthError(
            errorCode = parsed?.error,
            errorDescription = parsed?.errorDescription,
            statusCode = statusCode,
            catalog = messageCatalog
        )
        return SimplePointApiException(
            statusCode = statusCode,
            code = parsed?.error ?: "HTTP_$statusCode",
            messageKey = null,
            userMessage = friendly
        )
    }
}
