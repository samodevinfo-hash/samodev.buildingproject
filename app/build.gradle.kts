plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

fun prop(key: String, default: String): String = (project.findProperty(key) as String?) ?: default

android {
    namespace = "app.buildlog.maintenance"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.buildlog.maintenance"
        minSdk = 24
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = "1.0.0"

        // Unity LevelPlay keys. Empty = ads switched off (app still works fully).
        buildConfigField("String", "LP_APP_KEY", "\"${prop("LEVELPLAY_APP_KEY", "")}\"")
        buildConfigField("String", "AD_BANNER", "\"${prop("LEVELPLAY_BANNER_ID", "")}\"")
        buildConfigField("String", "AD_INTERSTITIAL", "\"${prop("LEVELPLAY_INTERSTITIAL_ID", "")}\"")
        buildConfigField("String", "AD_REWARDED", "\"${prop("LEVELPLAY_REWARDED_ID", "")}\"")
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("UPLOAD_KEYSTORE_FILE") ?: (project.findProperty("UPLOAD_KEYSTORE_FILE") as String?)
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("UPLOAD_KEYSTORE_PASSWORD") ?: project.findProperty("UPLOAD_KEYSTORE_PASSWORD") as String?
                keyAlias = System.getenv("UPLOAD_KEY_ALIAS") ?: project.findProperty("UPLOAD_KEY_ALIAS") as String?
                keyPassword = System.getenv("UPLOAD_KEY_PASSWORD") ?: project.findProperty("UPLOAD_KEY_PASSWORD") as String?
            }
        }
    }

    buildTypes {
        release {
            if (signingConfigs.getByName("release").storeFile != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.2")

    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")

    implementation("androidx.work:work-runtime-ktx:2.10.3")

    implementation("com.android.billingclient:billing-ktx:8.0.0")
    implementation("com.unity3d.ads-mediation:mediation-sdk:9.8.0")
    implementation("com.google.android.gms:play-services-ads-identifier:18.2.0")
    implementation("com.google.android.gms:play-services-appset:16.1.0")
}
