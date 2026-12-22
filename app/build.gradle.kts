plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.fidelkeys"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.fidelkeys"
        val repo = System.getenv("GITHUB_REPOSITORY") ?: ""
        val tag = System.getenv("RELEASE_TAG") ?: ""
        val packUrl = if (repo.isNotBlank() && tag.isNotBlank()) "https://github.com/$repo/releases/download/$tag/amharic-voice.zip" else ""
        buildConfigField("String", "VOICE_PACK_URL", "\"$packUrl\"")
        // Default to modern ARM64 phones; override for other supported ABIs.
        ndk { abiFilters += (project.findProperty("fidelAbi") as String? ?: "arm64-v8a") }
        minSdk = 26
        targetSdk = 34
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "1.0.0"
    }

    // Optional release signing: CI passes these via env vars (see .github/workflows/build.yml).
    val ksPath = System.getenv("KEYSTORE_PATH")
    // One fixed key shared by every build (committed in /signing). Android only lets an app be updated in place
    // when the new APK is signed with the SAME key, so a key that changes per build forces an uninstall.
    val sharedKs = rootProject.file("signing/fidelkeys.jks")
    signingConfigs {
        if (sharedKs.exists()) {
            create("shared") {
                storeFile = sharedKs
                storePassword = "fidelkeys"
                keyAlias = "fidelkeys"
                keyPassword = "fidelkeys"
            }
        }
        if (ksPath != null && file(ksPath).exists()) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    flavorDimensions += "voicePack"
    productFlavors {
        create("standard") { dimension = "voicePack" }
        create("offline") { dimension = "voicePack" }
    }
    androidResources { noCompress += "zip" }

    buildTypes {
        debug {
            signingConfig = signingConfigs.findByName("shared") ?: signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Your own release key (CI secrets) if given, else the fixed shared key, never a throw-away debug key.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.findByName("shared")
                ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(project(":core"))
    implementation("com.xdcobra.sherpa:sherpa-onnx:1.12.24") {
        // This AAR already bundles libonnxruntime.so; avoid the duplicate transitive runtime.
        exclude(group = "com.xdcobra.sherpa", module = "onnxruntime")
    }

    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation-core")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.6")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
}

tasks.matching { it.name == "preOfflineDebugBuild" || it.name == "preOfflineReleaseBuild" }.configureEach {
    doFirst {
        require(file("src/offline/assets/amharic-voice.zip").length() > 1_000_000) {
            "Missing bundled model: see OFFLINE_VOICE.md"
        }
    }
}
