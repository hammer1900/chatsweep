// build.gradle.kts (app)

import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.cleansweep"
    compileSdk = 36

    kotlin {
        jvmToolchain(17)
    }
    signingConfigs {
        // Signing material lives outside the repo, in
        // ~/.android/chatsweep-signing.properties (chmod 600). F-Droid builds
        // without it; a local release build needs it.
        val signingProps = Properties().apply {
            val file = File(System.getProperty("user.home"), ".android/chatsweep-signing.properties")
            if (file.isFile) file.inputStream().use { load(it) }
        }
        val storePath = signingProps.getProperty("storeFile")
        if (storePath != null) {
            create("release") {
                storeFile = File(storePath)
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    sourceSets {
        getByName("main").java.srcDirs("src/main/java")
    }

    defaultConfig {
        applicationId = "io.github.hammer1900.chatsweep"
        minSdk = 30
        targetSdk = 36
        versionCode = 11
        versionName = "0.9.8"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            // Dev builds install alongside the signed release instead of
            // colliding with it: different id, different signature.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            resources.excludes.add("META-INF/AL2.0")
            resources.excludes.add("META-INF/LGPL2.1")
            resources.excludes.add("META-INF/DEPENDENCIES")
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val appName = "chatsweep"
            val versionName = output.versionName.get()
            val buildType = variant.buildType

            (output as? com.android.build.api.variant.impl.VariantOutputImpl)?.outputFileName?.set(
                "$appName-v$versionName-$buildType.apk"
            )
        }
    }
}

// Configure Kotlin compiler to output more warnings
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        // Enable reporting of unused code for optimization purposes
        freeCompilerArgs.add("-Xreport-unused-for-optimization")
        // Enable all Kotlin compiler lint warnings
        freeCompilerArgs.add("-Xlint:all")
    }
}




dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.01.01")

    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.12.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.media3:media3-exoplayer:1.9.2")
    implementation("androidx.media3:media3-ui:1.9.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
