package org.simplepoint.mobile.contracts

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.simplepoint.mobile.core.location.CoordinateSystem
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.push.MobileDestination
import org.simplepoint.mobile.core.push.MobilePlatform
import org.simplepoint.mobile.core.push.MobilePushChannel
import org.simplepoint.mobile.core.push.PushDeepLinkRouter
import org.simplepoint.mobile.core.push.PushDeepLinkTarget
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.feature.attendance.AttendancePreflightEvaluator
import org.simplepoint.mobile.feature.attendance.PunchCommand
import org.simplepoint.mobile.feature.attendance.TodayAttendanceView
import org.simplepoint.mobile.form.FormCondition
import org.simplepoint.mobile.form.FormConditionEngine
import org.simplepoint.mobile.form.FormConditionOperator
import org.simplepoint.mobile.form.FormFieldWritePolicy
import org.simplepoint.mobile.form.FormRecordState
import org.simplepoint.mobile.form.PlatformFormComponents
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Verifies the actual golden JSON contract files stored in {@code contracts/golden/} against the
 * KMP shared models so cross-repository schema drift is caught immediately during JVM CI tests.
 */
class GoldenFixturesFileVerificationTest {

    @Serializable
    private data class GoldenPushRelayEnvelope(
        val schemaVersion: String,
        val pushId: String,
        val serverId: String,
        val tenantId: String,
        val platform: MobilePlatform,
        val channel: MobilePushChannel,
        val pushToken: String,
        val source: String,
        val priority: String,
        val title: String,
        val routePath: String
    )

    private val json = Json { ignoreUnknownKeys = false }

    private fun goldenFile(name: String): File {
        val candidates = listOf(
            File("../contracts/golden/$name"),
            File("contracts/golden/$name")
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate golden fixture $name from ${File(".").absolutePath}")
    }

    @Test
    fun mobileDiscoveryGoldenFileParsesStrictlyWithZeroUnknownKeys() {
        val raw = goldenFile("mobile-discovery-v1.json").readText()
        val doc = json.decodeFromString(MobileDiscoveryDocument.serializer(), raw)
        assertEquals("1", doc.schemaVersion)
        assertEquals("simplepoint-mobile", doc.oauth.clientId)
        assertEquals("S256", doc.oauth.pkceCodeChallengeMethod)
        assertTrue(doc.oauth.pkceRequired)
        assertTrue(doc.oauth.refreshTokenRotation)
        assertEquals("/common/notifications/devices", doc.endpoints.mobileDevices)
        assertEquals("/common/attendance", doc.endpoints.attendance)
        assertTrue(doc.capabilities.attendance)
    }

    @Test
    fun pushRelayGoldenFileIsSanitizedAndRoutesToWorkflowTask() {
        val raw = goldenFile("push-relay-v1.json").readText()
        val envelope = json.decodeFromString(GoldenPushRelayEnvelope.serializer(), raw)
        assertEquals("1", envelope.schemaVersion)
        assertEquals(MobilePlatform.ANDROID, envelope.platform)
        assertEquals(MobilePushChannel.HMS, envelope.channel)
        assertTrue(envelope.title.codePointCount(0, envelope.title.length) <= 120)

        val destination = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget(
                serverId = envelope.serverId,
                tenantId = envelope.tenantId,
                routePath = envelope.routePath,
                source = envelope.source
            )
        )
        val task = assertIs<MobileDestination.WorkflowTask>(destination)
        assertEquals("task-001", task.taskId)
        assertEquals("inst-001", task.instanceId)
    }

