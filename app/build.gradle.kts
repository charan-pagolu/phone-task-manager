import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.phonetaskmanager"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.phonetaskmanager"
        minSdk = 26          // Android 8.0 and newer
        targetSdk = 36
        // Google Play needs a higher number for every upload; the Play workflow sets PTM_VERSION_CODE.
        versionCode = System.getenv("PTM_VERSION_CODE")?.toIntOrNull() ?: 4
        versionName = "2.2"
    }

    signingConfigs {
        // One fixed key in the repo, so every GitHub build installs over the last one as an update.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Your own private upload key for Google Play. It never goes in the repo: the Play workflow
        // writes it from GitHub secrets (or set these variables yourself to build on your computer).
        val uploadStore = System.getenv("PTM_UPLOAD_STORE_FILE")
        if (!uploadStore.isNullOrBlank()) {
            create("upload") {
                storeFile = file(uploadStore)
                storePassword = System.getenv("PTM_UPLOAD_STORE_PASSWORD")
                keyAlias = System.getenv("PTM_UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("PTM_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    // Two versions of the app from the same code:
    //  sideload - the APK on the Releases page, with the full app list.
    //  play     - the Google Play build: no QUERY_ALL_PACKAGES, signed with your upload key.
    flavorDimensions += "store"
    productFlavors {
        create("sideload") {
            dimension = "store"
            isDefault = true
            signingConfig = signingConfigs.getByName("debug")
        }
        create("play") {
            dimension = "store"
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // No signing config here, so each flavor's own key is used for release builds.
            signingConfig = null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    // Background checks for History, battery alerts and the widget.
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
