package org.simplepoint.mobile.core.server

import kotlinx.serialization.Serializable

/**
 * Discovery document returned by {@code GET /.well-known/simplepoint-mobile} across both
 * standalone and microservice gateway SimplePoint deployments.
 */
@Serializable
data class MobileAppReleaseMetadata(
    val latestVersion: String,
    val latestBuildNumber: Long? = null,
    val forceUpdate: Boolean = false,
    val minSupportedBuildNumber: Long? = null,
    val releaseNotes: String? = null,
    val downloadUrl: String? = null,
    val androidDownloadUrl: String? = null,
    val iosDownloadUrl: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val sha256: String? = null,
    val publishedAt: String? = null
) {
    /** Returns true when this advertised release is strictly newer than {@code currentVersion}. */
    fun isNewerThan(currentVersion: String): Boolean {
        if (latestVersion.isBlank()) return false
        return !SemVer.isAtLeast(currentVersion, latestVersion)
    }

    /**
     * Returns true when this release is newer than the installed client build.
     * Prefers comparing monotonic {@code buildNumber} when available; falls back to SemVer.
     */
    fun isNewerThan(currentBuildNumber: Long, currentVersion: String): Boolean {
        val remoteBuild = latestBuildNumber
        if (remoteBuild != null && remoteBuild > 0L && currentBuildNumber > 0L) {
            return remoteBuild > currentBuildNumber
        }
        return isNewerThan(currentVersion)
    }

    /** Resolves the effective download URL for the given platform tag (`android` or `ios`). */
    fun resolveDownloadUrl(platformTag: String): String? = when {
        platformTag.equals("ios", ignoreCase = true) ->
            iosDownloadUrl?.takeIf { it.isNotBlank() } ?: downloadUrl?.takeIf { it.isNotBlank() }
        else ->
            androidDownloadUrl?.takeIf { it.isNotBlank() } ?: downloadUrl?.takeIf { it.isNotBlank() }
    }
}

@Serializable
data class MobileReleaseUpdateCheckResponse(
    val hasUpdate: Boolean = false,
    val forceUpdate: Boolean = false,
    val platform: String = "",
    val currentVersionName: String? = null,
    val currentBuildNumber: Long? = null,
    val latestReleaseId: String? = null,
    val latestVersionName: String? = null,
    val latestBuildNumber: Long? = null,
    val minSupportedBuildNumber: Long? = null,
    val releaseNotes: String? = null,
    val downloadUrl: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val sha256: String? = null,
    val publishedAt: String? = null
) {
    fun toReleaseMetadata(): MobileAppReleaseMetadata? {
        if (!hasUpdate) return null
        val version = latestVersionName?.trim().orEmpty()
        if (version.isEmpty() && (latestBuildNumber == null || latestBuildNumber <= 0L)) {
            return null
        }
        val isIos = platform.equals("IOS", ignoreCase = true)
        return MobileAppReleaseMetadata(
            latestVersion = version.ifEmpty { latestBuildNumber.toString() },
            latestBuildNumber = latestBuildNumber,
            forceUpdate = forceUpdate,
            minSupportedBuildNumber = minSupportedBuildNumber,
            releaseNotes = releaseNotes,
            downloadUrl = downloadUrl,
            androidDownloadUrl = if (!isIos) downloadUrl else null,
            iosDownloadUrl = if (isIos) downloadUrl else null,
            fileName = fileName,
            fileSize = fileSize,
            sha256 = sha256,
            publishedAt = publishedAt
        )
    }
}

@Serializable
data class MobileDiscoveryDocument(
    val schemaVersion: String,
    val serverId: String,
    val serverName: String,
    val deploymentMode: String,
    val apiBaseUrl: String,
    val oauth: MobileOAuthMetadata,
    val endpoints: MobileEndpointCatalog,
    val capabilities: MobileServerCapabilities,
    val minSupportedAppVersion: String,
    val appRelease: MobileAppReleaseMetadata? = null
)

@Serializable
data class MobileOAuthMetadata(
    val issuer: String,
    val authorizationEndpoint: String,
    val tokenEndpoint: String,
    val revocationEndpoint: String,
    val userInfoEndpoint: String,
    val jwksUri: String,
    val clientId: String,
    val redirectUri: String,
    val postLogoutRedirectUri: String,
    val scopes: List<String>,
    val pkceRequired: Boolean,
    val pkceCodeChallengeMethod: String,
    val refreshTokenRotation: Boolean
)

@Serializable
data class MobileEndpointCatalog(
    val serviceRoutes: String,
    val personalOverview: String,
    val notificationsInbox: String,
    val notificationsStream: String,
    val mobileDevices: String,
    val attendance: String = "/common/attendance",
    val contacts: String = "/common/contacts",
    val portal: String = "/common/portal",
    val content: String = "/common/content",
    val globalSearch: String = "/common/search",
    val invoice: String = "/common/invoice",
    val workflowPending: String,
    val workflowCompleted: String,
    val analytics: String,
    val aiAssistant: String = "/ai/assistant",
    val infra: String = "/auditing/infra",
    val accountSessions: String = "/common/oidc/account/sessions",
    val externalIdentities: String = "/common/oidc/account/external-identities",
    val qrLogin: String = "/common/oidc/account/qr-login",
    val mobileReleaseCheck: String = "/common/mobile-releases/check",
    val authPolicy: String = "/common/system/settings/auth-policy"
)

@Serializable
data class MobileServerCapabilities(
    val bearerApi: Boolean,
    val workflow: Boolean,
    val lowcodeForms: Boolean,
    val analytics: Boolean,
    val notifications: Boolean,
    val mobilePush: Boolean,
    val attendance: Boolean,
    val contacts: Boolean = false,
    val portal: Boolean = false,
    val content: Boolean = false,
    val aiAssistant: Boolean = false,
    val globalSearch: Boolean = false,
    val infra: Boolean = false,
    val invoice: Boolean = true,
    val accountSecurity: Boolean = true,
    val qrLogin: Boolean = true
)

/**
 * Layer 1 of mobile isolation: a user-saved SimplePoint server instance.
 */
@Serializable
data class ServerProfile(
    val serverId: String,
    val displayName: String,
    val baseUrl: String,
    val deploymentMode: String,
    val lastSyncedEpochMs: Long
)
