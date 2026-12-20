plugins {
    id("com.android.application") version "8.5.2"
    id("org.jetbrains.kotlin.android") version "2.0.20"
}

android {
    namespace = "com.vanipy.pangkas"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vanipy.pangkas"
        // Android 11 is where all-files access exists at all, and it is the whole app.
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        buildConfig = true
    }

    lint {
        // English only, by his rule for his own apps: translation warnings do not apply here.
        disable += setOf("SetTextI18n")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { it.maxHeapSize = "640m"; it.maxParallelForks = 1 }
    }
}

kotlin {
    jvmToolchain(17)
}

// No runtime dependencies on purpose: the app is framework views and java.io only, so the
// APK stays small on a phone that is short of space. Tests bring their own.
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
