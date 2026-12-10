plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.sunsetrne.linuxbox"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.sunsetrne.linuxbox"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    // Release signing is only configured when CI provides a keystore; local builds
    // fall back to the debug key so the skeleton always produces an installable APK.
    val keystorePath = System.getenv("LINUXBOX_KEYSTORE")
    signingConfigs {
        if (!keystorePath.isNullOrBlank()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("LINUXBOX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("LINUXBOX_KEY_ALIAS")
                keyPassword = System.getenv("LINUXBOX_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (!keystorePath.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.github.luben:zstd-jni:1.5.6-9")
    implementation("org.apache.commons:commons-compress:1.27.1")
}
