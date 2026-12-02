import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Credenciales de la API de la CNE: viven en local.properties (que git ignora), nunca en el código.
//   cne.email=...
//   cne.password=...
val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}

fun literalBuildConfig(clave: String): String {
    val valor = propiedadesLocales.getProperty(clave, "").trim()
    return "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
    namespace = "com.teqmed.teqruta"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.teqmed.teqruta"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "CNE_EMAIL", literalBuildConfig("cne.email"))
        buildConfigField("String", "CNE_PASSWORD", literalBuildConfig("cne.password"))
    }

    // Firma del APK de release (EP4). La llave y sus claves van en el repositorio a propósito, porque la
    // pauta pide entregarlas; en una app real nunca se publicarían.
    signingConfigs {
        create("release") {
            storeFile = rootProject.file("keystore/teqruta-release.jks")
            storePassword = "teqruta2026"
            keyAlias = "teqruta"
            keyPassword = "teqruta2026"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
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
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.play.services.location)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}