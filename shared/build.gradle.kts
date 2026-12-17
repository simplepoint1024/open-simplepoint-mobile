import java.io.File
import java.util.Properties

val androidSdkPresent: Boolean = run {
    val force = providers.gradleProperty("enableAndroid").map(String::toBoolean).getOrElse(false)
    val env = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    val localPropsFile = rootProject.file("local.properties")
    val propSdk = if (localPropsFile.isFile) {
        Properties().apply { localPropsFile.inputStream().use(::load) }.getProperty("sdk.dir")
    } else {
        null
    }
    force || (!env.isNullOrBlank() && File(env).isDirectory) || (!propSdk.isNullOrBlank() && File(propSdk).isDirectory)
}

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.skie)
}

if (androidSdkPresent) {
    apply(plugin = libs.plugins.android.library.get().pluginId)
}

kotlin {
    jvmToolchain(21)

    jvm()

    if (androidSdkPresent) {
        androidTarget()
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { target ->
        target.binaries.framework {
            baseName = "SimplePointShared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.coroutines.core)
            implementation(libs.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.cio)
        }
        if (androidSdkPresent) {
            val androidMain by getting {
                dependencies {
                    implementation(libs.ktor.client.okhttp)
                }
            }
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}

if (androidSdkPresent) {
    extensions.configure<com.android.build.gradle.LibraryExtension>("android") {
        namespace = "org.simplepoint.mobile.shared"
        compileSdk = 35
        defaultConfig {
            minSdk = 26
        }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_21
            targetCompatibility = JavaVersion.VERSION_21
        }
    }
}
