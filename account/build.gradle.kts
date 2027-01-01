// Where a record comes from and where it is kept: the rest of the Apple app's ChronicleKeeperKit, with paizo.com, the
// saved files, the store and the demo. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    // The stubs of paizo.com and the store's test scope, which the screens' tests use too.
    `java-test-fixtures`
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // api: the record is what the store holds.
    api(project(":record"))
    // api: the client's progress is a `StateFlow`, so a module that shows it needs the library too.
    api(libs.coroutines.core)
    // api: the account and its store are in what this module shows, and its errors about files are the kit's.
    api(project(":kit-accounts"))
    // api: a client is what this module's own are made with.
    api(project(":kit-http"))
    implementation(libs.jsoup)
    testImplementation(libs.coroutines.test)
    // The record's factories, which the tests here use too.
    testFixturesApi(testFixtures(project(":record")))
    // api: `storeTest` runs in a `TestScope`.
    testFixturesApi(libs.coroutines.test)
    // The stub client that the stubs of paizo.com are made of.
    testFixturesApi(testFixtures(project(":kit-http")))
    // The kept account in memory, which the stubs of the store are made with.
    testFixturesApi(testFixtures(project(":kit-accounts")))
}

// The Apple app's pages, which the stubs answer with, stay where `scripts/update-fixtures.sh` copies them, and are
// served from the test fixtures alone, so a module that tests with the stubs has them too.
sourceSets {
    named("testFixtures") {
        resources.srcDir("src/test/resources")
        resources.include("fixtures/**")
    }
    named("test") {
        resources.exclude("fixtures/**")
    }
}
