plugins { id("com.android.library") }
android {
    namespace = "com.bet.data"
    compileSdk = 37
    defaultConfig { minSdk = 30 }
}
dependencies { implementation(project(":domain")) }
