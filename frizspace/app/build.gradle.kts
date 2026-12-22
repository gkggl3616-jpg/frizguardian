import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.friz.space"
    compileSdk = 36
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "app.friz.space.mobile"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 31
        targetSdk = 36
        versionCode = 20
        versionName = "2.0.0-rc1"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }

        externalNativeBuild {
            ndkBuild {
                arguments += "NDK_APPLICATION_MK=${file("src/main/cpp/Application.mk").absolutePath}"
            }
        }
    }

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/cpp/Android.mk")
        }
    }

    androidResources.noCompress += "zip"
    System.getenv("FRIZ_SYSTEM_ASSETS")?.let { sourceSets.getByName("release").assets.srcDir(it) }

    packaging.jniLibs.useLegacyPackaging = true
    packaging.jniLibs.keepDebugSymbols += "**/libfrizqemu.so"
    sourceSets.getByName("debug").assets.srcDir(layout.buildDirectory.dir("generated/frizguardian/debug/assets"))

    sourceSets.getByName("release").assets.srcDir(layout.buildDirectory.dir("generated/frizguardian/debug/assets"))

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
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.8.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation(project(":guardian"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.compose.ui:ui:1.8.2")
    implementation("androidx.compose.foundation:foundation:1.8.2")
    implementation("androidx.compose.material3:material3:1.3.2")
}

val bundle_guardian_debug by tasks.registering(Sync::class) {
    dependsOn(gradle.includedBuild("frizguardian").task(":app:assembleDebug"))
    from(rootProject.layout.projectDirectory.file("../frizguardian/app/build/outputs/apk/debug/app-debug.apk"))
    rename("app-debug.apk", "frizguardian.apk")
    dependsOn(":loader:assembleDebug")
    from(rootProject.layout.projectDirectory.file("loader/build/outputs/apk/debug/loader-debug.apk"))
    rename("loader-debug.apk", "frizloader.apk")
    into(layout.buildDirectory.dir("generated/frizguardian/debug/assets"))
}

tasks.matching { it.name == "preBuild" || it.name.contains("Lint") || it.name.endsWith("Assets") }.configureEach {
    dependsOn(bundle_guardian_debug)
}
