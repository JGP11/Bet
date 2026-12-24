plugins { id("com.android.library") }
android {
    namespace = "com.bet.data"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig { minSdk = 30 }
}
dependencies { implementation(project(":domain")) }
