// What a record means: the rules of the Apple app's ChronicleKeeperKit. No Android, no network and no files here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    // The factories of sessions, wealth and rewards, which `account`'s tests use too.
    `java-test-fixtures`
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: an adventure's levels and the table of covers are in what this module shows.
    api(project(":adventures"))
    // api: the saved types' serializers and `SavedFormat.json` are part of what this module shows.
    api(libs.serialization.json)
}
