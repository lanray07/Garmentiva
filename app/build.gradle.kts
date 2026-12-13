plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}
val candidateSigning = providers.gradleProperty("garmentivaSigning").orNull == "true"
fun signingEnvironment(name: String): String = providers.environmentVariable(name).orNull
    ?.takeIf { it.isNotBlank() } ?: throw GradleException("Missing signing environment variable: $name")

android {
    namespace = "com.garmentiva.app"
    compileSdk = 35
    defaultConfig { applicationId = "com.garmentiva.app"; minSdk = 26; targetSdk = 35; versionCode = 7; versionName = "0.5.0"; testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"; resValue("string", "launcher_name", "Garmentiva"); resValue("string", "presentation_title", "Garmentiva"); resValue("bool", "store_capture", "false") }
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("core/src/test/resources"))
    sourceSets.getByName("main").assets.srcDir("$projectDir/schemas")
    buildFeatures { compose = true }
    bundle { language { enableSplit = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildTypes {
        create("qa") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".qa"
            versionNameSuffix = "-qa"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("debug")
            resValue("string", "launcher_name", "Garmentiva QA")
            resValue("string", "presentation_title", "Garmentiva QA")
            manifestPlaceholders["appAuthRedirectScheme"] = "com.garmentiva.app.qa"
            val latBase = providers.gradleProperty("garmentivaLatBaseUri").orNull ?: ""
            val lwaClient = providers.gradleProperty("garmentivaLwaClientId").orNull ?: ""
            require(latBase.isEmpty() || latBase.matches(Regex("https://garmentiva-billing-lat\\.[a-z0-9-]+\\.workers\\.dev/?")))
            require(lwaClient.isEmpty() || (lwaClient.length <= 100 && lwaClient.matches(Regex("amzn1\\.(application-oa2-client|o2-client|oa2-client)\\.[A-Za-z0-9_-]{1,64}"))))
            resValue("string", "qa_lat_base_uri", latBase)
            resValue("string", "qa_lwa_client_id", lwaClient)
            resValue("bool", "qa_auth_draft_preview", "false")
        }
        create("storePreview") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("debug")
            resValue("string", "launcher_name", "Garmentiva Preview")
            resValue("bool", "store_capture", "true")
        }
        release {
            isMinifyEnabled = false
            if (candidateSigning) {
                signingConfig = signingConfigs.create("garmentivaCandidate") {
                    storeFile = file(signingEnvironment("GARMENTIVA_KEYSTORE_PATH"))
                    require(storeFile!!.isFile) { "Garmentiva signing keystore is unavailable" }
                    storePassword = signingEnvironment("GARMENTIVA_KEYSTORE_PASSWORD")
                    keyAlias = signingEnvironment("GARMENTIVA_KEY_ALIAS")
                    keyPassword = signingEnvironment("GARMENTIVA_KEY_PASSWORD")
                    storeType = "PKCS12"
                }
            }
        }
        create("lat") {
            initWith(getByName("release"))
            isDebuggable = false
            matchingFallbacks += listOf("release")
            versionNameSuffix = "-lat"
            resValue("string", "launcher_name", "Garmentiva LAT")
            resValue("string", "presentation_title", "Garmentiva LAT")
            manifestPlaceholders["appAuthRedirectScheme"] = "com.garmentiva.app"
            val base = providers.gradleProperty("garmentivaCommercialLatBaseUri").orNull ?: ""
            val client = providers.gradleProperty("garmentivaCommercialLwaClientId").orNull ?: ""
            require(base.isEmpty() == client.isEmpty()) { "LAT host and separate public client must be configured together" }
            require(base.isEmpty() || base.matches(Regex("https://garmentiva-billing-lat\\.[a-z0-9-]+\\.workers\\.dev/?")))
            require(client.isEmpty() || (client.length <= 100 && client.matches(Regex("amzn1\\.(application-oa2-client|o2-client|oa2-client)\\.[A-Za-z0-9_-]{1,64}"))))
            require(client != "amzn1.application-oa2-client.46e779fca46e4180bdaa07ec110a111f") { "QA client cannot configure a main-package LAT build" }
            resValue("string", "qa_lat_base_uri", base)
            resValue("string", "qa_lwa_client_id", client)
            resValue("bool", "qa_auth_draft_preview", "false")
            resValue("bool", "commercial_lat", "true")
            // The default evidence build cannot buy. A separately reviewed, expiring
            // exact-owner permit is compiled only into the later controlled LAT build.
            val pilotAccount = providers.gradleProperty("garmentivaLatPilotAccount").orNull ?: ""
            val pilotCustomer = providers.gradleProperty("garmentivaLatPilotCustomerHash").orNull ?: ""
            val pilotExpires = providers.gradleProperty("garmentivaLatPilotExpires").orNull ?: "0"
            val pilot = pilotAccount.isNotEmpty() || pilotCustomer.isNotEmpty() || pilotExpires != "0"
            if (pilot) {
                require(base.isNotEmpty() && client.isNotEmpty() && pilotAccount.matches(Regex("[a-f0-9]{64}")) &&
                    pilotCustomer.matches(Regex("[a-f0-9]{64}"))) { "Complete reviewed LAT owner permit required" }
                val remaining = (pilotExpires.toLongOrNull() ?: 0) - System.currentTimeMillis() / 1000
                require(remaining in 1..604800) { "LAT pilot permit must expire within seven days" }
            }
            resValue("bool", "billing_checkout_enabled", pilot.toString())
            resValue("string", "billing_pilot_account", pilotAccount)
            resValue("string", "billing_pilot_customer_hash", pilotCustomer)
            resValue("string", "billing_pilot_expires", pilotExpires)
        }
    }
    sourceSets.getByName("lat").apply {
        java.srcDir("src/qa/java")
        res.setSrcDirs(listOf(rootProject.file("localization/lat-res"), rootProject.file("localization/report-res"), rootProject.file("localization/backup-res"), rootProject.file("localization/billing-res")))
        assets.srcDir("src/qa/assets")
        // All 17 draft interfaces are included for LAT review, not certified for launch.
    }
    listOf("debug", "release", "storePreview").forEach {
        sourceSets.getByName(it).java.srcDir("src/billingDisabled/java")
    }
    val storeCapture = providers.gradleProperty("storeCapture").orNull == "true"
    val latTesting = providers.gradleProperty("commercialLatTesting").orNull == "true"
    require(!latTesting || (!storeCapture && providers.gradleProperty("amazonSandboxTesting").orNull != "true" &&
        providers.gradleProperty("amazonLiveAuthTesting").orNull != "true" && providers.gradleProperty("translationPreview").orNull != "true")) {
        "Signed main-package LAT checks must remain separate from QA fixtures"
    }
    testBuildType = if (latTesting) "lat" else if (storeCapture) "storePreview" else "qa"
    if (latTesting) sourceSets.getByName("androidTest").java.srcDir("src/latValidationAndroidTest/java")
    if (providers.gradleProperty("privateBackupValidation").orNull == "true") {
        require(!latTesting && !storeCapture && providers.gradleProperty("amazonSandboxTesting").orNull != "true" && providers.gradleProperty("amazonLiveAuthTesting").orNull != "true") {
            "Private backup rehearsal requires the isolated QA target without authentication or checkout fixtures"
        }
        sourceSets.getByName("androidTest").java.srcDir("src/privateBackupAndroidTest/java")
    }
    if (!storeCapture && !latTesting) sourceSets.getByName("androidTest").java.srcDir("src/qaBillingAndroidTest/java")
    if (!storeCapture) sourceSets.getByName("androidTest").java.srcDir("src/testerSignInAndroidTest/java")
    if (storeCapture) sourceSets.getByName("androidTest").java.srcDir("src/storeCaptureAndroidTest/java")
    if (providers.gradleProperty("voiceValidation").orNull == "true") {
        require(!storeCapture) { "Voice capability probes require isolated QA" }
        sourceSets.getByName("androidTest").java.srcDir("src/voiceValidationAndroidTest/java")
    }
    val translationPreview = providers.gradleProperty("translationPreview").orNull == "true"
    if (translationPreview) {
        require(!storeCapture) { "Translation drafts must not enter store captures" }
        sourceSets.getByName("qa").res.srcDir(rootProject.file("localization/drafts/res"))
        sourceSets.getByName("qa").res.srcDir(rootProject.file("localization/qa-auth-res"))
        sourceSets.getByName("qa").res.srcDir(rootProject.file("localization/report-res"))
        sourceSets.getByName("qa").res.srcDir(rootProject.file("localization/backup-res"))
        buildTypes.getByName("qa").resValue("bool", "qa_auth_draft_preview", "true")
        sourceSets.getByName("androidTest").java.srcDir("src/translationPreviewAndroidTest/java")
    }
    if (providers.gradleProperty("amazonSandboxTesting").orNull == "true") {
        require(!storeCapture) { "Sandbox checks require isolated QA" }
        sourceSets.getByName("androidTest").java.srcDir("src/amazonSandboxAndroidTest/java")
    }
    if (providers.gradleProperty("amazonLiveAuthTesting").orNull == "true") {
        require(!storeCapture && !translationPreview && providers.gradleProperty("amazonSandboxTesting").orNull != "true") {
            "Live identity checks require isolated QA without store captures or sandbox billing fixtures"
        }
        sourceSets.getByName("androidTest").java.srcDir("src/liveAuthAndroidTest/java")
    }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(project(":core"))
    "qaImplementation"(project(":amazon-iap"))
    "qaImplementation"("net.openid:appauth:0.11.1")
    "latImplementation"(project(":amazon-iap"))
    "latImplementation"("net.openid:appauth:0.11.1")
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    "qaImplementation"("androidx.compose.ui:ui-tooling")
    "storePreviewImplementation"("androidx.compose.ui:ui-tooling")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.core:core-ktx:1.15.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    "qaImplementation"("androidx.compose.ui:ui-test-manifest")
    "storePreviewImplementation"("androidx.compose.ui:ui-test-manifest")
}
