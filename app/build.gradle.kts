plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("tabletopkit.code-limits")
}

/**
 * Copies the item prices with their licenses and the item icons from the bundle into the app's assets. None of it is
 * in this repo. The bundle's painted skins and its rosette come along when the app draws them.
 */
abstract class BundleAssets : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val items: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val icons: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun copy() {
        files.sync {
            into(output)
            from(items) { into("items") }
            from(icons) { into("item-icons") }
        }
    }
}

/**
 * The private bundle an app is built from: the folder `-PchronicleKeeper=<path>` names, which a release fetches, or
 * else the made-up sample. `checkBundle` in bundle/build.gradle.kts makes the same choice: change them together.
 */
val bundleFolder = rootProject.layout.projectDirectory.dir(
    providers.gradleProperty("chronicleKeeper").orElse("bundle/build/sample-bundle")
        .map { if (it == "sample") "bundle/build/sample-bundle" else it }
)

val bundleAssets = tasks.register<BundleAssets>("bundleAssets") {
    // No app is built from a bundle it can't read, and no signed one from the sample.
    dependsOn(":bundle:checkBundle")
    items = bundleFolder.map { it.dir("Sources/ChronicleKeeperKit/Resources/Items") }
    icons = bundleFolder.map { it.dir("Sources/ChronicleKeeperLedgerUI/Resources/ItemIcons") }
    output = layout.buildDirectory.dir("bundleAssets")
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
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    buildFeatures {
        compose = true
        // The version the client names in its User-Agent.
        buildConfig = true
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

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(bundleAssets, BundleAssets::output)
    }
}

dependencies {
    implementation(project(":screens"))
    implementation(project(":device"))
    implementation(project(":controls"))
    implementation(project(":ledger-ui"))
    implementation(project(":sheets-ui"))
    implementation(project(":sign-in"))
    implementation(project(":kit-about-compose"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)

    testImplementation(kotlin("test-junit5"))

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    // Nothing in the app imports yet; its steps on a real disk are tried on a device all the same.
    androidTestImplementation(project(":import-writer"))
    androidTestImplementation(testFixtures(project(":record-import")))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    debugImplementation(libs.compose.ui.test.manifest)
}
