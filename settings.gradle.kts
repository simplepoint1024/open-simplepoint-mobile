import java.io.File
import java.util.Properties

rootProject.name = "open-simplepoint-mobile"

pluginManagement {
    repositories {
        mavenLocal()
        maven { setUrl("https://maven.aliyun.com/repository/gradle-plugin") }
        maven { setUrl("https://maven.aliyun.com/repository/google") }
        maven { setUrl("https://maven.aliyun.com/repository/central") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenLocal()
        maven { setUrl("https://maven.aliyun.com/repository/google") }
        maven { setUrl("https://maven.aliyun.com/repository/central") }
        google()
        mavenCentral()
    }
}

fun hasAndroidSdk(): Boolean {
    if (providers.gradleProperty("enableAndroid").map(String::toBoolean).getOrElse(false)) {
        return true
    }
    val envSdk = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    if (!envSdk.isNullOrBlank() && File(envSdk).isDirectory) {
        return true
    }
    val localPropsFile = File(rootDir, "local.properties")
    if (localPropsFile.isFile) {
        val props = Properties().apply { localPropsFile.inputStream().use(::load) }
        val sdkDir = props.getProperty("sdk.dir")
        if (!sdkDir.isNullOrBlank() && File(sdkDir).isDirectory) {
            return true
        }
    }
    return false
}

include(":shared")
include(":push-relay")
if (hasAndroidSdk()) {
    include(":androidApp")
}
