import java.util.Locale
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  `kotlin-dsl`
  alias(libs.plugins.ksp)
}

group = "com.quran.labs.androidquran.buildlogic"

dependencies {
  compileOnly(libs.android.gradlePlugin)
  compileOnly(libs.kotlin.gradlePlugin)
  compileOnly(libs.compose.compiler.gradlePlugin)
  compileOnly(libs.sqldelight.gradlePlugin)
  compileOnly(libs.ksp.gradlePlugin)
  implementation(libs.moshi)
  ksp(libs.moshi.codegen)
  implementation(libs.kotlinpoet)
  implementation(files(libs.javaClass.superclass.protectionDomain.codeSource.location))
}

java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_17)
  }
}

gradlePlugin {
  plugins {
    register("qariCatalog") {
      id = "quran.qari-catalog"
      implementationClass = "QariCatalogPlugin"
    }

    register("androidApplication") {
      id = "quran.android.application"
      implementationClass = "AndroidApplicationConventionPlugin"
    }

    register("androidLibrary") {
      id = "quran.android.library.android"
      implementationClass = "AndroidLibraryConventionPlugin"
    }

    register("androidComposeLibrary") {
      id = "quran.android.library.compose"
      implementationClass = "AndroidLibraryComposeConventionPlugin"
    }

    register("kotlinLibrary") {
      id = "quran.android.library"
      implementationClass = "KotlinLibraryConventionPlugin"
    }
  }
}

// Tasnim: Moshi's KSP and the qari catalog's KotlinPoet run inside the Gradle daemon and format
// numbers with its default locale. On a machine set to Arabic they wrote Arabic-Indic digits
// (`buildString(٣٨)`) and the generated code didn't compile; the build cache then kept serving
// that broken output. Pin the locale for code generation, and make it part of the KSP cache key
// so outputs cached under another locale are never reused.
Locale.setDefault(Locale.US)
tasks.matching { it.name.startsWith("ksp") }.configureEach {
  inputs.property("generatedCodeLocale", Locale.getDefault().toLanguageTag())
}
