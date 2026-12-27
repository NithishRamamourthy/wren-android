plugins {
    id("com.android.application")
}

// The version lives in BuildInfo.java, so the app, Gradle and the release workflow always agree.
val buildInfo = file("src/main/java/dev/nithish/wren/BuildInfo.java").readText()
val appVersionName = Regex("""VERSION = "([^"]+)"""").find(buildInfo)!!.groupValues[1]
val appVersionCode = Regex("""VERSION_CODE = (\d+)""").find(buildInfo)!!.groupValues[1].toInt()

android {
    namespace = "dev.nithish.wren"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.nithish.wren"
        minSdk = 30
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        // proot, the engine and the helpers are built for arm64 only
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    // proot, which runs the built-in Linux, ships as a native library and must be extracted to disk to run
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    // The signing key comes from the environment (the workflow fills it from the repository's secrets). Without it a
    // release is signed with this machine's debug key: it installs, but not over a build another machine signed.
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

    // One app from two source sets. main: the chats, the agents and the Linux they run in, the way Buddy lays them out.
    // full: phone control and everything built on it, with a manifest of its own that Gradle merges into main's.
    // src/watch, how the phone and the watch app talk, is in both apps.
    flavorDimensions += "app"
    productFlavors {
        create("full") {
            dimension = "app"
        }
    }

    sourceSets {
        getByName("main") {
            java.directories.clear()
            java.directories.addAll(listOf("src/main/java", "src/watch/java", "../third_party/jlatexmath/java").map { file(it).path })
            // app/src/engine is made by tools/engine_for_gradle.sh; without it the app has no Qwen4 engine
            assets.directories.addAll(listOf(file("src/engine/assets").path))
            jniLibs.directories.addAll(listOf(file("src/engine/jniLibs").path))
        }
        getByName("full") {
            java.directories.clear()
            java.directories.addAll(listOf("src/screen/java", "src/full/java").map { file(it).path })
            res.directories.clear()
            res.directories.addAll(listOf("src/screen/res", "src/full/res").map { file(it).path })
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
