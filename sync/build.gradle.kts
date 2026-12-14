// Android library shared by the phone and the watch app: the workout journal (Room entity, DAO, logic)
// and the phone <-> watch sync over the Wearable Data Layer. Plain domain logic stays in :shared.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.tfassbender.gymbuddy.sync"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    defaultConfig {
        minSdk = 30
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":shared"))
    // The journal entity and DAO live here; each app's @Database (and its KSP run) includes them.
    api(libs.androidx.room.runtime)
    api(libs.androidx.room.ktx)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.coroutines.android)
}
