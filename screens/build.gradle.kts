// What each screen shows and what the user does to it, as plain Kotlin: no Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    api(project(":account"))
    api(project(":level-notice"))
    // api: the app hands in how a Demiplane sheet's portrait is read.
    api(project(":demiplane"))
    // The stubs of paizo.com (`accountStub`, `liveAccount`) and `storeTest`.
    testImplementation(testFixtures(project(":account")))
    testImplementation(libs.coroutines.test)
}
