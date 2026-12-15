// Module-level build file
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.securedialer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.securedialer"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "2.1.1"
    }

    signingConfigs {
        getByName("debug") {
            val ksFile = file("yalamlam-debug.keystore")
            if (ksFile.exists()) {
                val ks = java.security.KeyStore.getInstance("PKCS12")
                ksFile.inputStream().use { ks.load(it, "android".toCharArray()) }
                val detectedAlias = java.util.Collections.list(ks.aliases())
                    .firstOrNull { ks.isKeyEntry(it) }
                    ?: error("No private key found in yalamlam-debug.keystore")
                storeFile = ksFile
                storePassword = "android"
                keyAlias = detectedAlias
                keyPassword = "android"
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.animation)

    implementation(libs.androidx.datastore.preferences) // local-only blocklist + settings
    implementation(libs.zxing.core) // QR code generation for contact sharing
}
