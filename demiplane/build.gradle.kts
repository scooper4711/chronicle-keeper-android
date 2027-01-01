// The one other site a character's portrait can come from: Demiplane. A module of its own, apart from paizo.com's
// client and the views. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    // api: the client is handed in, and what goes wrong is a `PortraitError`.
    api(project(":account"))
    // The parser that sends an address also reads it here, so the two can't disagree about its host.
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    testImplementation(testFixtures(project(":kit-http")))
    testImplementation(libs.coroutines.test)
}
