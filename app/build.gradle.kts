plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
    id("com.google.gms.google-services")
}

android {
    namespace = "com.medstudy.app"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.medstudy.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 49
        versionName = "1.13.1"
        val mediaBase = providers.gradleProperty("medstudyMediaBaseUrl").orElse("").get().trimEnd('/')
        require(mediaBase.isEmpty() || (mediaBase.startsWith("https://") && !mediaBase.contains('"') && !mediaBase.contains('\\'))) { "HTTPS media base URL required" }
        buildConfigField("String", "MEDIA_BASE_URL", "\"$mediaBase\"")
    }

    signingConfigs.getByName("debug") {
        storeFile = file("../signing/medstudy-debug.keystore")
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }

    androidResources { noCompress += listOf("pdf", "mp4") }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

tasks.matching { it.name == "assembleDebug" || it.name == "assembleRelease" }.configureEach {
    doFirst {
        check(providers.gradleProperty("medstudyMediaBaseUrl").orElse("").get().startsWith("https://")) {
            "Set -PmedstudyMediaBaseUrl=https://YOUR-PUBLIC-MEDIA-HOST after uploading hosting/lessons. Refusing to deliver an APK without working media hosting."
        }
    }
}

dependencies {
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.work:work-testing:2.10.1")
    testImplementation("org.apache.pdfbox:pdfbox:2.0.30")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation(platform("com.google.firebase:firebase-bom:34.3.0"))
    implementation("com.google.firebase:firebase-auth")
    // Sign in with Google through Android's Credential Manager (account picker sheet).
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
}

// KSP may retain byte-identical round staging copies beside final generated Java.
// Compile the final file once; keep round-only or differing files visible so
// missing output or a real conflicting implementation still fails the build.
tasks.withType<org.gradle.api.tasks.compile.JavaCompile>().configureEach {
    exclude {
        val path = it.file.invariantSeparatorsPath
        if (!path.contains("/build/generated/ksp/") || !path.contains("/byRounds/")) false
        else {
            val finalFile = file(path.replace(Regex("/byRounds/[^/]+/"), "/"))
            finalFile.isFile && finalFile.readBytes().contentEquals(it.file.readBytes())
        }
    }
}
