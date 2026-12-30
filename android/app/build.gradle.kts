import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val commerceProperties = Properties().apply {
    rootProject.file("commerce.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
fun commerceValue(key: String): String = providers.gradleProperty("kinetra.$key")
    .orElse(commerceProperties.getProperty(key, "")).get()

android {
    namespace = "local.kinetra.app"
    compileSdk = 36
    defaultConfig {
        // Development identifier only. Production ID requires the plan's review.
        applicationId = "local.kinetra.dev"
        minSdk = 26
        targetSdk = 36
        // Public app identifiers only; service-account keys and Meta App Secret never belong in the APK.
        listOf("firebase_api_key", "firebase_app_id", "firebase_project_id", "google_web_client_id",
            "facebook_app_id", "facebook_client_token").forEach { key ->
            resValue("string", key, commerceValue(key))
        }
        resValue("string", "facebook_login_protocol_scheme", "fb" + commerceValue("facebook_app_id"))
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Unsigned; no production key in the workspace.
        }
    }
    packaging { jniLibs { useLegacyPackaging = false } }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("jna.library.path", rootProject.file("../core/target/release").absolutePath)
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
            listOf("http.proxyHost", "http.proxyPort", "https.proxyHost", "https.proxyPort", "javax.net.ssl.trustStore").forEach { key ->
                System.getProperty(key)?.let { value -> it.systemProperty(key, value) }
            }
            if (providers.gradleProperty("recordUi").orNull == "true") it.systemProperty("roborazzi.test.record", "true")
            else it.exclude("**/UiReviewTest*")
        }
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation("com.google.android.gms:play-services-location:21.4.0")
    implementation(platform("com.google.firebase:firebase-bom:34.18.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.facebook.android:facebook-login:18.1.3")
    implementation("com.android.billingclient:billing:8.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("net.java.dev.jna:jna:5.17.0@aar")
    implementation("org.maplibre.gl:android-sdk:13.8.1")
    val cameraX = "1.4.2"
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    implementation("androidx.camera:camera-video:$cameraX")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-transformer:1.5.1")
    implementation("androidx.media3:media3-effect:1.5.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testRuntimeOnly("net.java.dev.jna:jna:5.17.0@jar")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.39.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.39.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

val buildRust by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir.parentFile)
    commandLine("bash", "scripts/build-native.sh", "release")
    inputs.files(fileTree("../../core") { exclude("target/**") }, file("../../scripts/build-native.sh"))
    inputs.files(file("../../scripts/env.sh"), file("../../rust-toolchain.toml"), file("../../.cargo/config.toml"))
    outputs.dir("src/main/jniLibs")
    outputs.dir("src/main/java/uniffi")
}
tasks.named("preBuild") { dependsOn(buildRust) }
