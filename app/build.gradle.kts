import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.example.kadzakadrom"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.kadzakadrom"
        minSdk = 24
        targetSdk = 34
        versionCode = 10          // ← увеличивайте на 1 при каждом релизе (для GitHub Actions)
        versionName = "1.9"      // ← отображается пользователю

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        create("release") {
            storeFile = rootProject.file("kad-release.jks")
            storePassword = System.getenv("KAD_STORE_PASSWORD")
                ?: localProps.getProperty("kad.storePassword")
                        ?: error("Укажите KAD_STORE_PASSWORD или kad.storePassword в local.properties")
            keyAlias = System.getenv("KAD_KEY_ALIAS") ?: "kad"
            keyPassword = System.getenv("KAD_KEY_PASSWORD")
                ?: localProps.getProperty("kad.keyPassword")
                        ?: error("Укажите KAD_KEY_PASSWORD или kad.keyPassword в local.properties")
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.androidx.webkit)

    // Firebase BoM & Messaging
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.biometric:biometric:1.1.0")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}