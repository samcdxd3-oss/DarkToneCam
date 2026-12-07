plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Firma fija: sin esto, cada compilacion de GitHub genera una clave nueva
// y Android rechaza la actualizacion por "conflicto con un paquete".
val claveFija = file("darktone.keystore")

android {
    namespace = "com.darktone.cam"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.darktone.cam"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "1.2"
    }

    signingConfigs {
        create("fija") {
            if (claveFija.exists()) {
                storeFile = claveFija
                storePassword = "darktone"
                keyAlias = "darktone"
                keyPassword = "darktone"
            }
        }
    }

    buildTypes {
        debug {
            if (claveFija.exists()) signingConfig = signingConfigs.getByName("fija")
        }
        release {
            isMinifyEnabled = false
            if (claveFija.exists()) signingConfig = signingConfigs.getByName("fija")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    val camerax = "1.3.4"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
}
