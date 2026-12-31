import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing comes from outside the repo. Without this file the release APK is built unsigned.
val signing = File(System.getProperty("user.home"), ".config/uncooked/signing.properties")
    .takeIf { it.isFile }
    ?.let { file -> Properties().apply { file.inputStream().use { load(it) } } }

android {
    namespace = "io.github.shanki200801.uncooked"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.github.shanki200801.uncooked"
        // Android 12: up to 11, setServiceInfo cannot clear packageNames, so the event scope cannot widen.
        minSdk = 31
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
    }

    androidResources {
        localeFilters += "en"
    }

    signingConfigs {
        if (signing != null) {
            create("release") {
                fun required(key: String) = requireNotNull(signing.getProperty(key)) { "signing.properties lacks $key" }
                storeFile = File(required("storeFile"))
                storePassword = required("storePassword")
                keyAlias = required("keyAlias")
                keyPassword = required("keyPassword")
                // Every supported version reads v3, so v1 and v2 are of no use.
                enableV1Signing = false
                enableV2Signing = false
                enableV3Signing = true
            }
        }
    }

    // From minSdk 28 the dex is stored uncompressed by default, which nearly doubles the download of this app.
    packaging { dex { useLegacyPackaging = true } }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        // The release build as the emulator tests and measure.sh need it: with their receiver, and signed
        // with the debug key. Not for distribution.
        create("releaseTest") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    sourceSets.getByName("releaseTest") {
        manifest.srcFile("src/debug/AndroidManifest.xml")
        java.srcDir("src/debug/java")
    }

    // Both are only of use to tools, and the second is encrypted for Google Play.
    packaging.resources.excludes += listOf("kotlin/**", "META-INF/*.version", "META-INF/*.kotlin_module", "kotlin-tooling-metadata.json")
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
