// What an import of a player's files would change: what the Apple app's RecordImport works out, to the same cases.
// It reads bytes it is given and writes nothing. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    // The made-up record that the tests of writing an import start from too.
    `java-test-fixtures`
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: a line's answers and questions are the files' own.
    api(project(":record-files"))
}

// The shared cases lie beside the files' own samples, as in the Apple app.
sourceSets.test {
    resources.srcDir(rootProject.file("record-files/src/test/resources"))
}
