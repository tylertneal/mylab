import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versioning: the version lives in the VERSION file at the repo root (e.g. 0.4.1).
// Bump it to publish a release: patch (0.4.0 -> 0.4.1) for fixes, minor (0.4.1 -> 0.5.0)
// for new features. versionCode is derived from it, so each release installs as an update.
val appVersion = rootProject.file("VERSION").readText().trim()
val versionParts = appVersion.split(".").map { it.toInt() }
require(versionParts.size == 3) { "VERSION must look like 0.4.1, got '$appVersion'" }
val appVersionCode = versionParts[0] * 10000 + versionParts[1] * 100 + versionParts[2]

android {
    namespace = "com.mylab.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mylab.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = "$appVersion-alpha"
    }

    // A fixed signing key is committed so every build is signed the same way.
    // Without it, each CI build would get a random key and Android would refuse
    // to install updates (you'd have to uninstall and lose your saved apps).
    signingConfigs {
        create("shared") {
            storeFile = file("mylab-shared.jks")
            storePassword = "android"
            keyAlias = "mylab"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
        }
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.android.material:material:1.12.0")
}
