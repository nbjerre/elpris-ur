plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dk.kartoffel.elpris"
    compileSdk = 35

    defaultConfig {
        applicationId = "dk.kartoffel.elpris"
        minSdk = 30
        targetSdk = 34
        versionCode = 8
        versionName = "1.7"
    }

    // Egen nøgle (kartoffel.keystore), hvis den findes, så nye versioner kan installeres oven i den gamle.
    // Uden nøglen bygges med Androids almindelige test-nøgle.
    val noegle = rootProject.file("kartoffel.keystore")
    signingConfigs {
        if (noegle.exists()) create("kartoffel") {
            storeFile = noegle
            storePassword = "kartoffel"
            keyAlias = "kartoffel"
            keyPassword = "kartoffel"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("kartoffel") ?: signingConfigs.getByName("debug")
        }
        debug {
            signingConfigs.findByName("kartoffel")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.2.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
