plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mazive.app"
    compileSdk = 34

    // chave fixa (vai no projeto): cada versão nova instala POR CIMA da anterior, sem perder as definições
    signingConfigs {
        create("mazive") {
            storeFile = file("mazive.keystore")
            storePassword = "mazive123"
            keyAlias = "mazive"
            keyPassword = "mazive123"
        }
    }

    defaultConfig {
        applicationId = "com.mazive.app"
        minSdk = 24
        targetSdk = 34
        // o GitHub define estes valores em cada compilação (VERSION_CODE sobe sempre)
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "1.0.0"
        // endereço da nuvem: se for definido no GitHub (NUVEM_URL), o app já vem preenchido
        buildConfigField("String", "NUVEM_URL", "\"" + (System.getenv("NUVEM_URL") ?: "") + "\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("mazive")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("mazive")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
}
