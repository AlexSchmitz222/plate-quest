// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
import java.util.Properties
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "io.github.alexschmitz222.platequest"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.alexschmitz222.platequest"
        minSdk = 29
        targetSdk = 37
        versionCode = 28
        versionName = "0.15.2"
    }

    // The changelog is shown in the app: it is copied into the assets at build time, so there is one source.
    sourceSets.getByName("main").assets.srcDir("build/generated/changelog")

    // Local release signing: keystore.properties (not in git) points to a key outside the repository.
    val signing = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f ->
        Properties().apply { f.inputStream().use { load(it) } }
    }
    if (signing != null) {
        signingConfigs.create("release") {
            storeFile = file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            // Phones are arm64; the emulator (x86_64) runs the debug build.
            ndk { abiFilters += listOf("arm64-v8a") }
            if (signing != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            // Everything is reached through R (no getIdentifier), so unused resources can go.
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures { compose = true; buildConfig = true }

    // No cloud backup: data leaves the device only through the JSON export.
    lint { warningsAsErrors = false; lintConfig = file("lint.xml") }
}

kotlin {
    jvmToolchain(21)
    // The Expressive components (connected button groups, wavy progress) are used across the app.
    compilerOptions {
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
    }
}

dependencies {
    implementation(project(":core"))
    implementation("androidx.car.app:app:1.8.0")
    // AppFunctions: lets an assistant (Gemini) call "enter a plate" on Android 16 and up.
    implementation("androidx.appfunctions:appfunctions:1.0.0")
    ksp("androidx.appfunctions:appfunctions-compiler:1.0.0")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("org.maplibre.compose:maplibre-compose:0.21.0")
    // The native renderer is a separate artifact; OpenGL ES runs everywhere, including the emulator.
    implementation("org.maplibre.nativeffi:maplibre-native-ffi-runtime-opengl-android:0.202611.0")
}

val copyChangelog = tasks.register<Copy>("copyChangelog") {
    from(rootProject.file("CHANGELOG.md"), rootProject.file("CHANGELOG.de.md"))
    into(layout.buildDirectory.dir("generated/changelog"))
}
tasks.named("preBuild") { dependsOn(copyChangelog) }