    @Test
    fun formConditionsGoldenFileExecutesAgainstKmpFormEngineAndWritePolicies() {
        val raw = goldenFile("form-conditions-v1.json").readText()
        val obj = Json.decodeFromString(JsonObject.serializer(), raw)
        val cases: JsonArray = obj["cases"]!!.jsonArray
        assertTrue(cases.size >= 2)

        // Execute case 0: compare_field_threshold_triggers_warning
        val c0 = cases[0].jsonObject
        val condObj = c0["condition"]!!.jsonObject
        val op = when (condObj["operator"]!!.jsonPrimitive.content) {
            "LTE" -> FormConditionOperator.LESS_THAN_OR_EQUAL
            else -> FormConditionOperator.valueOf(condObj["operator"]!!.jsonPrimitive.content)
        }
        val condition = FormCondition(
            operator = op,
            fieldId = condObj["fieldId"]!!.jsonPrimitive.content,
            compareFieldId = condObj["compareFieldId"]?.jsonPrimitive?.content
        )
        val values = c0["values"]!!.jsonObject.mapValues { (_, v) -> JsonPrimitive(v.jsonPrimitive.content) }
        assertEquals(c0["expected"]!!.jsonPrimitive.boolean, FormConditionEngine.matches(condition, values))

        // Execute case 1: write_policy_until_submitted_blocks_edit_after_submit
        val c1 = cases[1].jsonObject
        val policy = FormFieldWritePolicy.valueOf(c1["writePolicy"]!!.jsonPrimitive.content)
        val recordState = FormRecordState.valueOf(c1["recordState"]!!.jsonPrimitive.content)
        assertEquals(c1["expectedEditable"]!!.jsonPrimitive.boolean, policy.allows(recordState))

        assertTrue(PlatformFormComponents.BATCH_1_CORE.contains("field.text@1"))
        assertTrue(PlatformFormComponents.BATCH_1_CORE.contains("data.detail@1"))
        assertEquals(36, PlatformFormComponents.BATCH_1_CORE.size)
        assertEquals(5, PlatformFormComponents.BATCH_2_EXTENDED.size)
        assertEquals("field.location@1", PlatformFormComponents.FIELD_LOCATION_V1)
    }

    @Test
    fun attendanceLocationGoldenFileVerifiesGeoMathWifiHashAndDtosStrictly() {
        val raw = goldenFile("attendance-location-v1.json").readText()
        val obj = Json.decodeFromString(JsonObject.serializer(), raw)

        // 1. Verify WGS-84 <-> GCJ-02 roundtrip cases
        for (item in obj["coordinateCases"]!!.jsonArray) {
            val c = item.jsonObject
            val wgs = c["wgs84"]!!.jsonObject
            val lat = wgs["latitude"]!!.jsonPrimitive.double
            val lng = wgs["longitude"]!!.jsonPrimitive.double
            val maxErr = c["expectedMaxRoundTripErrorMeters"]!!.jsonPrimitive.double
            val gcj = GeoCoordinateMath.wgs84ToGcj02(lat, lng)
            val back = GeoCoordinateMath.gcj02ToWgs84(gcj.latitude, gcj.longitude)
            val err = GeoCoordinateMath.distanceMeters(
                lat, lng, CoordinateSystem.WGS84,
                back.latitude, back.longitude, CoordinateSystem.WGS84
            )
            assertTrue(err <= maxErr, "Coordinate round-trip exceeded $maxErr m: $err")
        }

        // 2. Verify canonical SHA-256 BSSID hash against fixture digest
        val wifiCase = obj["wifiHashCase"]!!.jsonObject
        val expectedHash = wifiCase["expectedSha256Hex"]!!.jsonPrimitive.content
        assertEquals(expectedHash, GeoCoordinateMath.hashBssid(wifiCase["rawBssidDashUpper"]!!.jsonPrimitive.content))
        assertEquals(expectedHash, GeoCoordinateMath.hashBssid(wifiCase["rawBssidColonLower"]!!.jsonPrimitive.content))

        // 3. Verify field.location@1 JSON codec
        val fix = GeoCoordinateMath.parseFieldLocationJson(obj["fieldLocationSample"])!!
        assertEquals(CoordinateSystem.GCJ02, fix.coordinateSystem)
        assertEquals("望京研发中心", fix.poiName)

        // 4. Verify Attendance Today & PunchCommand DTOs strictly (ignoreUnknownKeys = false)
        val today = json.decodeFromString(TodayAttendanceView.serializer(), obj["todaySample"]!!.toString())
        assertEquals("北京总部标准班", today.group.name)
        val preflight = AttendancePreflightEvaluator.evaluate(today.group, fix, null)
        assertTrue(preflight.insideOfficeRange)
        assertEquals("望京中心", preflight.matchedSiteName)

        val cmd = json.decodeFromString(PunchCommand.serializer(), obj["punchCommandSample"]!!.toString())
        assertEquals("idem-golden-001", cmd.idempotencyKey)
        assertEquals(expectedHash, cmd.wifiBssidHash)

        // 5. Verify attendance push deep link routing
        val dest = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget(serverId = "sp-1", tenantId = "t-1", routePath = "/my/attendance")
        )
        assertIs<MobileDestination.Attendance>(dest)
    }
}
