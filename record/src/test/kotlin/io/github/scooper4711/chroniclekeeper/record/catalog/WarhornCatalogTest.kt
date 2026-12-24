package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.HttpMethod
import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class WarhornCatalogTest {
    private val carnival = Listed(name = "PFS2 6-04: Sample Carnival", levels = listOf(3, 6))
    private val submerged = Listed(
        name = "SFS1 6-04: Sample Submerged Secrets", campaign = "SFS1", levels = listOf(9, 12)
    )

    @Test
    fun asksForANumberUnderEachCampaignsCode() {
        val cases = listOf(
            "6-04" to listOf("PFS2 6-04", "SFS1 6-04"),
            " #6\u20130 " to listOf("PFS2 6-0", "SFS1 6-0"),
            "10-" to listOf("PFS2 10-", "SFS1 10-"),
            "Carnival" to listOf("Carnival"),
            "Quest #14" to listOf("Quest #14"),
            "ca" to emptyList(),
            "" to emptyList()
        )
        val campaigns = listOf(Campaign.Pathfinder2, Campaign.Starfinder1)
        for ((typed, asked) in cases) {
            assertEquals(asked, WarhornCatalog.searchTexts(typed, campaigns), typed)
        }
    }

    @Test
    fun findsANumberInEveryCampaign() = runTest {
        val stub = WarhornStub()
        stub.answer("PFS2 6-04", listOf(listOf(carnival, Listed(name = "PFS2 6-04 at our store", isCustom = true))))
        stub.answer("SFS1 6-04", listOf(listOf(submerged)))
        val found = WarhornCatalog(stub)
            .adventures("6-04", listOf(Campaign.Starfinder1, Campaign.Pathfinder2, Campaign.Other("Homebrew")))
        val titles = found.adventures.map { it.title }
        assertEquals(listOf("#6-04: Sample Carnival", "#6-04: Sample Submerged Secrets"), titles)
        assertTrue(found.isComplete)
        assertEquals(setOf("PFS2 6-04", "SFS1 6-04"), stub.questions.map { it.text }.toSet())
    }

    @Test
    fun sendsAGraphQLQueryForAHundredScenarios() = runTest {
        val stub = WarhornStub()
        WarhornCatalog(stub).adventures("Carnival", listOf(Campaign.Pathfinder2))
        val request = assertNotNull(stub.requests.firstOrNull())
        val body = Json.parseToJsonElement(String(assertNotNull(request.body))).jsonObject
        assertEquals("https://warhorn.net/graphql", request.url)
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("application/json", request.header("Content-Type"))
        assertContains(body["query"]?.jsonPrimitive?.content.orEmpty(), "globalScenarios(query: \$query")
        assertEquals(100, body["variables"]?.jsonObject?.get("first")?.jsonPrimitive?.int)
    }

    @Test
    fun readsEveryPageAndKeepsOnlyTheChosenCampaigns() = runTest {
        val stub = WarhornStub()
        stub.answer(
            "Carnival",
            listOf(
                listOf(Listed(name = "Sample Carnival of Tears", campaign = "OTHER1")), listOf(carnival, carnival),
                listOf(Listed(name = "SFS1 2-02: Sample Carnival Station", campaign = "SFS1"))
            )
        )
        val found = WarhornCatalog(stub).adventures("Carnival", listOf(Campaign.Pathfinder2))
        assertEquals(listOf("#6-04: Sample Carnival"), found.adventures.map { it.title })
        assertTrue(found.isComplete)
        assertEquals(listOf(null, "1", "2"), stub.questions.map { it.after })
    }

    @Test
    fun stopsReadingACommonWordAndSaysThereIsMore() = runTest {
        val stub = WarhornStub()
        stub.isEndless = true
        stub.answer("the", listOf(listOf(carnival)))
        val found = WarhornCatalog(stub).adventures("the", listOf(Campaign.Pathfinder2))
        assertFalse(found.isComplete)
        assertEquals(1, found.adventures.size)
        assertEquals(WarhornCatalog.LONGEST_SEARCH, stub.questions.size)
    }

    @Test
    fun asksNothingForTooLittleTextOrOtherCampaigns() = runTest {
        val stub = WarhornStub()
        val catalog = WarhornCatalog(stub)
        assertEquals(AdventureSearchResults.none, catalog.adventures("ca", listOf(Campaign.Pathfinder2)))
        assertEquals(AdventureSearchResults.none, catalog.adventures("Carnival", listOf(Campaign.Other("Homebrew"))))
        assertEquals(AdventureSearchResults.none, catalog.adventures("6-04", emptyList()))
        assertEquals(emptyList(), stub.questions)
    }

    @Test
    fun aRefusalFailsWithItsReason() = runTest {
        val cases = listOf(
            500 to "Warhorn answered with HTTP 500",
            429 to "Warhorn is asking the app to slow down for a few minutes"
        )
        for ((status, reason) in cases) {
            val stub = WarhornStub()
            stub.status = status
            val failure = assertFailsWith<ParsingError> {
                WarhornCatalog(stub).adventures("Carnival", listOf(Campaign.Pathfinder2))
            }
            assertEquals("Searching Warhorn's catalog", failure.operation)
            assertEquals(reason, failure.reason)
        }
    }

    @Test
    fun saysWhyThePublishedAdventuresAreMissing() {
        val offline = AdventureSearchFailure.text(ConnectionError(ConnectionError.Code.NotConnectedToInternet))
        val refused = AdventureSearchFailure.text(
            ParsingError("Searching Warhorn's catalog", "Warhorn answered with HTTP 500")
        )
        assertEquals("You are not connected to the internet, so only your own adventures are listed.", offline)
        assertEquals(
            "The published adventures couldn't be searched (Warhorn answered with HTTP 500), " +
                "so only your own are listed.",
            refused
        )
        assertContains(
            AdventureSearchFailure.text(ConnectionError(ConnectionError.Code.TimedOut)), "couldn't be searched"
        )
    }

    // The tests below are this port's own.

    /** The site can close a connection while the device is online (#133). */
    @Test
    fun aLostConnectionIsNotBeingOffline() {
        assertEquals(
            "The published adventures couldn't be searched (The network connection was lost.), " +
                "so only your own are listed.",
            AdventureSearchFailure.text(ConnectionError(ConnectionError.Code.NetworkConnectionLost))
        )
    }

    @Test
    fun theRequestIsTheOneTheSwiftSends() = runTest {
        val stub = WarhornStub()
        stub.answer("Carnival", listOf(listOf(carnival), listOf(carnival)))
        WarhornCatalog(stub).adventures("Carnival", listOf(Campaign.Pathfinder2))
        val first = String(assertNotNull(stub.requests[0].body))
        val second = String(assertNotNull(stub.requests[1].body))
        assertEquals(
            """{"query":"${WarhornQuery.DOCUMENT.replace("\n", "\\n")}",""" +
                """"variables":{"query":"Carnival","first":100}}""",
            first
        )
        assertTrue(second.endsWith(""""variables":{"query":"Carnival","first":100,"after":"1"}}"""), second)
        val headers = mapOf("Content-Type" to "application/json", "Accept" to "application/json")
        assertEquals(headers, stub.requests[0].headers)
        assertEquals(
            "query Adventures(\$query: String, \$first: Int, \$after: String) {\n" +
                "  globalScenarios(query: \$query, first: \$first, after: \$after) {\n" +
                "    nodes { name minLevel maxLevel isCustom coverArtUrl campaign { code } tags { name } }\n" +
                "    pageInfo { hasNextPage endCursor }\n  }\n}",
            WarhornQuery.DOCUMENT
        )
    }

    @Test
    fun aSearchTextIsSentAsDataAndNeverChangesTheQuery() = runTest {
        val stub = WarhornStub()
        val text = "x\" ) { evil } \\ \u00E9 \n #"
        WarhornCatalog(stub).adventures(text, listOf(Campaign.Pathfinder2))
        val body = Json.parseToJsonElement(String(assertNotNull(stub.requests.single().body))).jsonObject
        assertEquals(WarhornQuery.DOCUMENT, body["query"]?.jsonPrimitive?.content)
        assertEquals(text.trim(), body["variables"]?.jsonObject?.get("query")?.jsonPrimitive?.content)
    }

    @Test
    fun aFailureMessageNeverHoldsTheSearchTextOrAnAddress() = runTest {
        val stub = WarhornStub()
        stub.status = 503
        val failure = assertFailsWith<ParsingError> {
            WarhornCatalog(stub).adventures("secret words", listOf(Campaign.Pathfinder2))
        }
        assertFalse("secret" in failure.message.orEmpty() || "warhorn.net" in failure.message.orEmpty())
        val library = IOException("failed to reach https://warhorn.net/graphql?secret words")
        val text = AdventureSearchFailure.text(library)
        assertFalse("warhorn.net" in text || "secret" in text, text)
        assertContains(text, "The request failed.")
        assertContains(AdventureSearchFailure.text(IllegalStateException("odd")), "(odd)")
        assertContains(AdventureSearchFailure.text(IllegalStateException()), "(IllegalStateException)")
    }

    @Test
    fun aCatalogsAdventuresAreMergedOncePerAdventure() = runTest {
        val stub = WarhornStub()
        stub.answer("PFS2 6-04", listOf(listOf(carnival, carnival)))
        val found = WarhornCatalog(stub).adventures("6-04", listOf(Campaign.Pathfinder2))
        assertEquals(1, found.adventures.size)
    }
}
