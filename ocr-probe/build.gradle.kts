plugins {
    id("com.android.application")
    kotlin("android")
}
android {
    namespace = "com.garmentiva.ocrprobe"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.garmentiva.ocrprobe"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1-experiment"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true } }
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("recognition/candidate-assets/mobile-probe"))
}
dependencies {
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.23.2")
}
