import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.friz.space"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.friz.space"
        minSdk = 31
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
    }

    sourceSets.getByName("debug").assets.srcDir(layout.buildDirectory.dir("generated/frizguardian/debug/assets"))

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
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.compose.ui:ui:1.8.2")
    implementation("androidx.compose.foundation:foundation:1.8.2")
    implementation("androidx.compose.material3:material3:1.3.2")
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) {
        it.enable = false
    }
}

val bundle_guardian_debug by tasks.registering(Sync::class) {
    dependsOn(gradle.includedBuild("FrizGuardian").task(":app:assembleDebug"))
    from(rootProject.layout.projectDirectory.file("../frizguardian/app/build/outputs/apk/debug/app-debug.apk"))
    rename { "frizguardian.apk" }
    into(layout.buildDirectory.dir("generated/frizguardian/debug/assets"))
}

tasks.matching { it.name == "mergeDebugAssets" }.configureEach {
    dependsOn(bundle_guardian_debug)
}
