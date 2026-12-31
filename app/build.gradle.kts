import java.io.FileInputStream
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}
val envStoreFile = System.getenv("LOKALLM_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val envStorePassword = System.getenv("LOKALLM_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
val envKeyAlias = System.getenv("LOKALLM_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val envKeyPassword = System.getenv("LOKALLM_KEY_PASSWORD")?.takeIf { it.isNotBlank() }

val releaseStoreFile = envStoreFile ?: keystoreProperties.getProperty("storeFile")
val releaseStorePassword = envStorePassword ?: keystoreProperties.getProperty("storePassword")
val releaseKeyAlias = envKeyAlias ?: keystoreProperties.getProperty("keyAlias")
val releaseKeyPassword = envKeyPassword ?: keystoreProperties.getProperty("keyPassword")

val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank() &&
    file(releaseStoreFile).exists()

val allowDebugSigning = System.getenv("LOKALLM_ALLOW_DEBUG_SIGNING") == "true" ||
    providers.gradleProperty("lokallmAllowDebugSigning").orNull == "true"

val requestedVersionName = providers.gradleProperty("lokallmVersionName").orNull
val requestedVersionCode = providers.gradleProperty("lokallmVersionCode").orNull?.toIntOrNull()

android {
    namespace = "id.lokallm.studio"
    compileSdk = 34

    defaultConfig {
        applicationId = "id.lokallm.studio"
        minSdk = 26
        targetSdk = 34
        versionCode = requestedVersionCode ?: 5
        versionName = requestedVersionName ?: "0.2.1"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = when {
                hasReleaseSigning -> signingConfigs.getByName("release")
                allowDebugSigning -> signingConfigs.getByName("debug")
                else -> null
            }
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("io.github.ljcamargo:llamacpp-kotlin:0.5.3")
    implementation("com.github.mwiede:jsch:2.28.10")
}
