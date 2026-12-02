import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versioning: every CI build of main bumps the minor version (0.1.0, 0.2.0, 0.3.0, ...).
// GitHub Actions sets GITHUB_RUN_NUMBER; run 1 was a pre-versioning test build,
// so run 2 is 0.1.0. versionCode always increases, so each build installs as an update.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "2").toInt()
val minorVersion = (buildNumber - 1).coerceAtLeast(1)

android {
    namespace = "com.mylab.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mylab.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.$minorVersion.0-alpha"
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
