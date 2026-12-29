import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.dagger.hilt.android")
    id("kotlin-parcelize")
    id("kotlin-kapt")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun configProp(propKey: String, envKey: String, defaultValue: String): String {
    val fromGradle = (project.findProperty(propKey) as? String)?.trim()
    if (!fromGradle.isNullOrEmpty()) return fromGradle
    val fromLocal = localProps.getProperty(propKey)?.trim()
    if (!fromLocal.isNullOrEmpty()) return fromLocal
    val fromEnv = System.getenv(envKey)?.trim()
    if (!fromEnv.isNullOrEmpty()) return fromEnv
    return defaultValue
}

fun asBuildConfigString(value: String): String {
    val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
    return "\"$escaped\""
}

val emulatorApiBaseUrl = configProp("emulator.api.base.url", "EMULATOR_API_BASE_URL", "http://10.0.2.2:3001/")
val deviceApiBaseUrl = configProp("device.api.base.url", "DEVICE_API_BASE_URL", "http://127.0.0.1:3001/")
val releaseApiBaseUrl = configProp("release.api.base.url", "RELEASE_API_BASE_URL", "https://api.thefutureyou.app/")
val debugApiBaseUrl = configProp("api.base.url", "API_BASE_URL", emulatorApiBaseUrl)
val supabaseUrl = configProp("supabase.url", "SUPABASE_URL", "")
val supabaseAnonKey = configProp("supabase.anon.key", "SUPABASE_ANON_KEY", "")
val googleWebClientId = configProp("google.web.client.id", "GOOGLE_WEB_CLIENT_ID", "")

android {
    namespace = "com.yash.futureyou"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.yash.futureyou"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        buildConfigField("String", "EMULATOR_API_BASE_URL", asBuildConfigString(emulatorApiBaseUrl))
        buildConfigField("String", "DEVICE_API_BASE_URL", asBuildConfigString(deviceApiBaseUrl))
        buildConfigField("String", "SUPABASE_URL", asBuildConfigString(supabaseUrl))
        buildConfigField("String", "SUPABASE_ANON_KEY", asBuildConfigString(supabaseAnonKey))
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", asBuildConfigString(googleWebClientId))
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("KEYSTORE_PATH") ?: ""
            val storePass = System.getenv("KEYSTORE_PASSWORD") ?: ""
            val keyAliasEnv = System.getenv("KEY_ALIAS") ?: ""
            val keyPass = System.getenv("KEY_PASSWORD") ?: ""
            if (storePath.isNotBlank() && storePass.isNotBlank() && keyAliasEnv.isNotBlank() && keyPass.isNotBlank()) {
                storeFile = file(storePath)
                storePassword = storePass
                keyAlias = keyAliasEnv
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("String", "API_BASE_URL", asBuildConfigString(releaseApiBaseUrl))
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val storePath = System.getenv("KEYSTORE_PATH") ?: ""
            if (storePath.isNotBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            buildConfigField("String", "API_BASE_URL", asBuildConfigString(debugApiBaseUrl))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    packaging {
        resources {
            excludes += listOf(
                "META-INF/AL2.0",
                "META-INF/LICENSE",
                "META-INF/NOTICE",
                "META-INF/DEPENDENCIES"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        viewBinding = true
    }

    sourceSets {
        getByName("test") {
            resources.srcDir("src/main/assets")
        }
    }

    testOptions {
        unitTests {
            // Avoid "Method getMainLooper in android.os.Looper not mocked" when
            // kotlinx-coroutines initializes Dispatchers.Main in JVM unit tests.
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    val activityVersion = "1.9.0"
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    // 2.8.5 is the newest lifecycle compatible with compileSdk 34 + Compose 1.6.x and is
    // required by Rive 11 for androidx.lifecycle.compose.LocalLifecycleOwner.
    val lifecycleVersion = "2.8.5"
    val navigationVersion = "2.7.7"
    val roomVersion = "2.6.1"
    val hiltVersion = "2.50"
    val datastoreVersion = "1.1.1"
    val workVersion = "2.9.0"
    val media3Version = "1.4.0"
    val credentialsVersion = "1.3.0"
    val googleIdVersion = "1.1.1"
    val cameraXVersion = "1.4.2"

    implementation(composeBom)
    implementation("androidx.activity:activity-compose:$activityVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:$lifecycleVersion")
    implementation("androidx.navigation:navigation-compose:$navigationVersion")
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")
    implementation("androidx.datastore:datastore-preferences:$datastoreVersion")
    implementation("androidx.work:work-runtime-ktx:$workVersion")
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")

    // Material 3 & Icons
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.material:material-icons-extended")

    // Hilt
    implementation("com.google.dagger:hilt-android:$hiltVersion")
    kapt("com.google.dagger:hilt-compiler:$hiltVersion")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Networking (Backend / Supabase hybrid integration)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Google Credential Manager (native Google Sign-In -> Supabase ID token)
    implementation("androidx.credentials:credentials:$credentialsVersion")
    implementation("androidx.credentials:credentials-play-services-auth:$credentialsVersion")
    implementation("com.google.android.libraries.identity.googleid:googleid:$googleIdVersion")

    // CameraX (live mirror & local video take capture for Play Mode)
    implementation("androidx.camera:camera-core:$cameraXVersion")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")
    implementation("androidx.camera:camera-video:$cameraXVersion")

    // Coil for images
    implementation("io.coil-kt:coil-compose:2.5.0")

    // Rive companion runtime (Noor; Canvas fallback when no .riv is bundled).
    // 11.17.0 requires compileSdk 35 / AGP 8.6+ (Compose BOM 2025.11.01, core-ktx 1.17.0,
    // lifecycle 2.9.4). 11.8.0 is the newest 11.x release built against Compose BOM 2023.10.00
    // while exposing the same Compose API (rememberRiveWorkerOrNull, rememberRiveFile,
    // rememberArtboard, rememberStateMachine, Rive). All 11.x artifacts still declare
    // core-ktx 1.17.0 / lifecycle 2.9.4, so pin those transitive AndroidX libraries to the
    // newest compileSdk 34-compatible releases below.
    implementation("app.rive:rive-android:11.8.0")
    constraints {
        implementation("androidx.core:core-ktx:1.13.1") {
            version { strictly("1.13.1") }
        }
        implementation("androidx.core:core:1.13.1") {
            version { strictly("1.13.1") }
        }
        implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5") {
            version { strictly("2.8.5") }
        }
        implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5") {
            version { strictly("2.8.5") }
        }
    }

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-tooling-preview")
}
