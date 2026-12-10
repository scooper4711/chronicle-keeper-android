// What each screen shows and what the user does to it, as plain Kotlin: no Android here.
plugins {
    id("tabletopkit.kotlin-module")
}

dependencies {
    api(project(":record"))
    // The stubs of paizo.com (`accountStub`, `liveAccount`) and `storeTest`.
    testImplementation(testFixtures(project(":record")))
    testImplementation(libs.coroutines.test)
}
