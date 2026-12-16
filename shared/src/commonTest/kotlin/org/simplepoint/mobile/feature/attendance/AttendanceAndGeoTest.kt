package org.simplepoint.mobile.feature.attendance

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.location.CoordinateSystem
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.location.LocationFix
import org.simplepoint.mobile.core.location.LocationSource
import org.simplepoint.mobile.core.location.WifiEvidence
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import org.simplepoint.mobile.form.ApplicationFormRuntimeDocument
import org.simplepoint.mobile.form.ApplicationFormRuntimeFieldDefinition
import org.simplepoint.mobile.form.FormComponentDefinition
import org.simplepoint.mobile.form.FormFieldType
import org.simplepoint.mobile.form.FormSceneDefinition
import org.simplepoint.mobile.form.FormValidationEngine
import org.simplepoint.mobile.form.FormValue
import org.simplepoint.mobile.form.FormValueKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AttendanceAndGeoTest {

    @Test
    fun wgs84AndGcj02RoundTripAndCrossCrsDistanceStayAccurate() {
        val wgsLat = 39.99155
        val wgsLng = 116.47482
        val gcj = GeoCoordinateMath.wgs84ToGcj02(wgsLat, wgsLng)
        // Inside China GCJ-02 shift should be non-trivial (~300m-700m)
        val rawShift = GeoCoordinateMath.distanceMeters(
            wgsLat, wgsLng, CoordinateSystem.WGS84,
            gcj.latitude, gcj.longitude, CoordinateSystem.WGS84
        )
        assertTrue(rawShift > 100.0 && rawShift < 1000.0, "Expected realistic GCJ-02 offset, got $rawShift")

        // Cross-CRS distance between the exact same physical point must be ~0m
        val samePointCrossCrs = GeoCoordinateMath.distanceMeters(
            wgsLat, wgsLng, CoordinateSystem.WGS84,
            gcj.latitude, gcj.longitude, CoordinateSystem.GCJ02
        )
        assertTrue(samePointCrossCrs < 0.01, "Cross-CRS same point should be ~0m, got $samePointCrossCrs")

        // Inverse transform round-trip error must stay below 2 meters
        val back = GeoCoordinateMath.gcj02ToWgs84(gcj.latitude, gcj.longitude)
        val err = GeoCoordinateMath.distanceMeters(
            wgsLat, wgsLng, CoordinateSystem.WGS84,
            back.latitude, back.longitude, CoordinateSystem.WGS84
        )
        assertTrue(err < 2.0, "Round-trip error should be < 2m, got $err")

        // Outside Mainland China passes through untouched
        val sf = GeoCoordinateMath.wgs84ToGcj02(37.7749, -122.4194)
        assertEquals(37.7749, sf.latitude)
        assertEquals(-122.4194, sf.longitude)
    }

    @Test
    fun hashBssidNormalizesSeparatorsAndCaseAndMatchesServerSha256() {
        val hashUpper = GeoCoordinateMath.hashBssid("AA-BB-CC-DD-EE-FF")
        val hashLower = GeoCoordinateMath.hashBssid("aa:bb:cc:dd:ee:ff")
        assertEquals(hashLower, hashUpper)
        assertEquals(64, hashLower.length)
        assertEquals("", GeoCoordinateMath.hashBssid("   "))
    }

    @Test
    fun preflightEvaluatesIndependentSiteRadiiWifiMatchAndMockHardBlock() {
        val wifiHash = GeoCoordinateMath.hashBssid("11:22:33:44:55:66")
        val group = AttendanceGroupView(
            id = "grp-1",
            name = "北京总部",
            rejectMockLocation = true,
            geofences = listOf(
                // Closer site with tighter 100m radius
                GeofenceSite("s-tight", "小会议室", 39.9942, 116.4810, 100, CoordinateSystem.GCJ02),
                // Slightly farther site with larger 300m radius that actually covers the user!
                GeofenceSite("s-campus", "主园区", 39.9910, 116.4810, 300, CoordinateSystem.GCJ02)
            ),
            wifiWhitelist = listOf(WifiWhitelistEntry("CorpWiFi", wifiHash))
        )

        // Point is ~145m from s-tight (>100m) and ~210m from s-campus (<=300m) -> MUST match s-campus!
        val fixInsideCampus = LocationFix(
            latitude = 39.9929,
            longitude = 116.4810,
            accuracyMeters = 12f,
            coordinateSystem = CoordinateSystem.GCJ02,
            capturedAtEpochMs = 1_700_000_000_000L
        )
        val resCampus = AttendancePreflightEvaluator.evaluate(group, fixInsideCampus, null)
        assertTrue(resCampus.insideOfficeRange)
        assertEquals("主园区", resCampus.matchedSiteName)
        assertFalse(resCampus.mockBlocked)

        // Wi-Fi match allows punch even without GPS fix
        val resWifi = AttendancePreflightEvaluator.evaluate(group, null, WifiEvidence(wifiHash, "CorpWiFi"))
        assertTrue(resWifi.insideOfficeRange)
        assertEquals("CorpWiFi", resWifi.matchedWifiSsid)

        // Mock location is strictly blocked when rejectMockLocation=true
        val mockFix = fixInsideCampus.copy(isMockDetected = true)
        val resMock = AttendancePreflightEvaluator.evaluate(group, mockFix, null)
        assertFalse(resMock.insideOfficeRange)
        assertTrue(resMock.mockBlocked)
    }

    @Test
    fun fieldLocationPayloadCodecAndValidationEnforceMockAndAccuracyPolicies() {
        val fix = LocationFix(
            latitude = 39.9929,
            longitude = 116.4810,
            accuracyMeters = 180f,
            coordinateSystem = CoordinateSystem.GCJ02,
            address = "北京市朝阳区",
            poiName = "望京",
            source = LocationSource.GPS,
            isMockDetected = true,
            capturedAtEpochMs = 1_700_000_000_000L
        )
        val jsonObj = GeoCoordinateMath.toFieldLocationJson(fix)
        val parsed = GeoCoordinateMath.parseFieldLocationJson(jsonObj)
        assertEquals(fix, parsed)

        val doc = ApplicationFormRuntimeDocument(
            fields = listOf(
                ApplicationFormRuntimeFieldDefinition(
                    fieldId = "checkin_loc",
                    label = "签到位置",
                    type = FormFieldType.JSON,
                    submitRequired = true
                )
            ),
            scenes = listOf(
                FormSceneDefinition(
                    sceneId = "main",
                    root = FormComponentDefinition(
                        componentId = "loc-1",
                        componentType = "field.location",
                        fieldId = "checkin_loc",
                        properties = mapOf(
                            "rejectMockLocation" to FormValue(FormValueKind.BOOLEAN, "true"),
                            "requireAccuracyMeters" to FormValue(FormValueKind.INTEGER, "100")
                        )
                    )
                )
            )
        )
        val issues = FormValidationEngine.validateRecord(doc, mapOf("checkin_loc" to jsonObj))
        assertEquals(2, issues.size)
        assertTrue(issues.any { it.message.contains("模拟定位") })
        assertTrue(issues.any { it.message.contains("定位精度") })
    }

    @Test
    fun attendanceStoreCalibratesServerClockSubmitsIdempotentPunchAndTranslatesErrors() = runTest {
        val fixedDeviceClock = object : Clock {
            // Device clock intentionally 5 minutes behind server to verify server-clock calibration!
            override fun now(): Instant = Instant.parse("2026-04-20T00:50:00Z")
        }
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "at-attendance",
                refreshToken = "rt-attendance",
                idToken = null,
                expiresAtEpochMs = Instant.parse("2026-04-20T02:00:00Z").toEpochMilliseconds()
            )
        )

        var lastPunchHeadersTenant: String? = null
        var lastPunchHeadersContext: String? = null
        var rejectNextPunch = false

        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-tenant-1\"", HttpStatusCode.OK, jsonHeaders)
                path == "/common/attendance/today" ->
                    respond(
                        """
                        {
                          "workDate": "2026-04-20",
                          "serverNow": "2026-04-20T00:55:00Z",
                          "group": {
                            "id": "grp-hq",
                            "name": "北京总部",
                            "timeZone": "Asia/Shanghai",
                            "shiftStartTime": "09:00",
                            "shiftEndTime": "18:00",
                            "graceMinutes": 5,
                            "allowFieldWork": true,
                            "requireFieldWorkPhoto": true,
                            "rejectMockLocation": true,
                            "geofences": [
                              {
                                "siteId": "site-1",
                                "name": "望京中心",
                                "latitude": 39.9929,
                                "longitude": 116.481,
                                "radiusMeters": 200,
                                "coordinateSystem": "GCJ02"
                              }
                            ],
                            "wifiWhitelist": []
                          },
                          "checkIn": null,
                          "checkOut": null,
                          "punches": []
                        }
                        """.trimIndent(),
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/common/attendance/punch" -> {
                    lastPunchHeadersTenant = request.headers["X-Tenant-Id"]
                    lastPunchHeadersContext = request.headers["X-Context-Id"]
                    if (rejectNextPunch) {
                        respond(
                            """
                            {
                              "code": "ATTENDANCE_MOCK_LOCATION_REJECTED",
                              "messageKey": "attendance.error.mockLocationRejected",
                              "message": "raw fallback"
                            }
                            """.trimIndent(),
                            HttpStatusCode.UnprocessableEntity,
                            jsonHeaders
                        )
                    } else {
                        respond(
                            """
                            {
                              "id": "punch-101",
                              "workDate": "2026-04-20",
                              "punchType": "CHECK_IN",
                              "status": "NORMAL",
                              "punchedAt": "2026-04-20T00:55:02Z",
                              "latitude": 39.9929,
                              "longitude": 116.481,
                              "accuracyMeters": 10.0,
                              "coordinateSystem": "GCJ02",
                              "distanceMeters": 0.0,
                              "matchedSiteName": "望京中心",
                              "fieldWork": false
                            }
                            """.trimIndent(),
                            HttpStatusCode.OK,
                            jsonHeaders
                        )
                    }
                }
                path == "/common/attendance/monthly" ->
                    respond(
                        """
                        {
                          "yearMonth": "2026-04",
                          "punchedDays": 12,
                          "normalCount": 22,
                          "lateCount": 1,
                          "earlyLeaveCount": 0,
                          "fieldWorkCount": 1,
                          "punches": []
                        }
                        """.trimIndent(),
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val runtime = SimplePointMobileRuntime(
            httpClient = HttpClient(engine),
            tokenStore = tokenStore,
            clock = fixedDeviceClock
        )
        runtime.auth.restoreSession(discovery.serverId)
        val workspace = TenantWorkspaceContext(
            serverId = discovery.serverId,
            userId = "u-1",
            scopeType = WorkspaceScopeType.TENANT,
            tenantId = "t-bj"
        )

        val todayRes = runtime.attendance.loadToday(discovery, workspace)
        assertTrue(todayRes.isSuccess)
        // Server is 5 minutes (300_000ms) ahead of tampered device clock
        assertEquals(300_000L, runtime.attendance.state.value.serverClockOffsetMs)
        assertEquals(
            Instant.parse("2026-04-20T00:55:00Z").toEpochMilliseconds(),
            runtime.attendance.calibratedNowEpochMs()
        )

        val fix = LocationFix(
            latitude = 39.9929,
            longitude = 116.481,
            accuracyMeters = 10f,
            coordinateSystem = CoordinateSystem.GCJ02,
            capturedAtEpochMs = fixedDeviceClock.now().toEpochMilliseconds()
        )
        runtime.attendance.updateLiveEvidence(fix, null)
        assertTrue(runtime.attendance.state.value.preflight.insideOfficeRange)

        val punchRes = runtime.attendance.submitPunch(discovery, workspace, PunchType.CHECK_IN)
        assertTrue(punchRes.isSuccess)
        assertEquals("punch-101", punchRes.getOrThrow().id)
        assertEquals("t-bj", lastPunchHeadersTenant)
        assertEquals("ctx-tenant-1", lastPunchHeadersContext)

        val monthlyRes = runtime.attendance.loadMonthly(discovery, workspace, "2026-04")
        assertTrue(monthlyRes.isSuccess)
        assertEquals(12, runtime.attendance.state.value.monthly?.punchedDays)

        rejectNextPunch = true
        val rejected = runtime.attendance.submitPunch(discovery, workspace, PunchType.CHECK_OUT)
        assertTrue(rejected.isFailure)
        assertNotNull(runtime.attendance.state.value.errorMessage)
        assertTrue(runtime.attendance.state.value.errorMessage!!.contains("模拟定位"))

        // Tenant switch clears all scoped attendance state immediately
        runtime.attendance.clearForScopeChange()
        assertNull(runtime.attendance.state.value.today)
        assertEquals(0L, runtime.attendance.state.value.serverClockOffsetMs)
    }

    @Test
    fun adaptiveAutoRefreshIntervalAndSilentEvidencePreservationWork() {
        val outsideState = AttendanceUiState(
            preflight = AttendancePreflightResult(insideOfficeRange = false)
        )
        assertEquals(
            AttendanceStore.FAST_AUTO_REFRESH_INTERVAL_MS,
            AttendanceStore.recommendedAutoRefreshIntervalMs(outsideState)
        )

        val insideState = AttendanceUiState(
            preflight = AttendancePreflightResult(insideOfficeRange = true)
        )
        assertEquals(
            AttendanceStore.STEADY_AUTO_REFRESH_INTERVAL_MS,
            AttendanceStore.recommendedAutoRefreshIntervalMs(insideState)
        )

        val completedPunch = PunchRecordView(
            id = "p-1",
            workDate = "2026-04-20",
            punchType = PunchType.CHECK_IN,
            status = PunchResultStatus.NORMAL,
            punchedAt = "2026-04-20T01:00:00Z"
        )
        val doneState = AttendanceUiState(
            today = TodayAttendanceView(
                workDate = "2026-04-20",
                serverNow = "2026-04-20T10:00:00Z",
                group = AttendanceGroupView(id = "g1", name = "HQ"),
                checkIn = completedPunch,
                checkOut = completedPunch.copy(id = "p-2", punchType = PunchType.CHECK_OUT)
            ),
            preflight = AttendancePreflightResult(insideOfficeRange = true)
        )
        assertEquals(
            AttendanceStore.COMPLETED_AUTO_REFRESH_INTERVAL_MS,
            AttendanceStore.recommendedAutoRefreshIntervalMs(doneState)
        )

        // Silent background null-fix must preserve previous valid fix and timestamp
        val fixedClock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-04-20T01:05:00Z")
        }
        val engine = MockEngine { respond("{}", HttpStatusCode.OK) }
        val tokenStore = InMemorySecureTokenStore()
        val auth = org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator(HttpClient(engine), tokenStore, fixedClock)
        val store = AttendanceStore(org.simplepoint.mobile.core.network.SimplePointHttpClient(HttpClient(engine), auth), fixedClock)
        val initialFix = LocationFix(
            latitude = 39.9929,
            longitude = 116.481,
            accuracyMeters = 12f,
            coordinateSystem = CoordinateSystem.GCJ02,
            capturedAtEpochMs = fixedClock.now().toEpochMilliseconds()
        )
        store.updateLiveEvidence(initialFix, null, preservePreviousFixOnNull = false)
        assertEquals(initialFix, store.state.value.latestFix)
        assertNotNull(store.state.value.lastEvidenceUpdatedAtEpochMs)

        store.updateLiveEvidence(null, null, preservePreviousFixOnNull = true)
        assertEquals(initialFix, store.state.value.latestFix)
    }

    private fun sampleDiscovery(): MobileDiscoveryDocument = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "sp-test",
        serverName = "Test",
        deploymentMode = "standalone",
        apiBaseUrl = "https://sp.example.test",
        oauth = MobileOAuthMetadata(
            issuer = "https://sp.example.test",
            authorizationEndpoint = "https://sp.example.test/oauth2/authorize",
            tokenEndpoint = "https://sp.example.test/oauth2/token",
            revocationEndpoint = "https://sp.example.test/oauth2/revoke",
            userInfoEndpoint = "https://sp.example.test/userinfo",
            jwksUri = "https://sp.example.test/oauth2/jwks",
            clientId = "simplepoint-mobile",
            redirectUri = "simplepoint://oauth/callback",
            postLogoutRedirectUri = "simplepoint://oauth/logout",
            scopes = listOf("openid"),
            pkceRequired = true,
            pkceCodeChallengeMethod = "S256",
            refreshTokenRotation = true
        ),
        endpoints = MobileEndpointCatalog(
            serviceRoutes = "/common/resources/service-routes",
            personalOverview = "/common/personal/overview",
            notificationsInbox = "/common/notifications/inbox",
            notificationsStream = "/common/notifications/stream",
            mobileDevices = "/common/notifications/devices",
            attendance = "/common/attendance",
            workflowPending = "/workflow/tasks/pending",
            workflowCompleted = "/workflow/tasks/completed",
            analytics = "/app/analytics"
        ),
        capabilities = MobileServerCapabilities(
            bearerApi = true,
            workflow = true,
            lowcodeForms = true,
            analytics = true,
            notifications = true,
            mobilePush = true,
            attendance = true
        ),
        minSupportedAppVersion = "1.0.0"
    )
}
