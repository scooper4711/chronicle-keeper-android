// The one-time notice about sessions that count differently since the app knows more adventures' levels (#152): what
// it lists, its words, and when it is due. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    api(project(":record"))
    testImplementation(testFixtures(project(":record")))
    testImplementation(libs.coroutines.test)
}
