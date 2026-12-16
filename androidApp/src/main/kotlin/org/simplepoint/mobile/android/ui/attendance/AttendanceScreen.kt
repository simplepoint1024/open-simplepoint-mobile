package org.simplepoint.mobile.android.ui.attendance

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointMetricTile
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.attendance.AttendanceStore
import org.simplepoint.mobile.feature.attendance.AttendanceUiState
import org.simplepoint.mobile.feature.attendance.PunchRecordView
import org.simplepoint.mobile.feature.attendance.PunchResultStatus
import org.simplepoint.mobile.feature.attendance.PunchType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Native Jetpack Compose Attendance check-in screen powered by server-authoritative time,
 * lifecycle-aware automatic GPS/Wi-Fi preflight refresh, anti-mock rejection, field-work
 * declaration, and monthly stats.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    state: AttendanceUiState,
    calibratedNowProvider: () -> Long,
    checkLocationPermission: () -> Boolean = { false },
    onBack: () -> Unit,
    onRefreshAll: (silent: Boolean) -> Unit,
    onAutoRefreshLocation: () -> Unit = {},
    onRequestLocationFix: () -> Unit,
    onSubmitPunch: (
        punchType: PunchType,
        fieldWork: Boolean,
        fieldWorkReason: String?,
        photoAttachmentId: String?
    ) -> Unit,
    onLoadMonthly: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val today = state.today
    val group = today?.group
    val latestState by rememberUpdatedState(state)
    val latestRefreshAll by rememberUpdatedState(onRefreshAll)
    val latestAutoRefreshLocation by rememberUpdatedState(onAutoRefreshLocation)
    val latestCheckPermission by rememberUpdatedState(checkLocationPermission)

    var locationPermissionGranted by remember { mutableStateOf(checkLocationPermission()) }

    // Live server-calibrated clock ticker + relative freshness ticker (never trusts local phone wall clock)
    var nowEpochMs by remember { mutableLongStateOf(calibratedNowProvider()) }
    var deviceNowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.serverClockOffsetMs) {
        while (true) {
            nowEpochMs = calibratedNowProvider()
            deviceNowEpochMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    // Re-check permission & immediately refresh today's punch + location when returning to foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = latestCheckPermission()
                locationPermissionGranted = granted
                latestRefreshAll(latestState.today != null)
                if (granted && !latestState.locating && !latestState.submitting) {
                    latestAutoRefreshLocation()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Also update local permission flag as soon as an evidence fix arrives (e.g. immediately after grant)
    LaunchedEffect(state.latestFix, state.latestWifi, state.locating) {
        val granted = latestCheckPermission()
        if (granted != locationPermissionGranted) {
            locationPermissionGranted = granted
        }
    }

    // Smart foreground-only adaptive auto-refresh loop (pauses completely when backgrounded)
    LaunchedEffect(lifecycleOwner, locationPermissionGranted) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var elapsedSinceTodaySyncMs = 0L
            // Immediate kick-off on entry once permission is available
            if (locationPermissionGranted && !latestState.locating && !latestState.submitting) {
                latestAutoRefreshLocation()
            }
            while (true) {
                val intervalMs = AttendanceStore.recommendedAutoRefreshIntervalMs(latestState)
                delay(intervalMs)
                elapsedSinceTodaySyncMs += intervalMs
                val current = latestState
                if (current.submitting) continue
                val currentlyGranted = latestCheckPermission()
                locationPermissionGranted = currentlyGranted
                if (currentlyGranted && !current.locating) {
                    latestAutoRefreshLocation()
                }
                if (elapsedSinceTodaySyncMs >= 60_000L) {
                    elapsedSinceTodaySyncMs = 0L
                    latestRefreshAll(true)
                }
            }
        }
    }

    val suggestedType = if (today?.checkIn == null) PunchType.CHECK_IN else PunchType.CHECK_OUT
    var selectedType by remember(today?.checkIn?.id) { mutableStateOf(suggestedType) }
    var showPrivacyRationale by remember { mutableStateOf(false) }
    var showFieldWorkDialog by remember { mutableStateOf(false) }
    var fieldWorkReason by remember { mutableStateOf("") }
    var fieldWorkPhotoRef by remember { mutableStateOf("") }

    val zoneId = remember(state.timeZone) {
        runCatching { ZoneId.of(state.timeZone) }.getOrDefault(ZoneId.of("Asia/Shanghai"))
    }
    val clockText = remember(nowEpochMs, zoneId) {
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault())
            .withZone(zoneId)
            .format(Instant.ofEpochMilli(nowEpochMs))
    }

    // Animated live pulse dot when auto-refresh is active
    val pulseTransition = rememberInfiniteTransition(label = "attendanceLivePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val freshnessText = remember(state.locating, state.lastEvidenceUpdatedAtEpochMs, deviceNowEpochMs, locationPermissionGranted, tr) {
        when {
            !locationPermissionGranted -> tr.attendancePermissionRequiredHint
            state.locating -> tr.attendanceAutoLocatingHint
            state.lastEvidenceUpdatedAtEpochMs != null -> {
                val elapsedSec = ((deviceNowEpochMs - state.lastEvidenceUpdatedAtEpochMs!!) / 1000L).coerceAtLeast(0L)
                val ago = if (elapsedSec < 5L) {
                    tr.attendanceJustUpdated
                } else {
                    String.format(tr.attendanceUpdatedSecondsAgoFormat, elapsedSec)
                }
                "${tr.attendanceAutoRefreshActive} · $ago"
            }
            else -> tr.attendanceAutoLocatingHint
        }
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            TopAppBar(
                title = { Text(tr.attendanceTitle, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            onRefreshAll(false)
                            if (locationPermissionGranted) {
                                onAutoRefreshLocation()
                            } else {
                                showPrivacyRationale = true
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = tr.refresh)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = sp.surfaceColor,
                    titleContentColor = sp.onSurfaceColor
                )
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.loading && !state.submitting,
            onRefresh = {
                onRefreshAll(false)
                if (locationPermissionGranted) {
                    onAutoRefreshLocation()
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(sp.workspaceColor)
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.loading || state.submitting) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = sp.primaryColor
                    )
                }
            }

            state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                item { SimplePointErrorBanner(message = err) }
            }

            // 1. Shift & Authoritative Server Clock Card
            item {
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group?.name ?: tr.attendanceSyncingGroup,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (group != null) {
                                    String.format(tr.attendanceShiftFormat, group.shiftStartTime, group.shiftEndTime, group.graceMinutes)
                                } else {
                                    tr.attendanceSyncingShift
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        SimplePointStatusBadge(
                            label = today?.workDate ?: tr.attendanceTodayFallback,
                            tone = SemanticStatusTone.PRIMARY
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Punch Type Selector
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedType == PunchType.CHECK_IN,
                            onClick = { selectedType = PunchType.CHECK_IN },
                            label = { Text(tr.attendanceCheckInLabel) }
                        )
                        FilterChip(
                            selected = selectedType == PunchType.CHECK_OUT,
                            onClick = { selectedType = PunchType.CHECK_OUT },
                            label = { Text(tr.attendanceCheckOutLabel) }
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Central Server-Calibrated Check-in Action
                    val preflight = state.preflight
                    val canNormalPunch = !preflight.mockBlocked && !preflight.requiresFieldWork
                    val canFieldWorkPunch = !preflight.mockBlocked &&
                        preflight.requiresFieldWork &&
                        (group?.allowFieldWork ?: true)
                    val buttonColor = when {
                        preflight.mockBlocked -> Color(sp.colors.error)
                        canFieldWorkPunch -> Color(sp.colors.tones.getValue(SemanticStatusTone.WARNING).foreground)
                        else -> sp.primaryColor
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = {
                                if (state.latestFix == null && preflight.matchedWifiSsid == null) {
                                    if (locationPermissionGranted) {
                                        onRequestLocationFix()
                                    } else {
                                        showPrivacyRationale = true
                                    }
                                } else if (preflight.requiresFieldWork) {
                                    showFieldWorkDialog = true
                                } else {
                                    onSubmitPunch(selectedType, false, null, null)
                                }
                            },
                            enabled = !state.submitting && !preflight.mockBlocked && (canNormalPunch || canFieldWorkPunch || state.latestFix == null),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                            modifier = Modifier
                                .size(152.dp)
                                .clip(CircleShape)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = when {
                                        state.submitting -> tr.formSubmittingLabel
                                        preflight.mockBlocked -> tr.attendanceMockDisabled
                                        state.latestFix == null && preflight.matchedWifiSsid == null -> {
                                            if (state.locating) tr.attendanceLocatingButton else tr.attendanceLocateAndPunch
                                        }
                                        preflight.requiresFieldWork -> tr.attendanceFieldWorkPunch
                                        selectedType == PunchType.CHECK_IN -> tr.attendanceCheckInLabel
                                        else -> tr.attendanceCheckOutLabel
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = sp.onPrimaryColor
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = clockText,
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.onPrimaryColor
                                )
                                Text(
                                    text = tr.attendanceServerClockTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onPrimaryColor.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Preflight GPS / Wi-Fi Auto-Refresh Readiness Bar
                    val preflightTone = when {
                        preflight.mockBlocked -> SemanticStatusTone.DANGER
                        preflight.insideOfficeRange -> SemanticStatusTone.SUCCESS
                        preflight.requiresFieldWork -> SemanticStatusTone.WARNING
                        else -> SemanticStatusTone.INFO
                    }
                    val dotColor = when {
                        preflight.mockBlocked -> Color(sp.colors.error)
                        preflight.insideOfficeRange -> Color(0xFF0F9D58)
                        preflight.requiresFieldWork -> Color(0xFFFAAD14)
                        else -> sp.primaryColor
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SimplePointStatusBadge(
                                    label = when {
                                        preflight.mockBlocked -> tr.attendanceMockBlockedBadge
                                        preflight.matchedWifiSsid != null -> tr.attendanceWifiVerifiedBadge
                                        preflight.insideOfficeRange -> tr.attendanceInGeofenceBadge
                                        preflight.requiresFieldWork -> tr.attendanceOutOfRangeBadge
                                        else -> tr.attendancePendingLocationBadge
                                    },
                                    tone = preflightTone
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .alpha(if (locationPermissionGranted) pulseAlpha else 0.45f)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = freshnessText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = preflight.statusSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        if (!locationPermissionGranted) {
                            OutlinedButton(
                                onClick = { showPrivacyRationale = true },
                                enabled = !state.locating,
                                shape = sp.buttonShape
                            ) {
                                Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(tr.attendanceGrantLocationAction)
                            }
                        } else {
                            IconButton(
                                onClick = onAutoRefreshLocation,
                                enabled = !state.locating
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MyLocation,
                                    contentDescription = tr.attendanceRefreshLocationButton,
                                    tint = if (state.locating) sp.onSurfaceVariantColor.copy(alpha = 0.5f) else sp.primaryColor
                                )
                            }
                        }
                    }

                    // Sensor Evidence Details (Explicit CRS + Accuracy + Wi-Fi Hash Notice)
                    state.latestFix?.let { fix ->
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.GpsFixed,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.5f, %.5f · %s · 精度 ±%.0fm",
                                    fix.latitude,
                                    fix.longitude,
                                    fix.coordinateSystem.name,
                                    fix.accuracyMeters
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                    state.latestWifi?.ssid?.let { ssid ->
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Wifi,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "当前 Wi-Fi：$ssid（BSSID 仅本机 SHA-256 脱敏上传）",
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }

            // 2. Today's Punch Timeline
            item {
                SimplePointSectionHeader(title = tr.attendanceTodayRecordsTitle)
            }
            val todayPunches = today?.punches.orEmpty()
            if (todayPunches.isEmpty()) {
                item {
                    SimplePointEmptyState(
                        title = tr.attendanceTodayEmptyTitle,
                        subtitle = tr.attendanceTodayEmptySubtitle,
                        icon = Icons.Outlined.Schedule
                    )
                }
            } else {
                items(todayPunches, key = { it.id }) { record ->
                    PunchRecordCard(record = record)
                }
            }

            // 3. Monthly Attendance Summary
            item {
                SimplePointSectionHeader(
                    title = tr.attendanceMonthlyTitle,
                    trailing = {
                        TextButton(onClick = onLoadMonthly) {
                            Text(if (state.monthly == null) tr.attendanceLoadMonthly else tr.attendanceRefreshMonthly)
                        }
                    }
                )
            }
            state.monthly?.let { summary ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SimplePointMetricTile(
                            label = "${tr.attendanceDaysLabel} (${summary.yearMonth})",
                            value = summary.punchedDays.toString(),
                            tone = SemanticStatusTone.PRIMARY,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        SimplePointMetricTile(
                            label = tr.attendanceNormalLabel,
                            value = summary.normalCount.toString(),
                            tone = SemanticStatusTone.SUCCESS,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SimplePointMetricTile(
                            label = tr.attendanceLateEarlyLabel,
                            value = "${summary.lateCount} / ${summary.earlyLeaveCount}",
                            tone = if (summary.lateCount + summary.earlyLeaveCount > 0) {
                                SemanticStatusTone.WARNING
                            } else {
                                SemanticStatusTone.DEFAULT
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        SimplePointMetricTile(
                            label = tr.attendanceFieldWorkLabel,
                            value = summary.fieldWorkCount.toString(),
                            tone = SemanticStatusTone.INFO,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
        }
    }

    // Privacy Compliance Disclosure Dialog (strictly before requesting location permission)
    if (showPrivacyRationale) {
        AlertDialog(
            onDismissRequest = { showPrivacyRationale = false },
            title = { Text(tr.attendancePrivacyTitle) },
            text = { Text(tr.attendancePrivacyBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showPrivacyRationale = false
                        onRequestLocationFix()
                    },
                    shape = sp.buttonShape
                ) {
                    Text(tr.attendancePrivacyContinue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivacyRationale = false }) {
                    Text(tr.cancel)
                }
            }
        )
    }

    // Field-Work Check-In Dialog
    if (showFieldWorkDialog) {
        val requiresPhoto = group?.requireFieldWorkPhoto == true
        AlertDialog(
            onDismissRequest = { showFieldWorkDialog = false },
            title = { Text(tr.attendanceFieldWorkDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = state.preflight.statusSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                    OutlinedTextField(
                        value = fieldWorkReason,
                        onValueChange = { fieldWorkReason = it },
                        label = { Text(tr.attendanceFieldWorkReasonLabel) },
                        placeholder = { Text(tr.attendanceFieldWorkReasonPlaceholder) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.inputShape
                    )
                    if (requiresPhoto) {
                        OutlinedTextField(
                            value = fieldWorkPhotoRef,
                            onValueChange = { fieldWorkPhotoRef = it },
                            label = { Text(tr.attendanceFieldWorkPhotoLabel) },
                            placeholder = { Text(tr.attendanceFieldWorkPhotoPlaceholder) },
                            leadingIcon = { Icon(Icons.Outlined.CameraAlt, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.inputShape
                        )
                        SimplePointStatusBadge(
                            label = tr.attendanceFieldWorkPhotoBadge,
                            tone = SemanticStatusTone.INFO
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFieldWorkDialog = false
                        onSubmitPunch(
                            selectedType,
                            true,
                            fieldWorkReason.trim(),
                            fieldWorkPhotoRef.trim().takeIf { it.isNotEmpty() }
                        )
                    },
                    enabled = fieldWorkReason.isNotBlank() && (!requiresPhoto || fieldWorkPhotoRef.isNotBlank()),
                    shape = sp.buttonShape
                ) {
                    Text(tr.attendanceFieldWorkSubmit)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFieldWorkDialog = false }) {
                    Text(tr.cancel)
                }
            }
        )
    }
}

@Composable
private fun PunchRecordCard(record: PunchRecordView) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val statusLabel = tr.attendanceStatusLabel(record.status)
    val tone = when (record.status) {
        PunchResultStatus.NORMAL -> SemanticStatusTone.SUCCESS
        PunchResultStatus.LATE -> SemanticStatusTone.WARNING
        PunchResultStatus.EARLY_LEAVE -> SemanticStatusTone.WARNING
        PunchResultStatus.OUTSIDE_FIELD -> SemanticStatusTone.INFO
        PunchResultStatus.SUSPECTED_MOCK -> SemanticStatusTone.DANGER
    }
    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (record.punchType == PunchType.CHECK_IN) tr.attendanceCheckInLabel else tr.attendanceCheckOutLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            SimplePointStatusBadge(label = statusLabel, tone = tone)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${tr.attendanceServerTimePrefix}${TemporalFormatter.formatInstant(record.punchedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceColor
        )
        val siteSummary = buildList {
            record.matchedWifiSsid?.takeIf { it.isNotBlank() }?.let { add("Wi-Fi：$it") }
            record.matchedSiteName?.takeIf { it.isNotBlank() }?.let { add(it) }
            record.distanceMeters?.let { add("${it}m") }
            record.address?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" · ")
        if (siteSummary.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = siteSummary,
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor
            )
        }
        record.fieldWorkReason?.takeIf { it.isNotBlank() }?.let { reason ->
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${tr.attendanceFieldWorkReasonPrefix}$reason",
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor
            )
        }
    }
}
