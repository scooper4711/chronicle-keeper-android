// The port of the Apple app's ChronicleKeeperKit: the rules, the parsing and the record. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: the saved types' serializers and `SavedFormat.json` are part of what this module shows.
    api(libs.serialization.json)
    implementation(libs.jsoup)
}
