import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.ktfmt)
}

ktfmt { googleStyle() }

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
  Properties().apply {
    if (keystorePropertiesFile.exists()) {
      keystorePropertiesFile.inputStream().use { load(it) }
    }
  }
val releaseKeystore =
  keystoreProperties.getProperty("storeFile")?.let { rootProject.file(it) }?.takeIf { it.exists() }

android {
  namespace = "com.qianxu.copyimage"
  compileSdk = 37

  defaultConfig {
    applicationId = "com.qianxu.copyimage"
    minSdk = 30
    targetSdk = 37
    versionCode = 9
    versionName = "2.2.1"
  }

  signingConfigs {
    releaseKeystore?.let { keystore ->
      create("release") {
        storeFile = keystore
        storePassword = keystoreProperties.getProperty("storePassword")
        keyAlias = keystoreProperties.getProperty("keyAlias")
        keyPassword = keystoreProperties.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      if (releaseKeystore != null) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
  }
  splits {
    abi {
      isEnable = true
      reset()
      include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
      isUniversalApk = false
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures { compose = true }
}

base { archivesName = "CopyImage-v${android.defaultConfig.versionName}" }

kotlin { jvmToolchain(17) }

dependencies {
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.ui)
  implementation(libs.androidx.ui.graphics)
  implementation(libs.androidx.material3)
  implementation(libs.coil.compose)
}
