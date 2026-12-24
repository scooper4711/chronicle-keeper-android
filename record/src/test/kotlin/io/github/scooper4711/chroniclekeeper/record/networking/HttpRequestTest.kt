package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.parsing.SignInFormParser
import io.github.scooper4711.tabletopkit.accounts.Credentials
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The port's own tests of the request and response types, the form's encoding and the addresses. */
class HttpRequestTest {
    /** What the Swift's `formEncode` gives for each text, as printed by the Swift itself at the pin. */
    private val swiftEncoding = listOf(
        "correct horse &=+% \u00E9" to "correct+horse+%26%3D%2B%25+%C3%A9",
        "e\u0301" to "e%CC%81",
        "\u0661\u00B2\u2163" to "%D9%A1%C2%B2%E2%85%A3",
        "a~b!c'(d)" to "a%7Eb%21c%27%28d%29",
        "\uD83D\uDE00" to "%F0%9F%98%80",
        "\u4E2D\u00DF" to "%E4%B8%AD%C3%9F",
        "player@example.com" to "player%40example.com",
        "organizedplay/myAccount" to "organizedplay%2FmyAccount",
        "A-z_0.9*" to "A-z_0.9*"
    )

    @Test
    fun theFormIsEncodedAsTheSwiftEncodesIt() {
        for ((text, encoded) in swiftEncoding) {
            assertEquals(encoded, HttpRequest.formEncode(text), text)
        }
    }

    @Test
    fun aFormPostCarriesItsFieldsAndHeaders() {
        val request = HttpRequest.postAjaxForm(
            "https://paizo.com/ajax/x?_u=y&1",
            listOf(FormField("e", "player@example.com"), FormField("zzz", "correct horse &=+% \u00E9"))
        )
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("application/x-www-form-urlencoded; charset=UTF-8", request.header("content-type"))
        assertEquals("XMLHttpRequest", request.header("X-REQUESTED-WITH"))
        val body = "e=player%40example.com&zzz=correct+horse+%26%3D%2B%25+%C3%A9"
        assertContentEquals(body.toByteArray(Charsets.US_ASCII), request.body)
        assertNull(request.header("Cookie"))
    }

    @Test
    fun aRequestsBodyIsItsOwn() {
        val bytes = "a=1".toByteArray()
        val request = HttpRequest("https://paizo.com/", HttpMethod.Post, body = bytes)
        bytes[0] = 'b'.code.toByte()
        request.body?.set(0, 'c'.code.toByte())
        assertContentEquals("a=1".toByteArray(), request.body)
        assertNull(HttpRequest("https://paizo.com/").body)
    }

    @Test
    fun noRequestOrFormPrintsWhatItCarries() {
        val credentials = Credentials("player@example.com", "correct horse")
        val form = SignInFormParser.form(Fixture.text("sign-in"))
        val request = HttpRequest.postAjaxForm(
            "https://paizo.com/cgi-bin/WebObjects/Store.woa/1/ajax/SESSIONID/0.1?_u=SignIn&1",
            form.fields(credentials)
        )
        val printed = listOf(request.toString(), form.toString(), form.fields(credentials).toString())
        for (text in printed) {
            for (secret in listOf("player", "example", "correct", "horse", "SESSIONID", "_u=", "v5748dmtz07mo")) {
                assertFalse(secret in text, "$secret in $text")
            }
        }
        assertEquals("HttpRequest(POST https://paizo.com/...)", request.toString())
        assertEquals("HttpRequest(GET ...)", HttpRequest("no address").toString())
        assertEquals("HttpRequest(GET https://paizo.com)", HttpRequest("https://paizo.com").toString())
    }

    @Test
    fun theSignInFieldsAreTheHiddenOnesByNameThenTheAccount() {
        val form = SignInFormParser.form(Fixture.text("sign-in"))
        val fields = form.fields(Credentials("player@example.com", "correct horse"))
        assertEquals(listOf("c", "o", "p", "path", "e", "zzz", "AJAX_SUBMIT_BUTTON_NAME"), fields.map { it.name })
        assertEquals("player@example.com", fields[4].value)
        assertEquals("correct horse", fields[5].value)
        assertEquals("0.1.15.11.3.1.3.2.3.3.7.3.2.1.3.1.1.5", fields[6].value)
    }

