plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.hilt.android)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "dev.sagor.chrono"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "dev.sagor.chrono"
    minSdk = 26
    targetSdk = 36
    versionCode = 3
    versionName = "1.0.3"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  val releaseKeystorePath = providers.environmentVariable("KEYSTORE_PATH").orNull?.trim().orEmpty()
  val releaseKeystorePassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull?.trim().orEmpty()
  val releaseKeyAlias = providers.environmentVariable("KEY_ALIAS").orNull?.trim().orEmpty()
  val releaseKeyPassword = providers.environmentVariable("KEY_PASSWORD").orNull?.trim().orEmpty()
  val hasReleaseSigningEnv = releaseKeystorePath.isNotEmpty() &&
    releaseKeystorePassword.isNotEmpty() &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPassword.isNotEmpty()

  signingConfigs {
    create("release") {
      if (hasReleaseSigningEnv) {
        storeFile = file(releaseKeystorePath)
        storeType = "PKCS12"
        storePassword = releaseKeystorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      }
    }
    create("debugConfig") {
      val localDebugKeystore = file("${rootDir}/debug.keystore")
      if (localDebugKeystore.exists()) {
        storeFile = localDebugKeystore
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      val localDebugKeystore = file("${rootDir}/debug.keystore")
      if (localDebugKeystore.exists()) {
        signingConfig = signingConfigs.getByName("debugConfig")
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

gradle.taskGraph.whenReady {
  val isReleaseBuild = allTasks.any { task ->
    val name = task.name.lowercase()
    name.contains("release") && (
      name.contains("assemble") ||
      name.contains("bundle") ||
      name.contains("package") ||
      name.contains("validatesigning")
    )
  }
  if (isReleaseBuild) {
    val missing = listOf(
      "KEYSTORE_PATH",
      "KEYSTORE_PASSWORD",
      "KEY_ALIAS",
      "KEY_PASSWORD"
    ).filter { System.getenv(it).isNullOrBlank() }

    if (missing.isNotEmpty()) {
      throw GradleException(
        "Release signing failed: missing environment variable(s): ${missing.joinToString(", ")}"
      )
    }

    val keystoreFile = file(System.getenv("KEYSTORE_PATH"))
    if (!keystoreFile.exists() || keystoreFile.length() == 0L) {
      throw GradleException(
        "Release signing failed: KEYSTORE_PATH file does not exist or is empty (${keystoreFile.absolutePath})."
      )
    }
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.appcompat)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)

  // Room (local offline SQLite)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  ksp(libs.androidx.room.compiler)

  // Hilt DI
  implementation(libs.hilt.android)
  ksp(libs.androidx.hilt.compiler)
  ksp(libs.hilt.android.compiler)
  implementation(libs.androidx.hilt.navigation.compose)
  implementation(libs.androidx.hilt.work)

  // Jetpack Glance (App Widgets)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)

  // WorkManager
  implementation(libs.androidx.work.runtime.ktx)

  // Serialization & Coroutines
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)

  // Testing
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
