plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/** The build's number is the number of commits, as in the Apple apps; 1 where there is no history. */
val commitCount = providers.exec {
    commandLine("git", "rev-list", "--count", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().toIntOrNull() ?: 1 }

/**
 * The release key, from outside the repo: the keystore's path and its password in the environment. A PKCS12
 * keystore has one password for the store and the key. Without them a release build is unsigned, as CI's is.
 */
val releaseKeystore = providers.environmentVariable("CHRONICLE_KEEPER_KEYSTORE")
val releaseKeystorePassword = providers.environmentVariable("CHRONICLE_KEEPER_KEYSTORE_PASSWORD")

android {
    namespace = "io.github.scooper4711.chroniclekeeper"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.scooper4711.chroniclekeeper"
        minSdk = 29
        targetSdk = 37
        versionCode = commitCount.get()
        versionName = providers.fileContents(rootProject.layout.projectDirectory.file("VERSION"))
            .asText.get().trim()
    }

    signingConfigs {
        if (releaseKeystore.isPresent) {
            create("release") {
                storeFile = file(releaseKeystore.get())
                storePassword = releaseKeystorePassword.get()
                keyAlias = "chronicle-keeper"
                keyPassword = releaseKeystorePassword.get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        // Dependabot proposes newer versions; a release elsewhere mustn't fail a build here.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

dependencies {
    implementation(project(":screens"))
    implementation(project(":device"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
}
