plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
val appVersion = "1.14.$runNumber"

// Fichier produit : Horloge-<version>-debug.apk
base { archivesName.set("Horloge-$appVersion") }

// Clé de signature : jamais dans le dépôt (public). La CI la reconstitue depuis les secrets GitHub
// SIGNING_KEYSTORE_B64 et SIGNING_PASSWORD (voir README). Sans elle : clé de test, APK non installable par-dessus.
val signingFile = file("signing.jks")
val signingPassword = System.getenv("SIGNING_PASSWORD")

android {
    namespace = "fr.reveil.app"
    compileSdk = 35

    signingConfigs {
        // Clé FIXE (indispensable pour pouvoir mettre à jour l'appli sans la désinstaller).
        create("fixed") {
            storeFile = signingFile
            storePassword = signingPassword
            keyAlias = "horloge"
            keyPassword = signingPassword
        }
    }

    defaultConfig {
        applicationId = "fr.reveil.app"
        minSdk = 27
        targetSdk = 35
        versionCode = maxOf(10, runNumber + 10)
        versionName = appVersion
    }

    buildTypes {
        debug { if (signingFile.exists()) signingConfig = signingConfigs.getByName("fixed") }
        release {
            isMinifyEnabled = false
            if (signingFile.exists()) signingConfig = signingConfigs.getByName("fixed")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
}
