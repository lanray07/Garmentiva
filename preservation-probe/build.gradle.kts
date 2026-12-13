plugins { id("com.android.application") }
android {
    namespace = "com.garmentiva.preservation"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.garmentiva.preservation.probe"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0-inventory-only"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