    @Test
    fun aResponseIsCheckedAndReadAsText() {
        val response = HttpResponse("caf\u00E9".toByteArray(), finalURL = "https://paizo.com/x?session=1")
        assertSame(response, response.validated("Reading"))
        assertEquals("caf\u00E9", response.text)
        assertEquals("HttpResponse(HTTP 200, 5 bytes)", response.toString())
        assertEquals("\uFFFD", HttpResponse(byteArrayOf(0xC3.toByte())).text)
        val error = assertFailsWith<OrganizedPlayError.Http> { HttpResponse(ByteArray(0), 302).validated("Reading") }
        assertEquals("Reading failed: paizo.com answered with HTTP 302.", error.message)
        assertTrue(HttpResponse(ByteArray(0), 299).validated("Reading").statusCode == 299)
    }

    @Test
    fun relativeAddressesResolveAsTheSwiftResolvesThem() {
        val paizo = OrganizedPlayEndpoints()
        val deeper = OrganizedPlayEndpoints("https://paizo.com/x/y")
        // Printed by the Swift at the pin; a space stays a space here, where Foundation writes %20.
        val cases = listOf(
            paizo to "/cgi-bin/WebObjects/Store.woa/1/ajax/SESSIONID/0.1?_u=X&1" to
                "https://paizo.com/cgi-bin/WebObjects/Store.woa/1/ajax/SESSIONID/0.1?_u=X&1",
            paizo to "/a b/c?d=e f" to "https://paizo.com/a b/c?d=e f",
            paizo to "relative/path" to "https://paizo.com/relative/path",
            paizo to "../up" to "https://paizo.com/up",
            paizo to "//other.example/x" to "https://other.example/x",
            paizo to "https://example.com/abs" to "https://example.com/abs",
            paizo to "?q=1" to "https://paizo.com?q=1",
            paizo to "/a/./b/../c" to "https://paizo.com/a/c",
            deeper to "relative/path" to "https://paizo.com/x/relative/path",
            deeper to "../up" to "https://paizo.com/up",
            deeper to "?q=1" to "https://paizo.com/x/y?q=1",
            deeper to "./z" to "https://paizo.com/x/z",
            deeper to "z/." to "https://paizo.com/x/z/",
            deeper to "z/.." to "https://paizo.com/x/"
        )
        for ((pair, expected) in cases) {
            val (endpoints, path) = pair
            assertEquals(expected, endpoints.url(path), path)
        }
    }

    @Test
    fun theFixturesLinksResolveAsJavaResolvesThem() {
        val paths = listOf("sign-in", "sessions-page1", "boons").flatMap { name ->
            Regex("""href="(/[^" ]*ajax[^" ]*)"""").findAll(Fixture.text(name)).map { it.groupValues[1] }.toList()
        } + SignInFormParser.form(Fixture.text("sign-in")).ajaxActionPath
        assertTrue(paths.size > 5)
        val endpoints = OrganizedPlayEndpoints()
        for (path in paths) {
            assertEquals(URI("https://paizo.com").resolve(path).toString(), endpoints.url(path), path)
        }
    }

    @Test
    fun anAjaxUpdateNamesItsContainerAndTheMoment() {
        val endpoints = OrganizedPlayEndpoints()
        val moment = java.time.Instant.parse("2026-11-18T10:00:00.123Z")
        assertEquals(
            "https://paizo.com/a/ajax/1?_u=box&1794996000123",
            endpoints.ajaxUpdate("/a/ajax/1", "box", moment)
        )
        assertEquals(
            "https://paizo.com/a/ajax/1?x=2&_u=box&1794996000123",
            endpoints.ajaxUpdate("/a/ajax/1?x=2", "box", moment)
        )
    }

    @Test
    fun aBaseThatIsNoAddressIsRefused() {
        assertFailsWith<IllegalArgumentException> { OrganizedPlayEndpoints("not an address") }
        assertFailsWith<IllegalArgumentException> { OrganizedPlayEndpoints("paizo.com") }
        assertEquals("https://paizo.com", OrganizedPlayEndpoints().base)
    }

    @Test
    fun thePagesAreOnPaizo() {
        val endpoints = OrganizedPlayEndpoints()
        assertTrue(endpoints.signInPage.endsWith("DirectAction/signIn?path=organizedplay/myAccount"))
        assertTrue(endpoints.summaryPage.endsWith("myAccount/player"))
        assertTrue(endpoints.sessionsPage.endsWith("myAccount/allsessions"))
        assertTrue(endpoints.boonsPage.endsWith("myAccount/rewards"))
        val pages = listOf(endpoints.signInPage, endpoints.summaryPage, endpoints.sessionsPage, endpoints.boonsPage)
        assertTrue(pages.all { it.startsWith("https://paizo.com/cgi-bin/") })
    }
}
