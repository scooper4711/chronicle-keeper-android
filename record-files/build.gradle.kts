// The CSV files of a backup and an import: what the Apple app's RecordFiles writes and reads, to the same samples.
// It makes bytes and reads them, and opens no file. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: a row is restored into the record's own types.
    api(project(":record"))
}
