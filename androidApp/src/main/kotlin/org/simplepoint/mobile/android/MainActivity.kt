package org.simplepoint.mobile.android

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import android.util.Base64
import android.view.WindowManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.simplepoint.mobile.form.FormAttachmentItem
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.android.i18n.LocalMessageCatalog
import org.simplepoint.mobile.android.i18n.LocalMessageCatalogVersion
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.location.SystemAndroidLocationProvider
import org.simplepoint.mobile.android.platform.AndroidApkUpdater
import org.simplepoint.mobile.android.platform.AndroidSecureTokenStore
import org.simplepoint.mobile.android.platform.AndroidServerProfileStore
import org.simplepoint.mobile.android.platform.ApkDownloadState
import org.simplepoint.mobile.android.platform.CustomTabsOAuthLauncher
import org.simplepoint.mobile.android.push.AndroidNotificationManager
import org.simplepoint.mobile.android.push.VendorPushRouter
import org.simplepoint.mobile.android.theme.AuthenticatedImageLoader
import org.simplepoint.mobile.android.theme.AuthenticatedImageScope
import org.simplepoint.mobile.android.theme.LocalAuthenticatedImageScope
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointTheme
import org.simplepoint.mobile.android.ui.onboarding.ServerOnboardingScreen
import org.simplepoint.mobile.android.ui.scanner.QrScannerDialog
import org.simplepoint.mobile.android.ui.security.AppUpdatePromptDialog
import org.simplepoint.mobile.android.ui.security.BiometricLockOverlay
import org.simplepoint.mobile.android.ui.security.DeviceBiometricHelper
import org.simplepoint.mobile.android.ui.security.MandatoryTwoFactorDialog
import org.simplepoint.mobile.android.ui.security.MobileBrandLaunchScreen
import org.simplepoint.mobile.android.ui.security.QrLoginConfirmDialog
import org.simplepoint.mobile.android.ui.shell.MainShellContentAiBundle
import org.simplepoint.mobile.android.ui.shell.MainShellScreen
import org.simplepoint.mobile.core.auth.AuthSessionState
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.design.ResolvedThemeMode
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.push.PushDeepLinkTarget
import org.simplepoint.mobile.core.push.PushDeviceRegistrationStatus
import org.simplepoint.mobile.core.push.PushRegistrationMode
import org.simplepoint.mobile.core.qr.MobileQrAction
import org.simplepoint.mobile.core.qr.MobileQrRouter
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.ServerDiscoveryResult
import org.simplepoint.mobile.feature.ai.AiChatAttachmentPayload
import org.simplepoint.mobile.form.FormRecordState
import androidx.compose.runtime.Composable
import java.util.Locale

/**
 * Single-activity Compose entry point wiring Android Keystore tokens, Chrome Custom Tabs PKCE
 * callbacks, push deep links, biometric app lock, screenshot guard, native QR scanner,
 * connectivity monitoring, and SimplePoint Web's dual appearance system into KMP runtime.
 */
class MainActivity : FragmentActivity() {

    private val runtime: SimplePointMobileRuntime by lazy {
        SimplePointRuntimeHolder.getOrCreate(applicationContext)
    }

    private val locationProvider: SystemAndroidLocationProvider by lazy {
        SystemAndroidLocationProvider(applicationContext)
    }

    private val pushRouter: VendorPushRouter by lazy {
        VendorPushRouter.createDefault(deviceIdProvider = { runtime.mobileDeviceId() })
    }

