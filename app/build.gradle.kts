plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

fun getGitVersionName(): String = runCatching {
    val execOutput = providers.exec {
        workingDir = rootDir
        commandLine("git", "describe", "--tags", "--abbrev=0")
        isIgnoreExitValue = true
    }
    val exitCode = execOutput.result.get().exitValue
    val tag = execOutput.standardOutput.asText.get().trim()
    if (exitCode == 0 && tag.isNotEmpty()) tag.removePrefix("v") else "0.1.0-dev"
}.getOrDefault("0.1.0-dev")

fun getGitVersionCode(): Int = runCatching {
    val execOutput = providers.exec {
        workingDir = rootDir
        commandLine("git", "rev-list", "--count", "HEAD")
        isIgnoreExitValue = true
    }
    val exitCode = execOutput.result.get().exitValue
    val count = execOutput.standardOutput.asText.get().trim().toIntOrNull()
    if (exitCode == 0 && count != null && count > 0) count else 1
}.getOrDefault(1)

val keystorePathProvider = providers.environmentVariable("KEYSTORE_PATH")
val keystorePasswordProvider = providers.environmentVariable("KEYSTORE_PASSWORD")
val keyAliasProvider = providers.environmentVariable("KEY_ALIAS")
val keyPasswordProvider = providers.environmentVariable("KEY_PASSWORD")

android {
    namespace = "com.kushaagra.leddmx"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kushaagra.leddmx"
        minSdk = 26
        targetSdk = 37
        versionCode = getGitVersionCode()
        versionName = getGitVersionName()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val keystorePath = keystorePathProvider.orNull
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = keystorePasswordProvider.orNull
                keyAlias = keyAliasProvider.orNull
                keyPassword = keyPasswordProvider.orNull
            }
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    buildTypes {
        release {
            if (!keystorePathProvider.orNull.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            //resValue("string", "app_name", "LedDmx Debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}