package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html

/** A made-up account. */
val sampleAccount = Credentials(email = "player@example.com", password = "s3cret pass&")

/**
 * paizo.com with the fixtures' account (77 sessions on 2 pages, 5 boons), signed in: every page answers as it does
 * for a signed-in user, the sign-in page shows its form, and a submitted form gets an empty page.
 */
fun signedInStub(): StubHttpClient {
    val stub = StubHttpClient()
    val summary = Fixture.text("summary")
    val page1 = Fixture.text("sessions-page1")
    val page2 = Fixture.text("sessions-page2-ajax")
    val signIn = Fixture.text("sign-in")
    val boons = Fixture.text("boons")
    stub.on("myAccount/player") { html(summary) }
    stub.on("myAccount/allsessions") { html(page1) }
    stub.on("myAccount/rewards") { html(boons) }
    stub.on("/ajax/") { html(page2) }
    stub.on("DirectAction/signIn") { html(signIn) }
    stub.on("/ajax/", HttpMethod.Post) { html("<html></html>") }
    return stub
}

/** The query of an address given as text, or null when it has none. */
fun queryOf(url: String): String? = if ("?" in url) url.substringAfter("?").substringBefore("#") else null

/** The path of an address given as text. */
fun pathOf(url: String): String = url.substringAfter("://").let { rest ->
    "/" + rest.substringAfter("/", "").substringBefore("?").substringBefore("#")
}
