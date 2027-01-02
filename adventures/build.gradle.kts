// How published adventures are named, numbered and leveled, and the covers the app ships for them: the port of the
// Apple app's PublishedAdventures. It knows nothing of the player's record, so tabletop-kit-android can take it once a
// second app needs it. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: `LevelRange` is serializable, and saved by the record.
    api(libs.serialization.json)
}

tasks.test {
    // LevelTableTest compares the shipped file with its pin.
    inputs.file(rootProject.file("adventures.pin"))
}
