plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.core.selfmastery"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.core.selfmastery"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "1.1.0"
        vectorDrawables { useSupportLibrary = true }
    }

    // Release signing priority:
    //  1. Environment variables (CI injects the original keystore from secrets).
    //  2. The committed personal keystore (keystore/core-release.jks) — this is
    //     a personal, self-distributed app: a STABLE committed key means every
    //     release installs as a clean update over the previous one. The
    //     "app not installed / signature conflict" warning on sideloads is gone,
    //     and Play Protect's "unknown developer" scan warning is the only one
    //     left (unavoidable for sideloads — tap "Install anyway").
    //  3. Debug key (local, nothing committed).
    val envKeystorePath = providers.environmentVariable("CORE_KEYSTORE_PATH").orNull
    val envKeystorePassword = providers.environmentVariable("CORE_KEYSTORE_PASSWORD").orNull
    val envKeyAlias = providers.environmentVariable("CORE_KEY_ALIAS").orNull
    val envKeyPassword = providers.environmentVariable("CORE_KEY_PASSWORD").orNull

    val committedKeystore = file("$rootDir/keystore/core-release.jks")
    val useCommitted = committedKeystore.exists()
    val hasEnvKeystore = envKeystorePath != null && file(envKeystorePath).exists()

    signingConfigs {
        if (hasEnvKeystore) {
            create("release") {
                storeFile = file(envKeystorePath!!)
                storePassword = envKeystorePassword
                this.keyAlias = envKeyAlias
                this.keyPassword = envKeyPassword
            }
        } else if (useCommitted) {
            create("release") {
                storeFile = committedKeystore
                storePassword = "core-master-key-2026"
                keyAlias = "core"
                keyPassword = "core-master-key-2026"
                // v1+v2+v3: installable from Android 7 through 15+.
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasEnvKeystore || useCommitted) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime.ktx)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.common)
    implementation(libs.media3.session)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.biometric)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    // v1.0 vision rep counter: camera preview + on-device pose detection.
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.pose.detection)
    // v1.1 Map & world: open-source map (OSM tiles, private cache).
    implementation(libs.osmdroid)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}
