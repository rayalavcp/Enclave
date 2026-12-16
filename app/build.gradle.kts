plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi")
}

// Version from git: every commit on main bumps it, so each published build is newer than the last.
fun git(vararg args: String): String? = runCatching {
    providers.exec { commandLine("git", *args); isIgnoreExitValue = true }.standardOutput.asText.get().trim().ifEmpty { null }
}.getOrNull()
val commitCount = git("rev-list", "--count", "HEAD")?.toIntOrNull() ?: 1
val commitHash = git("rev-parse", "--short=7", "HEAD") ?: "unknown"

// Screenshot previews (Paparazzi 1.3) can't load the Android 16 platform, so preview runs
// (./gradlew recordPaparazziDebug -Ppreviews) compile against Android 15. Real builds use 16.
val previewBuild = providers.gradleProperty("previews").isPresent

android {
    namespace = "io.github.rayalavcp.enclave"
    compileSdk = if (previewBuild) 35 else 36

    defaultConfig {
        applicationId = "io.github.rayalavcp.enclave"
        minSdk = 29          // Android 10: default launcher may toggle work-profile quiet mode
        targetSdk = 36
        versionCode = commitCount
        versionName = "0.2.$commitCount"
        buildConfigField("String", "GIT_COMMIT", "\"$commitHash\"")
        // Where in-app updates come from (the "apk" branch of the GitHub repo).
        buildConfigField("String", "UPDATE_BASE", "\"https://raw.githubusercontent.com/rayalavcp/Enclave/apk/\"")
    }

    // github: the APK on GitHub, which updates itself from there.
    // play: the Google Play version. Play updates it, so it has no updater and no GitHub link.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "true")
        }
        create("play") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
    }

    // Play upload key: kept outside the repository. Set these in ~/.gradle/gradle.properties
    // (or as environment variables): ENCLAVE_UPLOAD_STORE_FILE, ENCLAVE_UPLOAD_STORE_PASSWORD,
    // ENCLAVE_UPLOAD_KEY_ALIAS, ENCLAVE_UPLOAD_KEY_PASSWORD.
    fun secret(name: String): String? = providers.gradleProperty(name).orElse(providers.environmentVariable(name)).orNull
    val uploadStore = secret("ENCLAVE_UPLOAD_STORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (uploadStore != null) create("upload") {
            storeFile = uploadStore
            storePassword = secret("ENCLAVE_UPLOAD_STORE_PASSWORD")
            keyAlias = secret("ENCLAVE_UPLOAD_KEY_ALIAS")
            keyPassword = secret("ENCLAVE_UPLOAD_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (uploadStore != null) signingConfig = signingConfigs.getByName("upload")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
}

// Paparazzi 1.3 (screenshot previews) only knows Android up to 15: render previews as if
// targeting 35. This changes only the preview config file, never the app.
tasks.matching { it.name.startsWith("preparePaparazzi") && it.name.endsWith("Resources") }.configureEach {
    doLast {
        outputs.files.asFileTree.matching { include("**/*.json") }.forEach { f ->
            f.writeText(f.readText().replace(Regex("\"targetSdkVersion\": \"\\d+\""), "\"targetSdkVersion\": \"35\""))
        }
    }
}

// Screenshot tests need the preview setup above; plain test runs skip them.
tasks.withType<Test>().configureEach {
    if (!previewBuild) exclude("**/*ScreenshotTest*")
}
