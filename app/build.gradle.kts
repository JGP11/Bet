plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
val firma = System.getenv("KEYSTORE_PATH")
android {
    namespace = "com.bet.app"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.bet.app"
        minSdk = 30
        targetSdk = 37
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "0.1"
    }
    signingConfigs {
        if (firma != null) create("release") {
            storeFile = file(firma)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "bet"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }
    buildTypes { release { signingConfig = signingConfigs.findByName("release") } }
    buildFeatures { compose = true }
}
dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":presentation"))
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.11.0")
}
