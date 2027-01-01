// The Android side of the seams the Apple app has as protocols: credentials, files, PDFs and the clipboard.
plugins {
    alias(libs.plugins.android.library)
    id("tabletopkit.code-limits")
}

android {
    namespace = "io.github.scooper4711.chroniclekeeper.device"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }

    lint {
        warningsAsErrors = true
        // Dependabot proposes newer versions; a release elsewhere mustn't fail a build here.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

dependencies {
    implementation(project(":account"))
    // api: the notice's mark is one of its own.
    api(project(":level-notice"))
    // api: the store it makes is the kit's.
    api(project(":kit-accounts-android"))
    api(project(":kit-http"))
    // Reads a photo's orientation; the framework's own ExifInterface has known security bugs (lint says so).
    implementation(libs.exifinterface)

    testImplementation(kotlin("test-junit5"))
    testImplementation(libs.coroutines.test)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
