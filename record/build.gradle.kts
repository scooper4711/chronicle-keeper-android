// The port of the Apple app's ChronicleKeeperKit: the rules, the parsing and the record. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(libs.serialization.json)
    implementation(libs.jsoup)
}
