// What Chronicle Keeper's private bundle must hold before an app is built from it, and the made-up sample that every
// other build ships. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    // The app's own readers check the files, so what passes here can be read there.
    implementation(project(":record"))
    implementation(project(":kit-skins"))
}

/** The sample, laid out like a bundle: made-up items with drawn icons, and the kit's format fixture as skins. */
val sampleBundle = tasks.register<Sync>("sampleBundle") {
    description = "Lays out the sample that a build ships without -PchronicleKeeper."
    from("sample")
    from(rootProject.layout.projectDirectory.file("kit/skins/src/test/resources/tabletop-kit/skin-format.json")) {
        rename { "skins.json" }
        into("Sources/ChronicleKeeperUI/Resources/SkinArt")
    }
    into(layout.buildDirectory.dir("sample-bundle"))
}

tasks.register<JavaExec>("checkBundle") {
    description = "Fails when the app can't read the bundle a build ships, or when a signed build would ship the sample."
    // The same choice as the app's `bundleFolder`: change them together.
    val choice = providers.gradleProperty("chronicleKeeper").orElse("sample")
    if (choice.get() == "sample") dependsOn(sampleBundle)
    val folder = rootProject.layout.projectDirectory
        .dir(choice.map { if (it == "sample") "bundle/build/sample-bundle" else it })
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "io.github.scooper4711.chroniclekeeper.bundle.BundleCheckKt"
    val isRelease = providers.environmentVariable("CHRONICLE_KEEPER_KEYSTORE").isPresent
    argumentProviders.add { listOf(folder.get().asFile.path) + if (isRelease) listOf("release") else emptyList() }
}
