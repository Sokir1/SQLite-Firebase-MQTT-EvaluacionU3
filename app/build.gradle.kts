plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example.sqlite"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.sqlite"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.play.services.code.scanner)   // RF-20: escáner de códigos de barras
    implementation(libs.play.services.location)       // RF-25: ubicación del dispositivo

    // Unidad III: Firebase Realtime Database + Protocolo MQTT (Eclipse Paho v3)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.database)
    implementation(libs.paho.mqtt)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
