// The ledger as it is drawn: its groups and lines, the purchase editor, Sell Inventory and the link picker
// (the Apple app's ChronicleKeeperLedgerUI). It has no resources and no wiring: the app's page puts it in place.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    id("tabletopkit.code-limits")
}

android {
    namespace = "io.github.scooper4711.chroniclekeeper.ledgerui"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 29
    }

    buildFeatures {
        compose = true
    }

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
    api(project(":screens"))
    implementation(project(":controls"))
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.lifecycle.runtime.compose)
}
