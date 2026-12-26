import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.dailymind.app"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    val localProps = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }

    defaultConfig {
        applicationId = "com.dailymind.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Google Sign-In: the *Web application* OAuth client ID (same value as the backend's
        // GOOGLE_CLIENT_ID). Set `dailymind.googleWebClientId=...apps.googleusercontent.com`
        // in local.properties. Empty = Google sign-in disabled (debug builds fall back to dev sign-in).
        // CI reads it from the DAILYMIND_GOOGLE_WEB_CLIENT_ID environment variable instead.
        val googleWebClientId = localProps.getProperty("dailymind.googleWebClientId")
            ?: System.getenv("DAILYMIND_GOOGLE_WEB_CLIENT_ID") ?: ""
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    // Backend URL, per build type (set in local.properties):
    //  - debug:   `dailymind.apiBaseUrl`. Default is the emulator's view of the Mac (10.0.2.2).
    //             For a phone, use http://localhost:3000/api/v1/ with `adb reverse tcp:3000 tcp:3000`,
    //             or the hosted URL to test against Render.
    //  - release: `dailymind.releaseApiBaseUrl`. Default is the Render service from render.yaml.
    val debugApiBaseUrl = localProps.getProperty("dailymind.apiBaseUrl") ?: "http://10.0.2.2:3000/api/v1/"
    val releaseApiBaseUrl = localProps.getProperty("dailymind.releaseApiBaseUrl")
        ?: "https://dailymind-api.onrender.com/api/v1/"

    // Release signing: local.properties `dailymind.release.*` on a dev machine, or the
    // DAILYMIND_RELEASE_* environment variables in CI. Without them the release APK is unsigned.
    fun releaseProp(key: String, env: String): String? =
        localProps.getProperty("dailymind.release.$key") ?: System.getenv(env)?.takeIf { it.isNotBlank() }
    val releaseStoreFile = releaseProp("storeFile", "DAILYMIND_RELEASE_STORE_FILE")

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = releaseProp("storePassword", "DAILYMIND_RELEASE_STORE_PASSWORD")
                keyAlias = releaseProp("keyAlias", "DAILYMIND_RELEASE_KEY_ALIAS")
                keyPassword = releaseProp("keyPassword", "DAILYMIND_RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugApiBaseUrl\"")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.adaptive)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.play.services.auth)
    implementation(libs.lucide.icons)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
