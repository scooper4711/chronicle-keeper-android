pluginManagement {
    // tabletop-kit-android's conventions (`tabletopkit.kotlin-module`), from the `kit` submodule.
    includeBuild("kit/build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "chronicle-keeper-android"
include(":adventures", ":record", ":record-files", ":record-import", ":account", ":import-writer", ":screens", ":device", ":bundle", ":demiplane", ":controls", ":ledger-ui", ":sheets-ui", ":sign-in", ":app")

// What the Tableside Toolkit's Android apps share, built as part of this build with this build's versions.
include(":kit-skins", ":kit-skin-compose", ":kit-about-compose")
include(":kit-files", ":kit-accounts", ":kit-accounts-android", ":kit-http")
project(":kit-skins").projectDir = file("kit/skins")
project(":kit-skin-compose").projectDir = file("kit/skin-compose")
project(":kit-about-compose").projectDir = file("kit/about-compose")
project(":kit-files").projectDir = file("kit/files")
project(":kit-accounts").projectDir = file("kit/accounts")
project(":kit-accounts-android").projectDir = file("kit/accounts-android")
project(":kit-http").projectDir = file("kit/http")
