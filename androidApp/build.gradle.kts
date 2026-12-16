import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    if (versionPropsFile.isFile) {
        versionPropsFile.inputStream().use(::load)
    }
}
val resolvedVersionName: String =
    providers.gradleProperty("simplepoint.versionName").orNull?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv("SIMPLEPOINT_VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() }
        ?: versionProps.getProperty("versionName", "1.0.0").trim()

val buildInstant: Instant = Instant.now()
val buildUtc = buildInstant.atOffset(ZoneOffset.UTC)
val defaultTimeBuildNumber: Int =
    ((buildUtc.year - 2020) * 100_000_000) +
        (buildUtc.monthValue * 1_000_000) +
        (buildUtc.dayOfMonth * 10_000) +
        (buildUtc.hour * 100) +
        buildUtc.minute

val resolvedBuildNumber: Int =
    (providers.gradleProperty("simplepoint.buildNumber").orNull
        ?: System.getenv("SIMPLEPOINT_BUILD_NUMBER"))
        ?.trim()
        ?.toIntOrNull()
        ?.takeIf { it > 0 }
        ?: defaultTimeBuildNumber

val buildTimestampIso: String = DateTimeFormatter.ISO_INSTANT.format(buildInstant)

android {
    namespace = "org.simplepoint.mobile.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.simplepoint.mobile"
        minSdk = 26
        targetSdk = 35
        versionCode = resolvedBuildNumber
        versionName = resolvedVersionName
        buildConfigField("long", "BUILD_NUMBER", "${resolvedBuildNumber}L")
        buildConfigField("String", "BUILD_TIMESTAMP", "\"$buildTimestampIso\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlin {
        jvmToolchain(21)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)

    testImplementation(kotlin("test"))
    testImplementation(libs.coroutines.test)
}
