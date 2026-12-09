plugins {
    // AGP 9 has built-in Kotlin support, so no Kotlin plugin is applied here.
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.litapp"
    // The Compose BOM's androidx.core requires compiling against API 37 or later,
    // and Compose 1.13 requires the 37.1 minor version.
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.litapp"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Debug-signed only, so the minified build can be smoke-tested on a
            // device. Release signing is a separate owner decision.
            signingConfig = signingConfigs.getByName("debug")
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
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    // Compose Material 3 does not bring the icon set, and the baseline uses icons
    // on every navigation and list row.
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.13.0")
    // WindowCompat for the status and navigation bar appearance.
    implementation("androidx.core:core-ktx:1.19.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("com.squareup.okhttp3:okhttp:4.12.1")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.1")
    testImplementation("junit:junit:4.13.2")
}
