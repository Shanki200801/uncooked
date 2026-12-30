plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Stand-ins for the guarded apps, for the emulator tests only. See README.md.
android {
    namespace = "io.github.shanki200801.uncooked.fixture"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "1"
    }

    flavorDimensions += "app"
    productFlavors {
        mapOf(
            "instagram" to "com.instagram.android",
            "youtube" to "com.google.android.youtube",
            "tiktok" to "com.zhiliaoapp.musically",
            "facebook" to "com.facebook.katana",
            "snapchat" to "com.snapchat.android",
            "reddit" to "com.reddit.frontpage",
            "chrome" to "com.android.chrome",
        ).forEach { (name, id) ->
            create(name) {
                dimension = "app"
                applicationId = id
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enable = false }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
