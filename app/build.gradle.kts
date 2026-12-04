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
        versionName = "0.4.0"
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

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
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
