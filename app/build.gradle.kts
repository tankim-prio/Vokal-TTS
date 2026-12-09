import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// The permanent signing key comes from GitHub encrypted secrets (see docs/BUILD.md).
// Every APK signed with it installs over the previous one, so testers never need to uninstall.
// The key is never stored in the repository.
val vokalKeystore: File? = System.getenv("VOKAL_KEYSTORE_PATH")?.let { File(it) }?.takeIf { it.isFile }
val vokalKeystorePassword: String? = System.getenv("VOKAL_KEYSTORE_PASSWORD")

// Each cloud build gets a higher version code, so Android always treats a new APK as an update.
// Cloud codes start above 100, past the hand-set codes 1–3 of versions 0.1.0–0.3.0.
val ciBuildNumber: Int? = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
val versionCodeBase = 100

android {
    namespace = "io.github.tankimprio.voicestudio"
    compileSdk = 36

    defaultConfig {
        // Never change applicationId after a public release.
        applicationId = "io.github.tankimprio.voicestudio"
        minSdk = 26
        targetSdk = 36
        versionCode = ciBuildNumber?.let { versionCodeBase + it } ?: 3
        versionName = "0.10.11"
    }

    signingConfigs {
        if (vokalKeystore != null && vokalKeystorePassword != null) {
            create("vokal") {
                storeFile = vokalKeystore
                storePassword = vokalKeystorePassword
                keyAlias = "vokal"
                keyPassword = vokalKeystorePassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Without the permanent key (local builds) the release APK is signed with the debug key.
            signingConfig = signingConfigs.findByName("vokal") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // One APK per processor type keeps each download small (the speech engine's native code is
    // most of the size). arm64-v8a covers almost every phone from 2017 onwards.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    packaging {
        jniLibs {
            // Compressed native libraries make the APK download much smaller.
            useLegacyPackaging = true
            // Only the JNI library and ONNX Runtime are used; the C and C++ API libraries are not.
            excludes += listOf("**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so")
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
        // Every string must exist in both English and Bangla.
        error += "MissingTranslation"
        // Print every finding in the build log so warnings are visible without downloading reports.
        textReport = true
        textOutput = File("stdout")
    }
}

ksp {
    // Room writes the database schema here so future migrations can be verified.
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:domain"))

    // On-device speech engine (Apache-2.0). Downloaded and verified by scripts/fetch-sherpa-onnx.sh.
    implementation(files("libs/sherpa-onnx-1.13.7.aar"))
    // Reads .tar.bz2 voice packages (Apache-2.0); R8 keeps only the tar and bzip2 readers.
    implementation(libs.commons.compress)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    // Opens the free Colab Studio as an in-app browser tab (Chrome Custom Tabs).
    implementation(libs.androidx.browser)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
