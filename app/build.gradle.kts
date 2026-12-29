import java.util.Properties

// ACRA - Load credentials from secret.properties
val secretProperties = Properties().apply {
    val file = rootProject.file("secret.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "org.cssnr.parking"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "org.cssnr.parking"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // maplibre-native - no 32-bit libs for the x86 ABI - so we excluded x86 here...
        // https://developer.android.com/ndk/guides/abis
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        // ACRA - Acrarium backend setup: https://www.acra.ch/docs/Setup
        buildConfigField("String", "ACRA_URI", "\"${secretProperties.getProperty("acra.uri") ?: ""}\"")
        buildConfigField("String", "ACRA_USER", "\"${secretProperties.getProperty("acra.user") ?: ""}\"")
        buildConfigField("String", "ACRA_PASS", "\"${secretProperties.getProperty("acra.pass") ?: ""}\"")

        // Support Chat - any cssnr/chat-server deployment; auth is the full header value, e.g. "Basic Abc123="
        buildConfigField("String", "CHAT_URL", "\"${secretProperties.getProperty("chat.url") ?: ""}\"")
        buildConfigField("String", "CHAT_AUTH", "\"${secretProperties.getProperty("chat.auth") ?: ""}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        getByName("main") {
            assets.directories.add("build/generated/chatAssets")
        }
    }
}

// Bundle INSTRUCTIONS.md as an app asset for chat knowledge.
val syncChatKnowledge = tasks.register<Copy>("syncChatKnowledge") {
    description = "Bundle INSTRUCTIONS.md as an app asset for chat knowledge."
    from(rootProject.file(".github/files/INSTRUCTIONS.md"))
    into(layout.buildDirectory.dir("generated/chatAssets"))
}

tasks.named("preBuild") {
    dependsOn(syncChatKnowledge)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.room3.runtime)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.play.services.location)
    // implementation(libs.androidx.core.splashscreen)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    ksp(libs.androidx.room3.compiler)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.acra.http) {
        exclude(group = "com.google.auto.service", module = "auto-service")
    }
    implementation(libs.acra.toast) {
        exclude(group = "com.google.auto.service", module = "auto-service")
    }
    implementation(libs.maplibre.compose)
    implementation(libs.maplibre.location.runtime.gms)
    implementation(libs.material.kolor)
    implementation(libs.markdown.renderer.m3)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
