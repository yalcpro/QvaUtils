plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

// Firma de release: solo se activa si existe el keystore y las contraseñas están en variables
// de entorno (KEYSTORE_PATH opcional, STORE_PASSWORD, KEY_PASSWORD). Sin ellas, el APK de
// release se genera sin firmar.
val releaseKeystore = file(System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks")
val hasReleaseSigning =
  releaseKeystore.exists() &&
    !System.getenv("STORE_PASSWORD").isNullOrBlank() &&
    !System.getenv("KEY_PASSWORD").isNullOrBlank()

// Si tienes tu propio debug.keystore en la raíz (ignorado por git) se sigue usando, para que
// las actualizaciones sobre una instalación anterior mantengan la misma firma.
val customDebugKeystore = file("${rootDir}/debug.keystore")

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "cu.qvautils"
    minSdk = 24
    targetSdk = 36
    versionCode = 16
    versionName = "1.9.2"
  }

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = releaseKeystore
        storePassword = System.getenv("STORE_PASSWORD")
        keyAlias = "upload"
        keyPassword = System.getenv("KEY_PASSWORD")
      }
    }
    if (customDebugKeystore.exists()) {
      create("debugConfig") {
        storeFile = customDebugKeystore
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Sin llaves propias, el release se firma con la misma llave debug del repo para que
      // actualice sobre el APK debug (misma firma) y se pueda instalar directamente.
      signingConfig = signingConfigs.findByName("release") ?: signingConfigs.findByName("debugConfig")
    }
    debug {
      if (customDebugKeystore.exists()) {
        signingConfig = signingConfigs.getByName("debugConfig")
      }
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }

  lint {
    // El release se compila en CI sin revisar lint (evita que un aviso bloquee el APK).
    checkReleaseBuilds = false
    abortOnError = false
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  // Versiones explícitas: biometric 1.1.0 trae fragment 1.2.5 y appcompat 1.2.0, que chocan con
  // activity 1.10 / lifecycle 2.8 y pueden cerrar la app al abrirla.
  implementation(libs.androidx.fragment.ktx)
  implementation(libs.androidx.appcompat)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.kotlinx.coroutines.android)

  testImplementation(libs.junit)
}
