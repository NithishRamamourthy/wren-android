plugins {
    id("com.android.application")
}

// Wren on a watch: a window to the Wren on the phone, over Bluetooth. See docs/WATCH.md.

// The phone and the watch app come out together, with one version (BuildInfo.java).
val buildInfo = file("../app/src/main/java/dev/nithish/wren/BuildInfo.java").readText()
val appVersionName = Regex("""VERSION = "([^"]+)"""").find(buildInfo)!!.groupValues[1]
val appVersionCode = Regex("""VERSION_CODE = (\d+)""").find(buildInfo)!!.groupValues[1].toInt()

android {
    namespace = "dev.nithish.wren"
    compileSdk = 36

    defaultConfig {
        // A name of its own, so that neither app can take the other's place where both could be installed
        applicationId = "dev.nithish.wren.watch"
        // Wear OS 3, which a Galaxy Watch 4 came with
        minSdk = 30
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    // The same key as the phone app's, though the two don't need one: they know each other by the code compared once
    val keystorePath = System.getenv("WREN_KEYSTORE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("WREN_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("WREN_KEY_ALIAS")?.ifEmpty { null } ?: "wren"
                keyPassword = System.getenv("WREN_KEYSTORE_PASSWORD")
            }
        }
    }

    // app/src/watch: how the two talk, the same file on both sides. src/debug: a made-up phone inside the watch app, to
    // try it without one; it is in no release.
    sourceSets {
        getByName("main") {
            java.directories.clear()
            java.directories.addAll(listOf("src/main/java", "../app/src/watch/java").map { file(it).path })
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            vcsInfo.include = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    buildFeatures {
        buildConfig = false
    }

    lint {
        checkReleaseBuilds = false
    }
}
