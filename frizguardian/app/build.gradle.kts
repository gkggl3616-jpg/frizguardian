import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.friz.guardian"
    compileSdk = 36
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "app.friz.guardian"
        minSdk = 31
        targetSdk = 36
        versionCode = 4
        versionName = "0.4.0"

        ndk {
            abiFilters += "arm64-v8a"
        }

        externalNativeBuild {
            ndkBuild {
                arguments += "NDK_APPLICATION_MK=${file("src/main/cpp/Application.mk").absolutePath}"
            }
        }
    }

    signingConfigs.getByName("debug") {
        System.getenv("FRIZ_SIGNING_FILE")?.let { signing_file ->
            storeFile = file(signing_file)
            storePassword = requireNotNull(System.getenv("FRIZ_SIGNING_STORE_PASSWORD"))
            keyAlias = requireNotNull(System.getenv("FRIZ_SIGNING_KEY_ALIAS"))
            keyPassword = requireNotNull(System.getenv("FRIZ_SIGNING_KEY_PASSWORD"))
        }
    }

    buildFeatures {
        compose = true
    }

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/cpp/Android.mk")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":sdk"))
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.compose.ui:ui:1.8.2")
    implementation("androidx.compose.foundation:foundation:1.8.2")
    implementation("androidx.compose.material3:material3:1.3.2")
    testImplementation("junit:junit:4.13.2")
}
