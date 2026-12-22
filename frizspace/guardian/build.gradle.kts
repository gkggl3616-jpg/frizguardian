import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val guardian = rootProject.file("../frizguardian/app/src/main")

android {
    namespace = "app.friz.guardian"
    compileSdk = 36
    ndkVersion = "27.2.12479018"

    defaultConfig {
        minSdk = 31
        ndk.abiFilters += listOf("arm64-v8a", "x86_64")
        externalNativeBuild.ndkBuild.arguments += "NDK_APPLICATION_MK=${guardian.resolve("cpp/Application.mk").absolutePath}"
    }

    sourceSets.getByName("main") {
        java.srcDirs(guardian.resolve("java"), rootProject.file("../frizguardian/sdk/src/main/java"))
        res.srcDir(guardian.resolve("res"))
    }

    externalNativeBuild.ndkBuild.path = guardian.resolve("cpp/Android.mk")
    buildFeatures.compose = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.compose.ui:ui:1.8.2")
    implementation("androidx.compose.foundation:foundation:1.8.2")
    implementation("androidx.compose.material3:material3:1.3.2")
}
