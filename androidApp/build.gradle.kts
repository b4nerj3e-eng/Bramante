/*
 * Copyright 2026 Sasikanth Miriyampalli
 *
 * Licensed under the GPL, Version 3.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.gnu.org/licenses/gpl-3.0.en.html
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

import org.gradle.kotlin.dsl.android

/*
 * Copyright 2023 Sasikanth Miriyampalli
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
@Suppress("DSL_SCOPE_VIOLATION")
plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose)
  alias(libs.plugins.ksp)
  alias(libs.plugins.bugsnag)
  alias(libs.plugins.kotlin.compose)
}

android {
  compileSdk {
    version =
      release(libs.versions.android.sdk.compile.get().toInt()) {
        minorApiLevel = libs.versions.android.sdk.minor.get().toInt()
      }
  }
  namespace = "dev.sasikanth.rss.reader"

  defaultConfig {
    applicationId = "dev.bramante.reader"
    minSdk = libs.versions.android.sdk.min.get().toInt()
    targetSdk = libs.versions.android.sdk.target.get().toInt()

    // Bramante solo se usa en móviles de 64 bits: evita empaquetar las librerías nativas de
    // ML Kit para las demás arquitecturas, que duplicaban el tamaño de la APK.
    ndk { abiFilters += "arm64-v8a" }

    val keyBugsnagAPIKey = "BUGSNAG_API_KEY"
    manifestPlaceholders[keyBugsnagAPIKey] = System.getenv(keyBugsnagAPIKey).orEmpty()

    versionCode =
      if (project.properties["VERSION_CODE"] != null) {
        (project.properties["VERSION_CODE"] as String).toInt()
      } else {
        1
      }

    versionName =
      if (project.properties["VERSION_NAME"] != null) {
        project.properties["VERSION_NAME"] as String
      } else {
        "1.0.0"
      }

    manifestPlaceholders["enableDebugSettings"] = "false"
    buildConfigField("boolean", "ENABLE_DEBUG_SETTINGS", "false")
  }

  flavorDimensions += "version"
  productFlavors {
    create("full") { dimension = "version" }
    create("foss") {
      dimension = "version"
      versionNameSuffix = "-FOSS"
    }
  }

  compileOptions { isCoreLibraryDesugaringEnabled = true }

  signingConfigs {
    val bramanteKeystore = System.getenv("BRAMANTE_KEYSTORE_FILE")
    if (!bramanteKeystore.isNullOrBlank()) {
      create("bramante") {
        storeFile = file(bramanteKeystore)
        storePassword = System.getenv("BRAMANTE_KEYSTORE_PASSWORD")
        keyAlias = "bramante"
        keyPassword = System.getenv("BRAMANTE_KEYSTORE_PASSWORD")
      }
    }
    create("release") {
      storeFile = file("$rootDir/release/reader.jks")
      storePassword = "${project.properties["READER_KEYSTORE_PASSWORD"]}"
      keyAlias = "reader_alias"
      keyPassword = "${project.properties["READER_KEY_PASSWORD"]}"
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig =
        signingConfigs.findByName("bramante")
          ?: if (project.properties["READER_KEYSTORE_PASSWORD"] != null) {
            signingConfigs.getByName("release")
          } else {
            signingConfigs.getByName("debug")
          }

      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    debug {
      applicationIdSuffix = ".debug"
      manifestPlaceholders["enableDebugSettings"] = "true"
      buildConfigField("boolean", "ENABLE_DEBUG_SETTINGS", "true")
    }
    create("staging") {
      initWith(getByName("release"))
      signingConfig = signingConfigs.getByName("debug")
      applicationIdSuffix = ".staging"
      matchingFallbacks += listOf("release")
      isProfileable = true
      manifestPlaceholders["enableDebugSettings"] = "true"
      buildConfigField("boolean", "ENABLE_DEBUG_SETTINGS", "true")
    }
  }

  packaging {
    resources { excludes.add("/META-INF/{AL2.0,LGPL2.1}") }
    if (project.findProperty("twine.isFoss")?.toString()?.toBoolean() == true) {
      jniLibs { keepDebugSymbols.add("**/*.so") }
    }
  }

  buildFeatures { buildConfig = true }

  lint { baseline = file("lint-baseline.xml") }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }
}

bugsnag {
  variantFilter {
    if (
      name.contains("debug", ignoreCase = true) ||
        name.contains("staging", ignoreCase = true) ||
        name.contains("foss", ignoreCase = true)
    ) {
      setEnabled(false)
    }
  }
}

dependencies {
  debugImplementation(libs.compose.ui.tooling)
  debugImplementation(libs.leakcanary)

  implementation(project(":shared"))
  api(project(":core:data"))
  implementation(libs.kotlininject.runtime)
  ksp(libs.kotlininject.compiler)
  implementation(libs.androidx.work)
  coreLibraryDesugaring(libs.desugarJdk)
  implementation(libs.kotlinx.datetime)
  "fullImplementation"(libs.bugsnag)
  "fullImplementation"(libs.purchases.core)
  implementation(libs.glance)
  implementation(libs.glance.material3)
  implementation(libs.kotlinx.immutable.collections)
  implementation(libs.filekit.core)
  implementation(libs.filekit.dialogs)
  implementation(libs.jetbrains.navigation3.ui)
}
