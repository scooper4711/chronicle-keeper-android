// Writes an import into the player's record, finishes one that was cut short, and takes one back: the Apple app's
// ImportWriter. What an import changes is worked out in record-import. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: an importer is made with the account's store.
    api(project(":account"))
    // api: what is written is a preview of record-import.
    api(project(":record-import"))
    testImplementation(testFixtures(project(":account")))
    testImplementation(testFixtures(project(":record-import")))
}
