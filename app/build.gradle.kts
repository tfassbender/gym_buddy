import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// --- Version -----------------------------------------------------------------------------------
// Keep in sync with wear/build.gradle.kts. versionCode = MAJOR * 10000 + MINOR * 100 + PATCH.
val appVersion = "1.1.0"
val appVersionCode = appVersion.split(".").map(String::toInt).let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "minor and patch must be < 100" }
    major * 10_000 + minor * 100 + patch
}

// --- Release signing -----------------------------------------------------------------------------
// signing/keystore.properties is gitignored. Phone and watch app must use the same key, otherwise the
// Data Layer does not connect them. Without the file the release build is unsigned.
val releaseSigningFile = rootProject.file("signing/keystore.properties")
val releaseSigning = releaseSigningFile.takeIf { it.exists() }?.let { file ->
    Properties().apply { file.inputStream().use { load(it) } }
}

android {
    namespace = "com.tfassbender.gymbuddy"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.tfassbender.gymbuddy"
        minSdk = 31
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersion

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Identical in :wear (same applicationId per variant), see plan.md §5 "Build variants".
    flavorDimensions += "distribution"
    productFlavors {
        create("personal") {
            dimension = "distribution"
            buildConfigField("boolean", "FITX_BRIDGE", "true")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("boolean", "FITX_BRIDGE", "false")
        }
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Separate app next to the real one: own ID, own name, own storage.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseSigning != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources {
        // Lets Android offer a per-app language (German / English) in the system settings.
        generateLocaleConfig = true
    }
    bundle {
        // The per-app language can differ from the system's, so every bundle must contain all languages.
        language { enableSplit = false }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// The exported schemas, so GymBuddyMigrationTest can create a database of an old version.
android.sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")

ksp {
    // Room writes the schema of every database version here; needed for migrations later.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":sync"))
    implementation(libs.play.services.wearable)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.reorderable)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
