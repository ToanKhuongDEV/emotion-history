import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("kotlin-kapt")
}

val localProperties = Properties().apply {
    val localPropsFile = rootProject.file("local.properties")
    if (localPropsFile.exists()) {
        load(localPropsFile.inputStream())
    }
}

android {
    namespace = "com.emotiondiary"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.emotiondiary"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String",
            "GEMINI_API_KEY",
            "\"${localProperties.getProperty("GEMINI_API_KEY", "")}\""
        )
        // Comma-separated keys: GEMINI_API_KEYS=key1,key2,key3
        // Falls back to single GEMINI_API_KEY for backward compatibility
        val multiKeys = localProperties.getProperty("GEMINI_API_KEYS")
            ?: localProperties.getProperty("GEMINI_API_KEY", "")
        buildConfigField("String", "GEMINI_API_KEYS", "\"$multiKeys\"")

        // PhoBERT API server config — đổi trong local.properties
        // Emulator: PHOBERT_API_HOST=10.0.2.2
        // Device thật (WiFi): PHOBERT_API_HOST=192.168.x.x
        val phoBertHost = localProperties.getProperty("PHOBERT_API_HOST", "10.0.2.2")
        val phoBertPort = localProperties.getProperty("PHOBERT_API_PORT", "8000")
        buildConfigField("String", "PHOBERT_API_HOST", "\"$phoBertHost\"")
        buildConfigField("String", "PHOBERT_API_PORT", "\"$phoBertPort\"")

        // OpenRouter API key — primary AI provider (free models)
        val openRouterKey = localProperties.getProperty("OPENROUTER_API_KEY", "")
        buildConfigField("String", "OPENROUTER_API_KEY", "\"$openRouterKey\"")

    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)

    // Room
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    kapt("androidx.room:room-compiler:2.7.1")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    // Lifecycle — ViewModel + LiveData
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.9.0")

    // UI
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")

    // WorkManager (for Phase 5 reminders — declared now)
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    // Network: Retrofit + OkHttp + Gson (for Phase 3 Gemini REST — declared now)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")

    // MPAndroidChart (for Phase 5 statistics — declared now)
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")

    // AndroidX Preference — required by SettingsActivity (PreferenceManager)
    implementation("androidx.preference:preference-ktx:1.2.1")

    // Testing
    testImplementation(libs.junit)
    testImplementation("androidx.room:room-testing:2.7.1")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
