plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "br.com.ffassistant.shizuku"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.com.ffassistant.shizuku"
        minSdk = 24
        targetSdk = 35
        versionCode = 8
        versionName = "1.9.0"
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
    // API oficial para detectar o serviço Shizuku e solicitar autorização do usuário.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