    private var onboardingError by mutableStateOf<String?>(null)
    private var showServerManager by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)
    private var notificationPermissionGranted by mutableStateOf(false)
    private var hasPromptedNotificationPermission by mutableStateOf(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    /** Prevents spurious app-lock prompts when launching expected in-app system flows. */
    fun suppressNextBackgroundLock() {
        runtime.appLock.suppressNextBackgroundLock(SystemClock.elapsedRealtime())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Arm the cold-launch lock gate synchronously before the first Compose frame renders.
        runtime.appLock.beginColdLaunch(
            hasSavedServer = runtime.serverProfiles.state.value.activeDiscovery != null,
            lockEnabled = runtime.biometricLockEnabled.value
        )
        AndroidNotificationManager.ensureChannels(applicationContext)
        notificationPermissionGranted = AndroidNotificationManager.isNotificationPermissionGranted(this)
        registerConnectivityObserver()
        handleIncomingIntent(intent)

        setContent {
            val scope = rememberCoroutineScope()
            val serverState by runtime.serverProfiles.state.collectAsStateWithLifecycle()
            val authState by runtime.auth.sessionState.collectAsStateWithLifecycle()
            val appLockState by runtime.appLock.state.collectAsStateWithLifecycle()
            val languagePreference by runtime.languagePreference.collectAsStateWithLifecycle()
            val activeLocale by runtime.activeLocale.collectAsStateWithLifecycle()
            val messageCatalogVersion by runtime.messageCatalog.version.collectAsStateWithLifecycle()
            val workspaceState by runtime.workspace.state.collectAsStateWithLifecycle()
            val preventScreenshots by runtime.preventScreenshots.collectAsStateWithLifecycle()
            var connecting by remember { mutableStateOf(false) }
            var activeQrScanCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
            var activeQrScanTitle by remember { mutableStateOf<String?>(null) }
            var pendingLocationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
            var pendingCameraAction by remember { mutableStateOf<(() -> Unit)?>(null) }
            var pendingFileUploadRequest by remember { mutableStateOf<Pair<String, (FormAttachmentItem) -> Unit>?>(null) }
            var pendingPhotoUploadRequest by remember { mutableStateOf<Triple<String, String?, (FormAttachmentItem) -> Unit>?>(null) }
            var pendingCameraFile by remember { mutableStateOf<File?>(null) }
            var pendingAvatarCameraFile by remember { mutableStateOf<File?>(null) }
            var pendingInvoiceCameraFile by remember { mutableStateOf<File?>(null) }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                val action = pendingCameraAction
                pendingCameraAction = null
                if (granted) {
                    action?.invoke()
                } else {
                    Toast.makeText(this@MainActivity, "未授予相机权限，请在系统设置中开启", Toast.LENGTH_SHORT).show()
                }
            }

            val filePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                val req = pendingFileUploadRequest
                pendingFileUploadRequest = null
                if (uri == null || req == null) return@rememberLauncherForActivityResult
                val discovery = serverState.activeDiscovery ?: return@rememberLauncherForActivityResult
                val ctx = workspaceState.workspaceContext ?: return@rememberLauncherForActivityResult
                scope.launch {
                    val (fileName, mimeType, bytes) = withContext(Dispatchers.IO) {
                        readUriBytes(uri)
                    }
                    if (bytes == null) {
                        Toast.makeText(this@MainActivity, "无法读取所选文件", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    runtime.appRuntime.uploadAttachment(discovery, ctx, req.first, fileName, mimeType, bytes)
                        .onSuccess { uploaded -> req.second(uploaded) }
                        .onFailure { ex ->
                            Toast.makeText(
                                this@MainActivity,
                                runtime.formatError(ex, MobileErrorContext.UPLOAD),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                }
            }

            val cameraCaptureLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.TakePicture()
            ) { captured ->
                val req = pendingPhotoUploadRequest
                val targetFile = pendingCameraFile
                pendingPhotoUploadRequest = null
                pendingCameraFile = null
                if (!captured || req == null || targetFile == null || !targetFile.exists()) return@rememberLauncherForActivityResult
                val discovery = serverState.activeDiscovery ?: return@rememberLauncherForActivityResult
                val ctx = workspaceState.workspaceContext ?: return@rememberLauncherForActivityResult
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) {
                        prepareCapturedPhotoBytes(targetFile, req.second)
                    }
                    targetFile.delete()
                    if (bytes == null) {
                        Toast.makeText(this@MainActivity, "照片处理失败", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val photoName = "photo_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
                    runtime.appRuntime.uploadAttachment(discovery, ctx, req.first, photoName, "image/jpeg", bytes)
                        .onSuccess { uploaded -> req.third(uploaded) }
                        .onFailure { ex ->
                            Toast.makeText(
                                this@MainActivity,
                                runtime.formatError(ex, MobileErrorContext.UPLOAD),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                }
            }

            val avatarGalleryLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    val (fileName, _, rawBytes) = withContext(Dispatchers.IO) {
                        readUriBytes(uri)
                    }
                    val bytes = rawBytes?.let { withContext(Dispatchers.IO) { compressAvatarBytes(it) } }
                    if (bytes == null) {
                        Toast.makeText(this@MainActivity, "无法读取所选图片", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val safeName = fileName.substringBeforeLast('.').ifBlank { "avatar" } + ".jpg"
                    runtime.uploadCurrentUserAvatar(
                        fileName = safeName,
                        mimeType = "image/jpeg",
                        bytes = bytes
                    ).onSuccess { updated ->
                        AuthenticatedImageLoader.invalidateUrl(updated.picture)
                    }.onFailure { ex ->
                        Toast.makeText(
                            this@MainActivity,
                            runtime.formatError(ex, MobileErrorContext.UPLOAD),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            val avatarCameraLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.TakePicture()
            ) { captured ->
                val targetFile = pendingAvatarCameraFile
                pendingAvatarCameraFile = null
                if (!captured || targetFile == null || !targetFile.exists()) return@rememberLauncherForActivityResult
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) {
                        prepareCapturedPhotoBytes(targetFile, null)
                    }
                    targetFile.delete()
                    if (bytes == null) {
                        Toast.makeText(this@MainActivity, "头像处理失败", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val fileName = "avatar_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
                    runtime.uploadCurrentUserAvatar(fileName, "image/jpeg", bytes)
                        .onSuccess { updated ->
                            AuthenticatedImageLoader.invalidateUrl(updated.picture)
                        }
                        .onFailure { ex ->
                            Toast.makeText(
                                this@MainActivity,
                                runtime.formatError(ex, MobileErrorContext.UPLOAD),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                }
            }

            val invoiceFilePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri == null) return@rememberLauncherForActivityResult
                val discovery = serverState.activeDiscovery ?: return@rememberLauncherForActivityResult
                val ctx = workspaceState.workspaceContext ?: return@rememberLauncherForActivityResult
                scope.launch {
                    val (fileName, mimeType, bytes) = withContext(Dispatchers.IO) {
                        readUriBytes(uri)
                    }
                    if (bytes == null) {
                        Toast.makeText(this@MainActivity, "无法读取所选发票文件", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    runtime.invoice.uploadInvoiceFile(
                        discovery = discovery,
                        workspace = ctx,
                        bytes = bytes,
                        filename = fileName,
                        contentType = mimeType
                    ).onSuccess { res ->
                        val toastMsg = when {
                            res.duplicateReusable -> "该发票已在票夹中，可直接复用剩余额度"
                            res.savedInvoices.isNotEmpty() -> "已识别入夹 ${res.savedInvoices.size} 张发票"
                            else -> "发票上传完成"
                        }
                        Toast.makeText(this@MainActivity, toastMsg, Toast.LENGTH_SHORT).show()
                    }.onFailure { ex ->
                        Toast.makeText(
                            this@MainActivity,
                            runtime.formatError(ex, MobileErrorContext.UPLOAD),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            val invoiceCameraLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.TakePicture()
            ) { captured ->
                val targetFile = pendingInvoiceCameraFile
                pendingInvoiceCameraFile = null
                if (!captured || targetFile == null || !targetFile.exists()) return@rememberLauncherForActivityResult
                val discovery = serverState.activeDiscovery ?: return@rememberLauncherForActivityResult
                val ctx = workspaceState.workspaceContext ?: return@rememberLauncherForActivityResult
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) {
                        prepareCapturedPhotoBytes(targetFile, null)
                    }
                    targetFile.delete()
                    if (bytes == null) {
                        Toast.makeText(this@MainActivity, "发票照片处理失败", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val fileName = "invoice_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
                    runtime.invoice.uploadInvoiceFile(
                        discovery = discovery,
                        workspace = ctx,
                        bytes = bytes,
                        filename = fileName,
                        contentType = "image/jpeg"
                    ).onSuccess { res ->
                        val toastMsg = when {
                            res.duplicateReusable -> "该发票已在票夹中，可直接复用剩余额度"
                            res.savedInvoices.isNotEmpty() -> "已识别入夹 ${res.savedInvoices.size} 张发票"
                            else -> "拍照收票已完成"
                        }
                        Toast.makeText(this@MainActivity, toastMsg, Toast.LENGTH_SHORT).show()
                    }.onFailure { ex ->
                        Toast.makeText(
                            this@MainActivity,
                            runtime.formatError(ex, MobileErrorContext.UPLOAD),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            val aiAttachmentPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    val (fileName, mimeType, bytes) = withContext(Dispatchers.IO) {
                        readUriBytes(uri)
                    }
                    if (bytes == null) {
                        Toast.makeText(this@MainActivity, "无法读取所选附件", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val b64 = withContext(Dispatchers.Default) {
                        Base64.encodeToString(bytes, Base64.NO_WRAP)
                    }
                    val kind = if (mimeType.startsWith("image/", ignoreCase = true)) "IMAGE" else "DOCUMENT"
                    val err = runtime.aiAssistant.addDraftAttachment(
                        AiChatAttachmentPayload(
                            fileName = fileName,
                            mimeType = mimeType,
                            size = bytes.size.toLong(),
                            kind = kind,
                            base64Data = b64
                        )
                    )
                    if (err != null) {
                        Toast.makeText(this@MainActivity, err, Toast.LENGTH_SHORT).show()
                    }
                }
            }

            fun runWithCameraPermission(onGranted: () -> Unit) {
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    onGranted()
                } else {
                    pendingCameraAction = onGranted
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            val locationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { grants ->
                val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                val action = pendingLocationAction
                pendingLocationAction = null
                if (granted) {
                    action?.invoke()
                } else {
                    runtime.attendance.setLocating(
                        locating = false,
                        errorMessage = "未授予前台定位权限，请在系统设置中允许定位后重试"
                    )
                }
            }

            fun runWithLocationPermission(onGranted: () -> Unit) {
                if (locationProvider.hasLocationPermission()) {
                    onGranted()
                } else {
                    pendingLocationAction = onGranted
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            }

            LaunchedEffect(preventScreenshots) {
                if (preventScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                notificationPermissionGranted = AndroidNotificationManager.isNotificationPermissionGranted(this@MainActivity)
                if (granted || notificationPermissionGranted) {
                    scope.launch { syncPushDeviceRegistration(showFeedback = true) }
                } else {
                    runtime.personal.setDeviceRegistrationStatus(
                        PushDeviceRegistrationStatus(
                            mode = PushRegistrationMode.PERMISSION_REQUIRED,
                            deviceId = runtime.mobileDeviceId(),
                            detailMessage = "未授予系统通知权限，请在系统设置中开启通知后重试"
                        )
                    )
                    Toast.makeText(this@MainActivity, "未授予通知权限，可点击设置前往系统通知管理开启", Toast.LENGTH_SHORT).show()
                }
            }

            fun requestNotificationPermissionFromUi() {
                notificationPermissionGranted = AndroidNotificationManager.isNotificationPermissionGranted(this@MainActivity)
                if (notificationPermissionGranted) {
                    scope.launch { syncPushDeviceRegistration(showFeedback = true) }
                    return
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val alreadyDenied = hasPromptedNotificationPermission &&
                        !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                    if (alreadyDenied) {
                        AndroidNotificationManager.openSystemNotificationSettings(this@MainActivity)
                    } else {
                        hasPromptedNotificationPermission = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    AndroidNotificationManager.openSystemNotificationSettings(this@MainActivity)
                }
            }

            val isOnline by runtime.isNetworkOnline.collectAsStateWithLifecycle()
            LaunchedEffect(
                authState,
                appLockState.locked,
                appLockState.coldLaunchResolved,
                serverState.activeServerId,
                workspaceState.workspaceContext?.tenantId,
                workspaceState.workspaceContext?.roleId,
                isOnline,
                notificationPermissionGranted
            ) {
                val authenticated = authState is AuthSessionState.Authenticated
                val ctx = workspaceState.workspaceContext
                if (!authenticated || ctx == null || !appLockState.coldLaunchResolved || appLockState.locked) {
                    return@LaunchedEffect
                }
                if (!notificationPermissionGranted && !hasPromptedNotificationPermission &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    hasPromptedNotificationPermission = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (isOnline) {
                    syncPushDeviceRegistration(showFeedback = false)
                    val sseJob = launch {
                        runtime.observeActiveNotificationStream { alerts ->
                            alerts.forEach { alert ->
                                AndroidNotificationManager.postIncomingAlert(this@MainActivity, alert)
                            }
                        }
                    }
                    val pollJob = launch {
                        while (isActive) {
                            delay(30_000L)
                            val alerts = runCatching { runtime.reconcileNotificationsNow() }.getOrDefault(emptyList())
                            alerts.forEach { alert ->
                                AndroidNotificationManager.postIncomingAlert(this@MainActivity, alert)
                            }
                        }
                    }
                    try {
                        sseJob.join()
                    } finally {
                        sseJob.cancel()
                        pollJob.cancel()
                    }
                }
            }

            LaunchedEffect(Unit) {
                // Phase 1: check local Keystore tokens immediately (zero network latency) so the
                // app-lock shield appears directly without any unlocked interactive window.
                val restored = runtime.restoreLocalSessionOnLaunch()
                if (restored) {
                    // Phase 2: refresh discovery, tokens, and workspace data in the background.
                    launch {
                        runtime.hydrateActiveSessionAfterLaunch()
                    }
                }
            }

            fun openQrScanner(title: String? = null, onScanned: (String) -> Unit) {
                runWithCameraPermission {
                    activeQrScanTitle = title
                    activeQrScanCallback = onScanned
                }
            }

            fun connectServerFromRawUrl(rawUrl: String) {
                scope.launch {
                    connecting = true
                    onboardingError = null
                    when (val result = runtime.connectServer(rawUrl)) {
                        is ServerDiscoveryResult.Success -> {
                            if (runtime.auth.sessionState.value is AuthSessionState.Authenticated) {
                                showServerManager = false
                            } else {
                                showServerManager = true
                            }
                        }
                        is ServerDiscoveryResult.UpgradeRequired -> {
                            onboardingError = "需要更新 App 至 v${result.minSupportedAppVersion} 或更高版本"
                        }
                        is ServerDiscoveryResult.Failure -> {
                            onboardingError = result.message
                            Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                    connecting = false
                }
            }

            SimplePointTheme(appearance = workspaceState.appearance, locale = activeLocale) {
                CompositionLocalProvider(
                    LocalMessageCatalog provides runtime.messageCatalog,
                    LocalMessageCatalogVersion provides messageCatalogVersion
                ) {
                val sp = LocalSimplePointTheme.current
                val tr = LocalMobileStrings.current
                val isDark = sp.resolvedMode == ResolvedThemeMode.DARK
                DisposableEffect(isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        }
                    )
                    onDispose {}
                }

                val isAuthenticated = authState is AuthSessionState.Authenticated && !showServerManager
                val expiredNotice = (authState as? AuthSessionState.Expired)?.let {
                    runtime.messageCatalog.translate("error.unauthorized")
                }

                if (!appLockState.coldLaunchResolved) {
                    MobileBrandLaunchScreen()
                } else if (appLockState.locked && isAuthenticated) {
                    BiometricLockOverlay(
                        errorMessage = lockError,
                        onRequestUnlock = {
                            lockError = null
                            DeviceBiometricHelper.authenticate(
                                activity = this@MainActivity,
                                title = tr.biometricPromptTitle,
                                subtitle = tr.biometricPromptSubtitle,
                                onSuccess = {
                                    runtime.appLock.onUnlockSucceeded()
                                    lockError = null
                                },
                                onError = { msg -> lockError = msg }
                            )
                        }
                    )
                } else if (!isAuthenticated) {
                    ServerOnboardingScreen(
                        registryState = serverState,
                        connecting = connecting,
                        errorMessage = onboardingError,
                        sessionExpiredNotice = expiredNotice,
                        languagePreference = languagePreference,
                        onSelectLanguage = { code ->
                            scope.launch {
                                runtime.setLanguagePreference(code, Locale.getDefault().toLanguageTag())
                            }
                        },
                        onConnectServer = { rawUrl ->
                            scope.launch {
                                connecting = true
                                onboardingError = null
                                when (val result = runtime.connectServer(rawUrl)) {
                                    is ServerDiscoveryResult.Success -> {
                                        if (runtime.auth.sessionState.value is AuthSessionState.Authenticated) {
                                            showServerManager = false
                                        }
                                    }
                                    is ServerDiscoveryResult.UpgradeRequired -> {
                                        onboardingError = "${tr.upgradeRequiredPrefix}${result.minSupportedAppVersion}${tr.upgradeRequiredSuffix}"
                                    }
                                    is ServerDiscoveryResult.Failure -> {
                                        onboardingError = result.message
                                    }
                                }
                                connecting = false
                            }
                        },
                        onSelectSavedServer = { serverId ->
                            scope.launch {
                                onboardingError = null
                                runtime.switchServer(serverId)
                                if (runtime.auth.sessionState.value is AuthSessionState.Authenticated) {
                                    showServerManager = false
                                }
                            }
                        },
                        onRemoveSavedServer = { serverId ->
                            scope.launch { runtime.removeServer(serverId) }
                        },
                        onStartBrowserLogin = {
                            val pending = runtime.beginLogin()
                            if (pending == null) {
                                onboardingError = tr.selectValidServerError
                            } else {
                                suppressNextBackgroundLock()
                                runCatching {
                                    CustomTabsOAuthLauncher.launch(
                                        context = this@MainActivity,
                                        authorizeUrl = pending.authorizeUrl,
                                        toolbarColor = sp.primaryColor.toArgb()
                                    )
                                }.onFailure {
                                    onboardingError = "未检测到可用的系统浏览器，请安装浏览器后重试"
                                }
                            }
                        },
                        onOpenQrScanner = {
                            openQrScanner(tr.scanQrConnectServer) { raw ->
                                val extracted = MobileQrRouter.extractServerUrl(raw)
                                if (extracted != null) {
                                    connectServerFromRawUrl(extracted)
                                } else {
                                    onboardingError = tr.scanQrInvalidServer
                                }
                            }
                        }
                    )
                } else {
                    AuthenticatedMainShellHost(
                        onPickAttachmentFile = { fieldId, onUploaded ->
                            suppressNextBackgroundLock()
                            pendingFileUploadRequest = fieldId to onUploaded
                            filePickerLauncher.launch(arrayOf("*/*"))
                        },
                        onCaptureAttachmentPhoto = { fieldId, watermarkPolicy, onUploaded ->
                            runWithCameraPermission {
                                suppressNextBackgroundLock()
                                val camDir = File(cacheDir, "camera").apply { mkdirs() }
                                val outFile = File(camDir, "capture_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(this@MainActivity, "${packageName}.fileprovider", outFile)
                                pendingCameraFile = outFile
                                pendingPhotoUploadRequest = Triple(fieldId, watermarkPolicy, onUploaded)
                                cameraCaptureLauncher.launch(uri)
                            }
                        },
                        onPickAvatarFromGallery = {
                            suppressNextBackgroundLock()
                            avatarGalleryLauncher.launch("image/*")
                        },
                        onCaptureAvatarFromCamera = {
                            runWithCameraPermission {
                                suppressNextBackgroundLock()
                                val photoDir = File(cacheDir, "captured_photos").apply { mkdirs() }
                                val target = File(photoDir, "avatar_${System.currentTimeMillis()}.jpg")
                                pendingAvatarCameraFile = target
                                val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.fileprovider", target)
                                avatarCameraLauncher.launch(uri)
                            }
                        },
                        onImportInvoiceFile = {
                            suppressNextBackgroundLock()
                            invoiceFilePickerLauncher.launch(
                                arrayOf("application/pdf", "application/xml", "text/xml", "image/*", "*/*")
                            )
                        },
                        onCaptureInvoicePhoto = {
                            runWithCameraPermission {
                                suppressNextBackgroundLock()
                                val photoDir = File(cacheDir, "captured_photos").apply { mkdirs() }
                                val target = File(photoDir, "invoice_${System.currentTimeMillis()}.jpg")
                                pendingInvoiceCameraFile = target
                                val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.fileprovider", target)
                                invoiceCameraLauncher.launch(uri)
                            }
                        },
                        onPickAiAttachment = {
                            suppressNextBackgroundLock()
                            aiAttachmentPickerLauncher.launch(
                                arrayOf("image/*", "application/pdf", "text/*", "application/json", "*/*")
                            )
                        },
                        onRunWithLocationPermission = ::runWithLocationPermission,
                        onOpenQrScanner = { onScanned -> openQrScanner(onScanned = onScanned) },
                        onConnectScannedServer = ::connectServerFromRawUrl,
                        onRequestNotificationPermission = ::requestNotificationPermissionFromUi,
                        onOpenSystemNotificationSettings = {
                            suppressNextBackgroundLock()
                            AndroidNotificationManager.openSystemNotificationSettings(this@MainActivity)
                        },
                        onSyncPushDevice = {
                            scope.launch { syncPushDeviceRegistration(showFeedback = true) }
                        },
                        onSendLocalTestNotification = {
                            val activeServerId = serverState.activeServerId ?: "local"
                            val activeTenantId = workspaceState.activeTenant?.tenantId
                            if (!AndroidNotificationManager.isNotificationPermissionGranted(this@MainActivity)) {
                                requestNotificationPermissionFromUi()
                            } else {
                                val posted = AndroidNotificationManager.postTestNotification(
                                    context = this@MainActivity,
                                    serverId = activeServerId,
                                    tenantId = activeTenantId
                                )
                                Toast.makeText(
                                    this@MainActivity,
                                    if (posted) "已发送测试通知，请在手机通知栏查看" else "系统通知发送失败，请检查系统通知设置",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }

                // Shared Native CameraX + ZXing QR / Barcode Scanner Overlay
                activeQrScanCallback?.let { callback ->
                    QrScannerDialog(
                        title = activeQrScanTitle,
                        onDismiss = {
                            activeQrScanCallback = null
                            activeQrScanTitle = null
                        },
                        onScanned = { text ->
                            activeQrScanCallback = null
                            activeQrScanTitle = null
                            callback(text)
                        }
                    )
                }
                }
            }
        }
    }

    @Composable
    private fun AuthenticatedMainShellHost(
        onPickAttachmentFile: (String, (FormAttachmentItem) -> Unit) -> Unit,
        onCaptureAttachmentPhoto: (String, String?, (FormAttachmentItem) -> Unit) -> Unit,
        onPickAvatarFromGallery: () -> Unit,
        onCaptureAvatarFromCamera: () -> Unit,
        onImportInvoiceFile: () -> Unit,
        onCaptureInvoicePhoto: () -> Unit,
        onPickAiAttachment: () -> Unit,
        onRunWithLocationPermission: (() -> Unit) -> Unit,
        onOpenQrScanner: ((String) -> Unit) -> Unit,
        onConnectScannedServer: (String) -> Unit,
        onRequestNotificationPermission: () -> Unit,
        onOpenSystemNotificationSettings: () -> Unit,
        onSyncPushDevice: () -> Unit,
        onSendLocalTestNotification: () -> Unit
    ) {
        val sp = LocalSimplePointTheme.current
        val tr = LocalMobileStrings.current
        val serverState by runtime.serverProfiles.state.collectAsStateWithLifecycle()
        val workspaceState by runtime.workspace.state.collectAsStateWithLifecycle()
        val personalState by runtime.personal.state.collectAsStateWithLifecycle()
        val portalState by runtime.portal.state.collectAsStateWithLifecycle()
        val contentState by runtime.content.state.collectAsStateWithLifecycle()
        val aiAssistantState by runtime.aiAssistant.state.collectAsStateWithLifecycle()
        val workflowState by runtime.workflow.state.collectAsStateWithLifecycle()
        val analyticsState by runtime.analytics.state.collectAsStateWithLifecycle()
        val attendanceState by runtime.attendance.state.collectAsStateWithLifecycle()
        val contactsState by runtime.contacts.state.collectAsStateWithLifecycle()
        val invoiceState by runtime.invoice.state.collectAsStateWithLifecycle()
        val userProfileState by runtime.userProfile.state.collectAsStateWithLifecycle()
        val accountSecurityState by runtime.accountSecurity.state.collectAsStateWithLifecycle()
        val globalSearchState by runtime.globalSearch.state.collectAsStateWithLifecycle()
        val appRuntimeState by runtime.appRuntime.state.collectAsStateWithLifecycle()
        val pendingDestination by runtime.pendingDestination.collectAsStateWithLifecycle()
        val languagePreference by runtime.languagePreference.collectAsStateWithLifecycle()
        val pinnedAppPaths by runtime.pinnedAppPaths.collectAsStateWithLifecycle()
        val isNetworkOnline by runtime.isNetworkOnline.collectAsStateWithLifecycle()
        val availableAppUpdate by runtime.availableAppUpdate.collectAsStateWithLifecycle()
        val showAppUpdatePrompt by runtime.showAppUpdatePrompt.collectAsStateWithLifecycle()
        val checkingAppUpdate by runtime.checkingAppUpdate.collectAsStateWithLifecycle()
        val appUpdateFeedback by runtime.appUpdateFeedback.collectAsStateWithLifecycle()
        val biometricLockEnabled by runtime.biometricLockEnabled.collectAsStateWithLifecycle()
        val biometricLockTimeoutMinutes by runtime.biometricLockTimeoutMinutes.collectAsStateWithLifecycle()
        val preventScreenshots by runtime.preventScreenshots.collectAsStateWithLifecycle()
        var apkDownloadState by remember { mutableStateOf<ApkDownloadState>(ApkDownloadState.Idle) }
        val hostScope = rememberCoroutineScope()

        val primaryColorArgb by rememberUpdatedState(sp.primaryColor.toArgb())
        val bioTitle by rememberUpdatedState(tr.biometricPromptTitle)
        val bioSubtitle by rememberUpdatedState(tr.biometricPromptSubtitle)
        val bindings = remember(this) {
            MainShellBindings(
                activity = this,
                runtime = runtime,
                locationProvider = locationProvider,
                primaryToolbarColor = { primaryColorArgb },
                biometricTitleProvider = { bioTitle },
                biometricSubtitleProvider = { bioSubtitle },
                onOpenServerManagerInternal = { showServerManager = true },
                onClearLockAndManagerOnLogout = {
                    showServerManager = false
                    runtime.appLock.onLoggedOut()
                },
                onOpenDownloadedAttachment = ::openDownloadedAttachment,
                onRunWithLocationPermission = onRunWithLocationPermission
            )
        }

        val imageScope = remember(
            serverState.activeServerId,
            workspaceState.activeTenant?.tenantId,
            workspaceState.activeRole?.resolvedRoleId,
            workspaceState.user?.sub
        ) {
            AuthenticatedImageScope(
                scopeKey = listOf(
                    serverState.activeServerId.orEmpty(),
                    workspaceState.activeTenant?.tenantId.orEmpty(),
                    workspaceState.user?.sub.orEmpty()
                ).joinToString("|"),
                refreshHeadersProvider = bindings.tenantLogoRefreshHeadersProvider
            )
        }

        CompositionLocalProvider(LocalAuthenticatedImageScope provides imageScope) {
            MainShellScreen(
            serverState = serverState,
            workspaceState = workspaceState,
            personalState = personalState,
            portalState = portalState,
            contentAi = MainShellContentAiBundle(
                contentState = contentState,
                aiAssistantState = aiAssistantState,
                onLoadContentList = bindings.onLoadContentList,
                onOpenContentDetail = bindings.onOpenContentDetail,
                onCloseContentDetail = runtime.content::clearDetail,
                onAcknowledgeContent = bindings.onAcknowledgeContent,
                onToggleNewsLike = bindings.onToggleNewsLike,
                onPostNewsComment = bindings.onPostNewsComment,
                onDownloadContentAttachment = bindings.onDownloadContentAttachment,
                onLoadAiBootstrap = bindings.onLoadAiBootstrap,
                onSelectAiAgent = runtime.aiAssistant::selectAgent,
                onSelectAiModel = runtime.aiAssistant::selectModel,
                onSelectAiThinkingEffort = runtime.aiAssistant::selectThinkingEffort,
                onStartNewAiChat = runtime.aiAssistant::startNewConversation,
                onOpenAiConversation = bindings.onOpenAiConversation,
                onDeleteAiConversation = bindings.onDeleteAiConversation,
                onPickAiAttachment = onPickAiAttachment,
                onRemoveAiAttachment = runtime.aiAssistant::removeDraftAttachment,
                onSendAiMessage = bindings.onSendAiMessage,
                onDecideAiPendingAction = bindings.onDecideAiPendingAction
            ),
            workflowState = workflowState,
            analyticsState = analyticsState,
            attendanceState = attendanceState,
            contactsState = contactsState,
            invoiceState = invoiceState,
            userProfileState = userProfileState,
            accountSecurityState = accountSecurityState,
            globalSearchState = globalSearchState,
            pinnedAppPaths = pinnedAppPaths,
            isNetworkOnline = isNetworkOnline,
            availableAppUpdate = availableAppUpdate,
            biometricLockEnabled = biometricLockEnabled,
            biometricLockTimeoutMinutes = biometricLockTimeoutMinutes,
            preventScreenshots = preventScreenshots,
            calibratedNowProvider = runtime.attendance::calibratedNowEpochMs,
            appRuntimeState = appRuntimeState,
            pendingDestination = pendingDestination,
            languagePreference = languagePreference,
            tenantLogoUrlResolver = bindings.tenantLogoUrlResolver,
            tenantLogoHeadersProvider = bindings.tenantLogoHeadersProvider,
            onConsumePendingDestination = runtime::consumePendingDestination,
            onSelectLanguage = bindings.onSelectLanguage,
            onSwitchTenant = bindings.onSwitchTenant,
            onSwitchRole = bindings.onSwitchRole,
            onRefreshWorkspace = bindings.onRefreshWorkspace,
            onSwitchPortal = bindings.onSwitchPortal,
            onOpenPortalView = bindings.onOpenPortalView,
            onSavePortalMobileOverlay = bindings.onSavePortalMobileOverlay,
            onResetPortalOverlay = bindings.onResetPortalOverlay,
            onMarkNotificationRead = bindings.onMarkNotificationRead,
            onMarkAllNotificationsRead = bindings.onMarkAllNotificationsRead,
            onSelectWorkflowTab = bindings.onSelectWorkflowTab,
            onToggleWorkflowArchived = bindings.onToggleWorkflowArchived,
            onLoadMoreWorkflowItems = bindings.onLoadMoreWorkflowItems,
            onToggleArchiveWorkflowItem = bindings.onToggleArchiveWorkflowItem,
            onOpenStartWorkflowProcess = bindings.onOpenStartWorkflowProcess,
            onSelectStartWorkflowDefinition = bindings.onSelectStartWorkflowDefinition,
            onSubmitStartOrResubmitWorkflow = bindings.onSubmitStartOrResubmitWorkflow,
            onCloseStartWorkflowSheet = runtime.workflow::closeStartSheet,
            onOpenWorkflowTask = bindings.onOpenWorkflowTask,
            onOpenWorkflowInstance = bindings.onOpenWorkflowInstance,
            onCloseWorkflowDetail = runtime.workflow::closeDetail,
            onClaimTask = bindings.onClaimTask,
            onApproveTask = bindings.onApproveTask,
            onRejectTask = bindings.onRejectTask,
            onWithdrawInstance = bindings.onWithdrawInstance,
            onCancelWorkflowInstance = bindings.onCancelWorkflowInstance,
            onOpenResubmitWorkflowInstance = bindings.onOpenResubmitWorkflowInstance,
            onSelectWorkflowDiagramNode = bindings.onSelectWorkflowDiagramNode,
            onNavigateLinkedWorkflowInstance = bindings.onNavigateLinkedWorkflowInstance,
            onNavigateBackLinkedWorkflowInstance = bindings.onNavigateBackLinkedWorkflowInstance,
            onOpenWorkflowReferenceDrillThrough = bindings.onOpenWorkflowReferenceDrillThrough,
            onRetryRecordSubmission = bindings.onRetryRecordSubmission,
            onLoadPersonalItems = bindings.onLoadPersonalItems,
            onCreatePersonalItem = bindings.onCreatePersonalItem,
            onPersonalItemAction = bindings.onPersonalItemAction,
            onLoadPersonalTodos = bindings.onLoadPersonalTodos,
            onLoadNotificationsPage = bindings.onLoadNotificationsPage,
            onLoadPersonalMessages = bindings.onLoadPersonalMessages,
            onPersonalMessageAction = bindings.onPersonalMessageAction,
            onDeletePersonalMessage = bindings.onDeletePersonalMessage,
            onMarkAllPersonalMessagesRead = bindings.onMarkAllPersonalMessagesRead,
            onLoadNotificationDetail = bindings.onLoadNotificationDetail,
            onLoadPersonalMessageDetail = bindings.onLoadPersonalMessageDetail,
            onOpenPublishedPageRecord = bindings.onOpenPublishedPageRecord,
            notificationPermissionGranted = notificationPermissionGranted,
            currentDeviceId = runtime.mobileDeviceId(),
            onRequestNotificationPermission = onRequestNotificationPermission,
            onOpenSystemNotificationSettings = onOpenSystemNotificationSettings,
            onSyncPushDevice = onSyncPushDevice,
            onSendLocalTestNotification = onSendLocalTestNotification,
            onSelectAnalyticsDashboard = bindings.onSelectAnalyticsDashboard,
            onSelectAnalyticsDateRange = bindings.onSelectAnalyticsDateRange,
            onRefreshAnalytics = bindings.onRefreshAnalytics,
            onRefreshAttendance = bindings.onRefreshAttendance,
            checkAttendanceLocationPermission = locationProvider::hasLocationPermission,
            onAutoRefreshAttendanceLocation = bindings.onAutoRefreshAttendanceLocation,
            onRequestAttendanceLocation = bindings.onRequestAttendanceLocation,
            onSubmitAttendancePunch = bindings.onSubmitAttendancePunch,
            onLoadMonthlyAttendance = bindings.onLoadMonthlyAttendance,
            onRefreshContacts = bindings.onRefreshContacts,
            onSelectContactsSection = bindings.onSelectContactsSection,
            onDrillIntoContactOrg = bindings.onDrillIntoContactOrg,
            onNavigateContactBreadcrumb = bindings.onNavigateContactBreadcrumb,
            onJumpMyDepartment = bindings.onJumpMyDepartment,
            onSearchContactMembers = bindings.onSearchContactMembers,
            onToggleContactMemberFavoritesOnly = bindings.onToggleContactMemberFavoritesOnly,
            onToggleContactIncludeSubOrgs = bindings.onToggleContactIncludeSubOrgs,
            onLoadMoreContactMembers = bindings.onLoadMoreContactMembers,
            onOpenContactMemberDetail = bindings.onOpenContactMemberDetail,
            onCloseContactMemberDetail = runtime.contacts::closeMemberDetail,
            onOpenMyContactProfile = bindings.onOpenMyContactProfile,
            onCloseMyContactProfile = runtime.contacts::closeMyProfile,
            onSaveMyContactProfile = bindings.onSaveMyContactProfile,
            onSearchExternalContacts = bindings.onSearchExternalContacts,
            onSelectExternalContactGroup = bindings.onSelectExternalContactGroup,
            onSelectExternalContactScope = bindings.onSelectExternalContactScope,
            onToggleExternalFavoritesOnly = bindings.onToggleExternalFavoritesOnly,
            onLoadMoreExternalContacts = bindings.onLoadMoreExternalContacts,
            onSaveExternalContact = bindings.onSaveExternalContact,
            onDeleteExternalContact = bindings.onDeleteExternalContact,
            onToggleContactFavorite = bindings.onToggleContactFavorite,
            onClearContactsFeedback = runtime.contacts::clearFeedback,
            onOpenPublishedPage = bindings.onOpenPublishedPage,
            onClosePublishedPage = runtime.appRuntime::closePage,
            onRefreshPublishedRecords = bindings.onRefreshPublishedRecords,
            onSearchPublishedRecords = bindings.onSearchPublishedRecords,
            onLoadMorePublishedRecords = bindings.onLoadMorePublishedRecords,
            onCreatePublishedRecord = bindings.onCreatePublishedRecord,
            onOpenPublishedRecord = bindings.onOpenPublishedRecord,
            onDeletePublishedRecord = bindings.onDeletePublishedRecord,
            onStartApprovalForRecord = bindings.onStartApprovalForRecord,
            onSelectWorkflowDefinition = bindings.onSelectWorkflowDefinition,
            onUpdateWorkflowTitle = runtime.appRuntime::updateWorkflowSubmissionTitle,
            onUpdateWorkflowVariable = runtime.appRuntime::updateWorkflowSubmissionVariable,
            onUpdateWorkflowCcUsers = runtime.appRuntime::updateWorkflowSubmissionCcUsers,
            onSubmitWorkflowApproval = bindings.onSubmitWorkflowApproval,
            onCloseSubmissionSheet = runtime.appRuntime::closeSubmissionSheet,
            onClosePublishedEditor = runtime.appRuntime::closeEditor,
            onSwitchEditorToEditMode = bindings.onSwitchEditorToEditMode,
            onUpdatePublishedField = bindings.onUpdatePublishedField,
            onUpsertDetailRow = bindings.onUpsertDetailRow,
            onRemoveDetailRow = bindings.onRemoveDetailRow,
            onSearchReferences = bindings.onSearchReferences,
            onLoadMoreReferences = bindings.onLoadMoreReferences,
            onSelectReferenceOption = bindings.onSelectReferenceOption,
            onRefreshReferenceMapping = bindings.onRefreshReferenceMapping,
            onConfirmReferenceMapping = bindings.onConfirmReferenceMapping,
            onDismissReferenceMapping = runtime.appRuntime::dismissPendingReferenceMapping,
            onCloseReferencePicker = runtime.appRuntime::closeReferencePicker,
            onOpenReferenceDetail = bindings.onOpenReferenceDetail,
            onPopDrillThrough = runtime.appRuntime::popDrillThrough,
            onSearchIdentityDirectory = bindings.onSearchIdentityDirectory,
            onCacheIdentityLabels = runtime.appRuntime::cacheIdentityLabels,
            onCloseIdentityPicker = runtime.appRuntime::closeIdentityPicker,
            onPickAttachmentFile = onPickAttachmentFile,
            onCaptureAttachmentPhoto = onCaptureAttachmentPhoto,
            onDownloadOpenAttachment = bindings.onDownloadOpenAttachment,
            onCaptureLocationForField = bindings.onCaptureLocationForField,
            onOpenScene = bindings.onOpenScene,
            onApplyTopScene = bindings.onApplyTopScene,
            onDismissTopScene = bindings.onDismissTopScene,
            onResetForm = bindings.onResetForm,
            onSelectRelatedTab = bindings.onSelectRelatedTab,
            onLoadMoreRelatedTab = bindings.onLoadMoreRelatedTab,
            onOpenRelatedRecord = bindings.onOpenRelatedRecord,
            onPreviewCalculation = bindings.onPreviewCalculation,
            onSavePublishedDraft = bindings.onSavePublishedDraft,
            onSubmitPublishedRecord = bindings.onSubmitPublishedRecord,
            onUpdateAppearance = bindings.onUpdateAppearance,
            onOpenServerManager = bindings.onOpenServerManager,
            onSwitchServer = bindings.onSwitchServer,
            onUnregisterDevice = bindings.onUnregisterDevice,
            onLogout = bindings.onLogout,
            onRunGlobalSearch = bindings.onRunGlobalSearch,
            onClearGlobalSearch = runtime.globalSearch::clear,
            onTogglePinApp = runtime::togglePinApp,
            onCreateTodo = bindings.onCreateTodo,
            onToggleTodoComplete = bindings.onToggleTodoComplete,
            onDeleteTodo = bindings.onDeleteTodo,
            onBatchApproveTasks = bindings.onBatchApproveTasks,
            onClearBatchSummary = runtime.workflow::clearBatchSummary,
            onOpenWorkflowTaskById = bindings.onOpenWorkflowTaskById,
            onOpenWorkflowInstanceById = bindings.onOpenWorkflowInstanceById,
            onOpenColleagueByName = bindings.onOpenColleagueByName,
            onUploadSignature = bindings.onUploadSignature,
            onRequestQrScan = onOpenQrScanner,
            onConnectScannedServer = onConnectScannedServer,
            onToggleBiometricLock = bindings.onToggleBiometricLock,
            onSelectBiometricTimeout = runtime::setBiometricLockTimeoutMinutes,
            onTogglePreventScreenshots = runtime::setPreventScreenshotsEnabled,
            onOpenUpdateUrl = bindings.onOpenUpdateUrl,
            onDismissUpdateBanner = runtime::dismissAppUpdateBanner,
            checkingAppUpdate = checkingAppUpdate,
            appUpdateFeedback = appUpdateFeedback,
            onCheckForAppUpdate = bindings.onCheckForAppUpdate,
            onClearAppUpdateFeedback = runtime::clearAppUpdateFeedback,
            onScanQrLogin = bindings.onScanQrLogin,
            onLoadUserProfile = bindings.onLoadUserProfile,
            onPickAvatarFromGallery = onPickAvatarFromGallery,
            onCaptureAvatarFromCamera = onCaptureAvatarFromCamera,
            onSaveUserProfile = bindings.onSaveUserProfile,
            onChangeUserPassword = bindings.onChangeUserPassword,
            onSendEmailVerificationCode = bindings.onSendEmailVerificationCode,
            onConfirmEmailVerificationCode = bindings.onConfirmEmailVerificationCode,
            onClearUserProfileFeedback = runtime.userProfile::clearFeedback,
            onLoadMyPermissions = bindings.onLoadMyPermissions,
            onOpenPermissionPageDetail = bindings.onOpenPermissionPageDetail,
            onClosePermissionPageDetail = runtime.userProfile::closePageAccessDetail,
            onLoadAccountSecurity = bindings.onLoadAccountSecurity,
            onRevokeSession = bindings.onRevokeSession,
            onRevokeOtherSessions = bindings.onRevokeOtherSessions,
            onLinkExternalIdentity = bindings.onLinkExternalIdentity,
            onUnlinkExternalIdentity = bindings.onUnlinkExternalIdentity,
            onRefreshTwoFactorStatus = bindings.onRefreshTwoFactorStatus,
            onStartTwoFactorSetup = bindings.onStartTwoFactorSetup,
            onConfirmTwoFactorSetup = bindings.onConfirmTwoFactorSetup,
            onDisableTwoFactor = bindings.onDisableTwoFactor,
            onOpenAuthenticatorUri = bindings.onOpenAuthenticatorUri,
            onClearAccountSecurityMessages = runtime.accountSecurity::clearTransientMessages,
            onRefreshInvoiceWallet = bindings.onRefreshInvoiceWallet,
            onSelectInvoiceScopeAndSearch = bindings.onSelectInvoiceScopeAndSearch,
            onLoadMoreInvoiceWallet = bindings.onLoadMoreInvoiceWallet,
            onImportInvoiceFile = onImportInvoiceFile,
            onCaptureInvoicePhoto = onCaptureInvoicePhoto,
            onCreateManualInvoice = bindings.onCreateManualInvoice,
            onVerifyInvoice = bindings.onVerifyInvoice,
            onOpenInvoiceShares = bindings.onOpenInvoiceShares,
            onCloseInvoiceShares = runtime.invoice::closeShares,
            onCreateInvoiceShare = bindings.onCreateInvoiceShare,
            onRevokeInvoiceShare = bindings.onRevokeInvoiceShare,
            onOpenInvoiceTrace = bindings.onOpenInvoiceTrace,
            onCloseInvoiceTrace = runtime.invoice::closeTrace,
            onClearInvoiceFeedback = runtime.invoice::clearFeedback,
            onPreviewInvoiceSplit = bindings.onPreviewInvoiceSplit,
            onClearInvoicePreview = runtime.invoice::clearPreview,
            onApplyInvoiceSelection = bindings.onApplyInvoiceSelection
        )

            // 1. Mobile QR Login Confirmation Dialog
            accountSecurityState.qrLoginPreview?.let { preview ->
                val serverName = serverState.profiles.firstOrNull { it.serverId == serverState.activeServerId }?.displayName
                    ?: serverState.activeDiscovery?.serverName
                    ?: "SimplePoint"
                QrLoginConfirmDialog(
                    preview = preview,
                    serverName = serverName,
                    submitting = accountSecurityState.qrLoginSubmitting,
                    errorMessage = accountSecurityState.errorMessage,
                    onConfirm = {
                        hostScope.launch {
                            val discovery = serverState.activeDiscovery ?: return@launch
                            runtime.accountSecurity.confirmQrLogin(discovery, preview.ticket)
                                .onSuccess {
                                    Toast.makeText(this@MainActivity, "已确认网页端扫码登录", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    onReject = {
                        hostScope.launch {
                            val discovery = serverState.activeDiscovery
                            if (discovery != null) {
                                runtime.accountSecurity.rejectQrLogin(discovery, preview.ticket)
                            } else {
                                runtime.accountSecurity.dismissQrLoginPreview()
                            }
                        }
                    }
                )
            }

            // 2. App Update Prompt Dialog (direct Android APK download + package installer OR browser fallback)
            val updateRelease = availableAppUpdate
            if (showAppUpdatePrompt && updateRelease != null) {
                val rawUrl = updateRelease.resolveDownloadUrl("android").orEmpty()
                val resolvedUrl = if (rawUrl.isNotBlank()) runtime.resolveDownloadUrl(rawUrl) else ""
                val canDirect = resolvedUrl.isNotBlank() &&
                    AndroidApkUpdater.supportsDirectApkDownload(resolvedUrl, updateRelease.fileName)
                AppUpdatePromptDialog(
                    release = updateRelease,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentBuildNumber = BuildConfig.BUILD_NUMBER,
                    downloadState = apkDownloadState,
                    canDirectDownload = canDirect,
                    onStartDirectDownload = {
                        if (resolvedUrl.isBlank()) {
                            Toast.makeText(this@MainActivity, "未配置安装包下载地址", Toast.LENGTH_SHORT).show()
                            return@AppUpdatePromptDialog
                        }
                        hostScope.launch {
                            apkDownloadState = ApkDownloadState.Downloading(0L, updateRelease.fileSize ?: -1L)
                            val discovery = serverState.activeDiscovery
                            val headers = if (discovery != null &&
                                resolvedUrl.startsWith(discovery.apiBaseUrl.trimEnd('/'), ignoreCase = true)
                            ) {
                                runCatching {
                                    runtime.api.authenticatedImageHeaders(
                                        discovery = discovery,
                                        workspace = workspaceState.workspaceContext
                                    )
                                }.getOrDefault(emptyMap())
                            } else {
                                emptyMap()
                            }
                            val result = AndroidApkUpdater.downloadApk(
                                context = this@MainActivity,
                                downloadUrl = resolvedUrl,
                                headers = headers,
                                suggestedFileName = updateRelease.fileName
                                    ?: "simplepoint-${updateRelease.latestVersion}-${updateRelease.latestBuildNumber ?: 0}.apk",
                                expectedSha256 = updateRelease.sha256
                            ) { downloaded, total ->
                                apkDownloadState = ApkDownloadState.Downloading(downloaded, total)
                            }
                            result.onSuccess { file ->
                                val canInstall = AndroidApkUpdater.canInstallPackages(this@MainActivity)
                                apkDownloadState = ApkDownloadState.ReadyToInstall(
                                    file = file,
                                    needsUnknownSourcePermission = !canInstall
                                )
                                if (canInstall) {
                                    suppressNextBackgroundLock()
                                    AndroidApkUpdater.launchPackageInstaller(this@MainActivity, file)
                                        .onFailure {
                                            apkDownloadState = ApkDownloadState.Failed("无法拉起系统安装器，请检查安装权限或改用浏览器下载")
                                        }
                                }
                            }.onFailure { ex ->
                                apkDownloadState = ApkDownloadState.Failed(
                                    runtime.formatError(ex, MobileErrorContext.DOWNLOAD)
                                )
                            }
                        }
                    },
                    onInstallDownloadedApk = {
                        val ready = apkDownloadState as? ApkDownloadState.ReadyToInstall ?: return@AppUpdatePromptDialog
                        val canInstall = AndroidApkUpdater.canInstallPackages(this@MainActivity)
                        if (!canInstall) {
                            apkDownloadState = ready.copy(needsUnknownSourcePermission = true)
                            suppressNextBackgroundLock()
                            AndroidApkUpdater.openUnknownSourcesSettings(this@MainActivity)
                        } else {
                            apkDownloadState = ready.copy(needsUnknownSourcePermission = false)
                            suppressNextBackgroundLock()
                            AndroidApkUpdater.launchPackageInstaller(this@MainActivity, ready.file)
                                .onFailure {
                                    apkDownloadState = ApkDownloadState.Failed("无法拉起系统安装器，请检查安装权限或改用浏览器下载")
                                }
                        }
                    },
                    onOpenInstallPermissionSettings = {
                        suppressNextBackgroundLock()
                        AndroidApkUpdater.openUnknownSourcesSettings(this@MainActivity)
                    },
                    onOpenInBrowser = {
                        if (resolvedUrl.isNotBlank()) {
                            suppressNextBackgroundLock()
                            AndroidApkUpdater.openInBrowser(this@MainActivity, resolvedUrl)
                                .onFailure {
                                    Toast.makeText(this@MainActivity, "未找到可用的浏览器，请稍后重试", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    onDismiss = {
                        apkDownloadState = ApkDownloadState.Idle
                        runtime.dismissAppUpdatePrompt()
                    }
                )
            }

            // 3. Mandatory 2FA Enforcement Blocking Modal (when system setting enforce_2fa is ON)
            if (accountSecurityState.twoFactorSetupRequired || accountSecurityState.twoFactorConfirmedRequiresRelogin) {
                MandatoryTwoFactorDialog(
                    challenge = accountSecurityState.twoFactorSetupChallenge,
                    busy = accountSecurityState.twoFactorSetupBusy,
                    confirmedRequiresRelogin = accountSecurityState.twoFactorConfirmedRequiresRelogin,
                    errorMessage = accountSecurityState.errorMessage,
                    onStartInlineSetup = {
                        hostScope.launch {
                            val discovery = serverState.activeDiscovery ?: return@launch
                            runtime.accountSecurity.startTwoFactorSetup(discovery)
                        }
                    },
                    onConfirmInlineCode = { otpCode ->
                        hostScope.launch {
                            val discovery = serverState.activeDiscovery ?: return@launch
                            runtime.accountSecurity.confirmTwoFactorSetup(discovery, otpCode).onSuccess {
                                runCatching { runtime.loadCurrentUserProfile(includeOrganization = false) }
                            }
                        }
                    },
                    onOpenAuthenticatorUri = bindings.onOpenAuthenticatorUri,
                    onRefreshStatus = {
                        hostScope.launch {
                            val discovery = serverState.activeDiscovery ?: return@launch
                            val profile = runtime.loadCurrentUserProfile(includeOrganization = false).getOrNull()
                            runtime.accountSecurity.loadTwoFactorStatus(
                                discovery = discovery,
                                knownTwoFactorEnabled = profile?.twoFactorEnabled
                            )
                        }
                    },
                    onLogout = {
                        runtime.accountSecurity.clearTwoFactorSetupState()
                        bindings.onLogout()
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runtime.appLock.onReturnedForeground(
            nowElapsedMs = SystemClock.elapsedRealtime(),
            isAuthenticated = runtime.auth.sessionState.value is AuthSessionState.Authenticated,
            lockEnabled = runtime.biometricLockEnabled.value,
            timeoutMinutes = runtime.biometricLockTimeoutMinutes.value
        )
    }

    override fun onStop() {
        super.onStop()
        runtime.appLock.onEnteredBackground(
            nowElapsedMs = SystemClock.elapsedRealtime(),
            isAuthenticated = runtime.auth.sessionState.value is AuthSessionState.Authenticated,
            lockEnabled = runtime.biometricLockEnabled.value,
            isConfigurationChange = isChangingConfigurations
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !isChangingConfigurations) {
            runtime.appLock.onActivityExited(
                hasSavedServer = runtime.serverProfiles.state.value.activeDiscovery != null,
                lockEnabled = runtime.biometricLockEnabled.value,
                isConfigurationChange = false
            )
        }
        networkCallback?.let { cb ->
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
    }

    private fun registerConnectivityObserver() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val activeCaps = cm.getNetworkCapabilities(cm.activeNetwork)
        val initialOnline = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        runtime.setNetworkOnline(initialOnline)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !runtime.isNetworkOnline.value
                runtime.setNetworkOnline(true)
                if (wasOffline) {
                    lifecycleScope.launch {
                        runtime.ensureActiveSessionFresh()
                        runtime.refreshActiveWorkspaceData()
                    }
                }
            }

            override fun onLost(network: Network) {
                val stillOnline = cm.getNetworkCapabilities(cm.activeNetwork)
                    ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                runtime.setNetworkOnline(stillOnline)
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    override fun onResume() {
        super.onResume()
        notificationPermissionGranted = AndroidNotificationManager.isNotificationPermissionGranted(this)
        lifecycleScope.launch {
            runtime.ensureActiveSessionFresh()
            if (runtime.auth.sessionState.value is AuthSessionState.Authenticated) {
                syncPushDeviceRegistration(showFeedback = false)
                val alerts = runCatching { runtime.reconcileNotificationsNow() }.getOrDefault(emptyList())
                alerts.forEach { alert ->
                    AndroidNotificationManager.postIncomingAlert(this@MainActivity, alert)
                }
            }
        }
    }

    private suspend fun syncPushDeviceRegistration(showFeedback: Boolean) {
        val granted = AndroidNotificationManager.isNotificationPermissionGranted(this)
        notificationPermissionGranted = granted
        val deviceId = runtime.mobileDeviceId()
        if (!granted) {
            runtime.personal.setDeviceRegistrationStatus(
                PushDeviceRegistrationStatus(
                    mode = PushRegistrationMode.PERMISSION_REQUIRED,
                    deviceId = deviceId,
                    detailMessage = "尚未开启系统通知权限，开启后将自动绑定推送通道"
                )
            )
            if (showFeedback) {
                Toast.makeText(this, "请先开启系统通知权限", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (runtime.auth.sessionState.value !is AuthSessionState.Authenticated) return
        val reqResult = pushRouter.buildRegistrationRequest(
            deviceId = deviceId,
            appVersion = BuildConfig.VERSION_NAME,
            locale = runtime.activeLocale.value
        )
        reqResult.onSuccess { req ->
            val reg = runtime.registerActivePushDevice(
                platform = req.platform,
                channel = req.pushChannel,
                pushToken = req.pushToken,
                osVersion = req.osVersion,
                locale = req.locale ?: runtime.activeLocale.value
            )
            if (showFeedback) {
                val msg = when {
                    reg.isSuccess -> "推送通道已注册（${req.pushChannel.name}）"
                    runtime.personal.state.value.deviceRegistrationStatus.mode == PushRegistrationMode.LOCAL_STREAM_ONLY ->
                        "应用内实时推送（SSE）已启用，等待服务端升级设备通道支持"
                    else -> runtime.formatError(reg.exceptionOrNull(), MobileErrorContext.GENERAL)
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }.onFailure { ex ->
            val friendly = runtime.formatError(ex, MobileErrorContext.GENERAL)
            runtime.personal.setDeviceRegistrationStatus(
                PushDeviceRegistrationStatus(
                    mode = PushRegistrationMode.FAILED,
                    deviceId = deviceId,
                    detailMessage = friendly
                )
            )
            if (showFeedback) {
                Toast.makeText(this, friendly, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data
        if (data != null && data.scheme == "simplepoint" && data.host == "oauth") {
            lifecycleScope.launch {
                val result = runtime.completeLogin(data.toString())
                if (result.isSuccess) {
                    onboardingError = null
                    showServerManager = false
                } else {
                    onboardingError = runtime.formatError(result.exceptionOrNull(), MobileErrorContext.LOGIN)
                }
            }
            return
        }

        if (data != null && data.scheme == "simplepoint" && data.host == "qr-login") {
            val action = MobileQrRouter.parse(data.toString())
            if (action is MobileQrAction.QrLogin) {
                lifecycleScope.launch {
                    val discovery = runtime.serverProfiles.state.value.activeDiscovery
                    if (discovery != null && runtime.auth.sessionState.value is AuthSessionState.Authenticated) {
                        runtime.accountSecurity.scanQrLogin(discovery, action.ticket)
                    } else {
                        Toast.makeText(this@MainActivity, "请先在手机端登录账号后再扫码确认", Toast.LENGTH_LONG).show()
                    }
                }
            }
            return
        }

        if (data != null && data.scheme == "simplepoint" && data.host == "connect") {
            val serverUrl = MobileQrRouter.extractServerUrl(data.toString())
            if (!serverUrl.isNullOrBlank()) {
                lifecycleScope.launch {
                    val result = runtime.connectServer(serverUrl)
                    if (result is ServerDiscoveryResult.Success) {
                        onboardingError = null
                        if (runtime.auth.sessionState.value !is AuthSessionState.Authenticated) {
                            showServerManager = true
                        }
                    } else if (result is ServerDiscoveryResult.Failure) {
                        onboardingError = result.message
                        showServerManager = true
                    }
                }
            }
            return
        }

        // Sanitized push notification tap extras (serverId + tenantId + routePath/notificationId, zero business body)
        val pushServerId = intent?.getStringExtra(EXTRA_PUSH_SERVER_ID)
        val pushRoute = intent?.getStringExtra(EXTRA_PUSH_ROUTE)
        val pushNotifId = intent?.getStringExtra(EXTRA_PUSH_NOTIFICATION_ID)
        val pushNotifKind = intent?.getStringExtra(EXTRA_PUSH_NOTIFICATION_KIND)
        if (!pushServerId.isNullOrBlank() && (!pushRoute.isNullOrBlank() || !pushNotifId.isNullOrBlank())) {
            val target = PushDeepLinkTarget(
                serverId = pushServerId,
                tenantId = intent.getStringExtra(EXTRA_PUSH_TENANT_ID),
                routePath = pushRoute,
                source = intent.getStringExtra(EXTRA_PUSH_SOURCE),
                notificationId = pushNotifId,
                notificationKind = pushNotifKind
            )
            lifecycleScope.launch { runtime.handlePushDeepLink(target) }
        }
    }

    private fun readUriBytes(uri: Uri): Triple<String, String, ByteArray?> {
        var name = "attachment.bin"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
            }
        }
        val mime = contentResolver.getType(uri) ?: "application/octet-stream"
        val bytes = runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        return Triple(name, mime, bytes)
    }

    /** Compresses captured camera photos cleanly and applies timestamp watermark when configured by `watermarkPolicy`. */
    private fun prepareCapturedPhotoBytes(file: File, watermarkPolicy: String?): ByteArray? = runCatching {
        val original = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching file.readBytes()
        val maxDim = 1920
        val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height).coerceAtLeast(1))
        val targetW = (original.width * scale).toInt().coerceAtLeast(1)
        val targetH = (original.height * scale).toInt().coerceAtLeast(1)
        val working = Bitmap.createScaledBitmap(original, targetW, targetH, true).copy(Bitmap.Config.ARGB_8888, true)
        if (!watermarkPolicy.isNullOrBlank() && !watermarkPolicy.equals("NONE", ignoreCase = true)) {
            val canvas = Canvas(working)
            val stamp = "SimplePoint · ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}"
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.WHITE
                textSize = (working.width * 0.028f).coerceIn(24f, 44f)
            }
            val bgPaint = Paint().apply {
                color = AndroidColor.argb(145, 0, 0, 0)
            }
            val textWidth = textPaint.measureText(stamp)
            val pad = 16f
            val left = (working.width - textWidth - pad * 2).coerceAtLeast(12f)
            val top = (working.height - textPaint.textSize - pad * 2).coerceAtLeast(12f)
            canvas.drawRect(left, top, working.width - 12f, working.height - 12f, bgPaint)
            canvas.drawText(stamp, left + pad, working.height - 12f - pad * 0.7f, textPaint)
        }
        val out = ByteArrayOutputStream()
        working.compress(Bitmap.CompressFormat.JPEG, 86, out)
        if (working !== original) working.recycle()
        original.recycle()
        out.toByteArray()
    }.getOrNull()

    /** Scales gallery/camera avatar bytes down to <= 1024px JPEG so high-res phone photos always fit < 5 MB. */
    private fun compressAvatarBytes(rawBytes: ByteArray): ByteArray? = runCatching {
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: return@runCatching rawBytes.takeIf { it.size <= 5 * 1024 * 1024 }
        val maxDim = 1024
        val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(decoded, targetW, targetH, true) else decoded
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        out.toByteArray()
    }.getOrNull()

    private fun openDownloadedAttachment(item: FormAttachmentItem, bytes: ByteArray) {
        runCatching {
            val dir = File(cacheDir, "attachments").apply { mkdirs() }
            val safeName = item.name.replace(Regex("[^A-Za-z0-9._\\-\\u4e00-\\u9fa5]"), "_").ifBlank { "file.bin" }
            val outFile = File(dir, "${item.id}_$safeName")
            outFile.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", outFile)
            val ext = safeName.substringAfterLast('.', "").lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            suppressNextBackgroundLock()
            startActivity(Intent.createChooser(viewIntent, item.name))
        }.onFailure {
            Toast.makeText(this, "已下载，但系统未找到可打开此文件的应用", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_PUSH_SERVER_ID = "sp_push_server_id"
        const val EXTRA_PUSH_TENANT_ID = "sp_push_tenant_id"
        const val EXTRA_PUSH_ROUTE = "sp_push_route"
        const val EXTRA_PUSH_SOURCE = "sp_push_source"
        const val EXTRA_PUSH_NOTIFICATION_ID = "sp_push_notification_id"
        const val EXTRA_PUSH_NOTIFICATION_KIND = "sp_push_notification_kind"

        private fun formatAndroidDeviceName(): String {
            val manufacturer = Build.MANUFACTURER.orEmpty().trim()
            val model = Build.MODEL.orEmpty().trim()
            return when {
                model.isEmpty() -> manufacturer.ifEmpty { "Android Device" }
                manufacturer.isEmpty() -> model
                model.startsWith(manufacturer, ignoreCase = true) -> model
                else -> "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
            }
        }
    }
}
