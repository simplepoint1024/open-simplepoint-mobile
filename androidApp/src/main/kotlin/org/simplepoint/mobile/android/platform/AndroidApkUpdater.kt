package org.simplepoint.mobile.android.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** State of an in-app Android APK download & package-installer handoff. */
sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : ApkDownloadState {
        val progress: Float?
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }
    data class ReadyToInstall(val file: File, val needsUnknownSourcePermission: Boolean) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

/**
 * Downloads Android APK updates directly into {@code cacheDir/updates/}, verifies optional
 * SHA-256 integrity, and launches the system Android Package Installer via {@link FileProvider}.
 */
object AndroidApkUpdater {

    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 60_000

    /** Returns true when a release URL can be downloaded directly as an APK package. */
    fun supportsDirectApkDownload(url: String, fileName: String?): Boolean {
        val lowerUrl = url.trim().lowercase()
        val lowerName = fileName?.trim()?.lowercase().orEmpty()
        if (!lowerUrl.startsWith("https://") && !lowerUrl.startsWith("http://")) {
            return false
        }
        return lowerName.endsWith(".apk") ||
            lowerUrl.endsWith(".apk") ||
            lowerUrl.contains("/mobile-releases/") && lowerUrl.endsWith("/download")
    }

    /** Downloads the APK stream to app cache with progress reporting and optional SHA-256 check. */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        headers: Map<String, String>,
        suggestedFileName: String?,
        expectedSha256: String?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Remove older cached APKs before downloading a new release.
            updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

            val safeName = sanitizeApkFileName(suggestedFileName)
            val tempFile = File(updatesDir, "$safeName.part")
            val targetFile = File(updatesDir, safeName)

            val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val status = connection.responseCode
                if (status !in 200..299) {
                    val friendly = when (status) {
                        401, 403 -> "当前无权限下载安装包，请重新登录后重试"
                        404 -> "未找到对应的安装包文件，请联系管理员检查发布配置"
                        408, 504 -> "下载安装包超时，请检查网络后重试"
                        502, 503 -> "服务器正在维护或繁忙，请稍后重试"
                        in 500..599 -> "服务器暂时异常，请稍后重试或改用浏览器下载"
                        else -> "安装包下载失败，请稍后重试或改用浏览器下载"
                    }
                    throw IllegalStateException(friendly)
                }
                val totalBytes = connection.contentLengthLong
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                connection.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }
                if (!expectedSha256.isNullOrBlank()) {
                    val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualHex.equals(expectedSha256.trim(), ignoreCase = true)) {
                        tempFile.delete()
                        throw IllegalStateException("下载的安装包校验未通过，可能因网络中断受损，请重试或改用浏览器下载")
                    }
                }
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                targetFile
            } finally {
                connection.disconnect()
            }
        }
    }

    /** Returns true if Android allows this app to launch the system APK package installer. */
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    /** Opens Android's "Install unknown apps" permission screen for this package. */
    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /** Triggers the Android system package installer for a downloaded APK inside {@code cacheDir/updates/}. */
    fun launchPackageInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** Fallback: opens the download URL in the system browser. */
    fun openInBrowser(context: Context, url: String): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun sanitizeApkFileName(raw: String?): String {
        val base = raw?.trim()
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.trimStart('.')
            ?.takeIf { it.isNotBlank() }
            ?: "simplepoint-update.apk"
        return if (base.lowercase().endsWith(".apk")) base else "$base.apk"
    }
}
