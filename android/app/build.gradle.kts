plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("app.cash.paparazzi")
}

// Release builds pass -PappVersion=2.0.0 (from the git tag); local builds are 0.0.0.
val appVersion = ((project.findProperty("appVersion") as String?) ?: "0.0.0").trimStart('v')
val baseVersionCode = (appVersion.split('.', '-').map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0))
    .let { maxOf(1, it[0] * 10000 + it[1] * 100 + it[2]) }

android {
    namespace = "me.watchy.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "me.watchy.tv"
        minSdk = 23
        targetSdk = 35
        versionCode = baseVersionCode
        versionName = appVersion
        // Where the app signs in and where it looks for updates. No key is built in.
        // AUTH_ORIGIN: sign-in v2 (device code, password, refresh, sign out). AUTH_URL: the v1 fallback.
        val authOrigin = ((project.findProperty("authOrigin") as String?) ?: "https://key.zuxi.me").trimEnd('/')
        val authUrl = (project.findProperty("authUrl") as String?) ?: "https://key.zuxi.me/auth/key"
        val updateRepo = (project.findProperty("updateRepo") as String?) ?: "htv-watchy/watchy-tv"
        buildConfigField("String", "AUTH_ORIGIN", "\"$authOrigin\"")
        buildConfigField("String", "AUTH_URL", "\"$authUrl\"")
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    // A fixed signing key is required so updates install over the previous version.
    // CI provides it via environment variables; local builds fall back to the debug key.
    val ks = System.getenv("ANDROID_KEYSTORE_FILE")
    signingConfigs {
        if (ks != null) create("release") {
            storeFile = file(ks)
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            // An unset GitHub secret arrives as "", so treat empty like missing.
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")?.takeIf { it.isNotEmpty() } ?: "watchy"
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")?.takeIf { it.isNotEmpty() }
                ?: System.getenv("ANDROID_KEYSTORE_PASSWORD")
        }
    }

    buildFeatures { buildConfig = true }
    // Team logos, provider logos and matchup art come from the website's public/ folder.
    sourceSets["main"].assets.srcDir(rootProject.file("../public"))
    lint { checkReleaseBuilds = false }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        // Google Play build (bundlePlay -> .aab). Same key and code as release, but Play forbids
        // self-updates from outside Play: an empty UPDATE_REPO turns Updater off, and
        // src/play/AndroidManifest.xml drops REQUEST_INSTALL_PACKAGES and makes leanback required (TV only).
        create("play") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            buildConfigField("String", "UPDATE_REPO", "\"\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// Google Play build. The GitHub APK (release) keeps me.watchy.tv, minSdk 23 and plain version codes.
// - minSdk 24: Play's automatic protection needs it.
// - applicationId tech.fenna.watchy: the TV app ships in the same Play listing as the phone app
//   (Android TV form factor track), so it must use the listing's package name.
// - versionCode + PLAY_TV_VERSION_OFFSET: one package means one versionCode space shared with the
//   phone app, so the TV codes live in their own range far above the phone's (2.0.1 -> 1000020001).
val playTvVersionOffset = 1_000_000_000
androidComponents {
    beforeVariants(selector().withBuildType("play")) { it.minSdk = 24 }
    onVariants(selector().withBuildType("play")) { variant ->
        variant.applicationId.set("tech.fenna.watchy")
        variant.outputs.forEach { it.versionCode.set(baseVersionCode + playTvVersionOffset) }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
}
