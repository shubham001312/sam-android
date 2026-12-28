import java.util.Properties
plugins {
    id("com.android.application"); id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose"); id("org.jetbrains.kotlin.plugin.serialization")
}
val v = rootProject.file("version").readText().trim().split(" ")   // "CODE NAME"
// Public numbers of the Firebase project, for push messages. Empty: push is off.
val push = Regex("\"(\\w+)\"\\s*:\\s*\"([^\"]*)\"").findAll(rootProject.file("firebase.json").readText()).associate { it.groupValues[1] to it.groupValues[2] }
android {
    namespace = "in.imutechz.sam"
    compileSdk = 36
    defaultConfig { applicationId = "in.imutechz.sam"; minSdk = 24; targetSdk = 35; versionCode = v[0].toInt(); versionName = v[1]; resourceConfigurations += "en"
        for ((k, n) in mapOf("PUSH_PROJECT" to "project_id", "PUSH_APP" to "app_id", "PUSH_KEY" to "api_key", "PUSH_SENDER" to "sender_id")) buildConfigField("String", k, "\"" + (push[n] ?: "") + "\"") }
    buildTypes {
        // Your own server: put samServer=https://your.server in gradle.properties.
        val server = providers.gradleProperty("samServer").getOrElse("https://sam.example.com")
        debug { buildConfigField("String", "ROOMS", "\"$server\"") }
        release { buildConfigField("String", "ROOMS", "\"$server\""); isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "keep.pro") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17; isCoreLibraryDesugaringEnabled = true }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "kotlin-tooling-metadata.json") }
    dependenciesInfo { includeInApk = false }
    lint { checkReleaseBuilds = false }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17); optIn.addAll("androidx.compose.material3.ExperimentalMaterial3Api", "androidx.compose.foundation.ExperimentalFoundationApi", "androidx.compose.foundation.layout.ExperimentalLayoutApi", "androidx.media3.common.util.UnstableApi", "androidx.compose.ui.text.ExperimentalTextApi") } }
dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    val bom = platform("androidx.compose:compose-bom:2025.10.00"); implementation(bom)
    implementation("androidx.compose.foundation:foundation"); implementation("androidx.compose.animation:animation"); implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0"); implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4"); implementation("androidx.lifecycle:lifecycle-process:2.9.4")
    implementation("androidx.media3:media3-exoplayer:1.8.0"); implementation("androidx.media3:media3-exoplayer-hls:1.8.0"); implementation("androidx.media3:media3-session:1.8.0"); implementation("androidx.media3:media3-datasource-okhttp:1.8.0")
    implementation("com.google.firebase:firebase-messaging:25.0.1") { exclude("com.google.firebase", "firebase-analytics") }
    // Hands src/main/baseline-prof.txt to Android on the first start: SAM does not come from the Play Store, which would do that.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.browser:browser:1.9.0"); implementation("androidx.webkit:webkit:1.14.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0"); implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0"); implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
}
