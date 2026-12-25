// What each screen shows and what the user does to it, as plain Kotlin: no Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    api(project(":record"))
    api(project(":level-notice"))
    // The stubs of paizo.com (`accountStub`, `liveAccount`) and `storeTest`.
    testImplementation(testFixtures(project(":record")))
    testImplementation(libs.coroutines.test)
}
