import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.maps.secrets)
    alias(libs.plugins.google.services)
}

val secrets = Properties()
val secretsFile = rootProject.file("secrets.properties")
if (secretsFile.exists()) {
    secretsFile.inputStream().use { secrets.load(it) }
}

android {
    namespace = "edu.umd.geoguessr"
    compileSdk { version = release(37) }

    defaultConfig {
        // Keep this ID: Firebase and Maps already authorize this application.
        applicationId = "edu.umd.geoguessr"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["MAPS_API_KEY"] = secrets.getProperty("MAPS_API_KEY", "")

        // Existing manual configuration remains a fallback for google-services.json.
        val firebaseSettings = listOf(
            "FIREBASE_APP_ID", "FIREBASE_API_KEY",
            "FIREBASE_PROJECT_ID", "FIREBASE_STORAGE_BUCKET"
        )
        for (key in firebaseSettings) {
            resValue("string", key.lowercase(), secrets.getProperty(key, ""))
        }
    }

    buildFeatures { resValues = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint { abortOnError = true }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.maps)
    implementation(libs.ads)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
