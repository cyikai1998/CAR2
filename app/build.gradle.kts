plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ivisystem.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ivisystem.launcher"
        minSdk = 28
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "IVI_MODEL", "\"IVI-SYSTEM\"")
        buildConfigField("String", "MAPS_PKG", "\"com.google.android.apps.maps\"")
        buildConfigField("String", "SPEEDCAM_PKG", "\"com.aegislab.speedcam\"")
        buildConfigField("String", "YTMUSIC_PKG", "\"app.rvx.android.apps.youtube.music\"")
        buildConfigField("String", "SYNC_WS_URL", "\"ws://192.168.43.1:8765/ws\"")
        buildConfigField("boolean", "DEFAULT_NIGHT_MODE", "true")
        buildConfigField("boolean", "ENABLE_SPLIT_SCREEN", "true")
        buildConfigField("boolean", "ENABLE_PHONE_SYNC", "true")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.java-websocket:Java-WebSocket:1.5.7")
}
