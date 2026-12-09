// The port of the Apple app's ChronicleKeeperKit: the rules, the parsing and the record. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: the saved types' serializers and `SavedFormat.json` are part of what this module shows.
    api(libs.serialization.json)
    // api: the client's progress is a `StateFlow`, so a module that shows it needs the library too.
    api(libs.coroutines.core)
    implementation(libs.jsoup)
    testImplementation(libs.coroutines.test)
}
