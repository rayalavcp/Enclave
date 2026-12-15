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

android {
    namespace = "io.github.rayalavcp.enclave"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.rayalavcp.enclave"
        minSdk = 29          // Android 10: default launcher may toggle work-profile quiet mode
        targetSdk = 35
        versionCode = commitCount
        versionName = "0.2.$commitCount"
        buildConfigField("String", "GIT_COMMIT", "\"$commitHash\"")
        // Where in-app updates come from (the "apk" branch of the GitHub repo).
        buildConfigField("String", "UPDATE_BASE", "\"https://raw.githubusercontent.com/rayalavcp/Enclave/apk/\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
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
