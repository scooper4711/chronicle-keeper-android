package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.HttpClient
import io.github.scooper4711.chroniclekeeper.record.networking.HttpMethod
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Where "Who can play…?" looks up the adventures Paizo has published. */
interface AdventureSearching {
    /** The published adventures of these campaigns whose code or title contains the text. */
    suspend fun adventures(matching: String, campaigns: List<Campaign>): AdventureSearchResults
}

data class AdventureSearchResults(
    val adventures: List<AdventureEntry>,
    /** False when the catalog had more matches than the search read. */
    val isComplete: Boolean
) {
    companion object {
        val none = AdventureSearchResults(adventures = emptyList(), isComplete = true)
    }
}

/**
 * Searches Warhorn's catalog of scenarios (warhorn.net), which lists every Organized Play adventure with its
 * levels, tags and cover. Only the text being searched for is sent. The request has no User-Agent: the real client
 * sets it.
 */
class WarhornCatalog(private val http: HttpClient) : AdventureSearching {
    override suspend fun adventures(matching: String, campaigns: List<Campaign>): AdventureSearchResults {
        val published = campaigns.filter { it in WarhornScenario.campaigns.values }
        val texts = searchTexts(matching, published)
        val results = coroutineScope { texts.map { async { matches(it, published) } }.awaitAll() }
        val found = results.fold(AdventureSearchResults.none) { all, some ->
            AdventureSearchResults(all.adventures + some.adventures, all.isComplete && some.isComplete)
        }
        return AdventureSearchResults(AdventureCatalog.merged(found.adventures, own = emptyList()), found.isComplete)
    }

    private suspend fun matches(text: String, campaigns: List<Campaign>): AdventureSearchResults {
        val adventures = mutableListOf<AdventureEntry>()
        var cursor: String? = null
        repeat(LONGEST_SEARCH) {
            val page = page(text, cursor)
            adventures += page.scenarios.mapNotNull { it.adventure }
                .filter { it.campaign in campaigns }
                .map { AdventureEntry.published(it) }
            cursor = page.nextCursor ?: return AdventureSearchResults(adventures, isComplete = true)
        }
        return AdventureSearchResults(adventures, isComplete = false)
    }

    private suspend fun page(text: String, cursor: String?): WarhornPage {
        val request = HttpRequest(
            url = ENDPOINT,
            method = HttpMethod.Post,
            headers = mapOf("Content-Type" to "application/json", "Accept" to "application/json"),
            body = WarhornQuery.of(text, cursor).encoded()
        )
        val response = http.send(request)
        if (response.statusCode !in 200 until 300) {
            throw ParsingError(OPERATION, reason(response.statusCode))
        }
        return WarhornPage.read(response.data)
    }

    private fun reason(status: Int): String =
        if (status == 429) {
            "Warhorn is asking the app to slow down for a few minutes"
        } else {
            "Warhorn answered with HTTP $status"
        }

    companion object {
        internal const val OPERATION = "Searching Warhorn's catalog"
        internal const val PAGE_SIZE = 100

        /**
         * The pages one search reads at most. Warhorn answers with other games' scenarios and events' own entries
         * too, a hundred to a page in the order of their names, so the adventures behind a common word such as
         * "dragon" come after a dozen pages of them. Warhorn allows an address 300 requests in five minutes.
         */
        internal const val LONGEST_SEARCH = 15

        /** A shorter text that isn't a number matches too much to be worth asking for. */
        internal const val SHORTEST_TEXT = 3
        internal const val ENDPOINT = "https://warhorn.net/graphql"

        /** A season and a dash, as in "6-", "6-04" or "10-1". */
        private val numberPattern = Regex("^\\p{Nd}+-")

        /**
         * What to ask Warhorn for. It names a scenario "PFS2 6-04: Sample Scenario", so a number is asked for under
         * each campaign's code: "6-0" alone is in thousands of names, "PFS2 6-0" in a few dozen. The text's length
         * is counted in code points, where Swift counts characters.
         */
        internal fun searchTexts(text: String, campaigns: List<Campaign>): List<String> {
            val needle = PageText.trimmedOfSpaces(text).replace("\u2013", "-")
            val number = if (needle.startsWith("#")) needle.drop(1) else needle
            if (numberPattern.containsMatchIn(number)) return campaigns.map { "${it.shortName} $number" }
            val isLongEnough = needle.codePointCount(0, needle.length) >= SHORTEST_TEXT
            return if (isLongEnough && campaigns.isNotEmpty()) listOf(needle) else emptyList()
        }
    }
}

/** What to tell the player when the published adventures can't be searched. Their own adventures still are. */
object AdventureSearchFailure {
    private val offlineCodes = setOf(
        ConnectionError.Code.NotConnectedToInternet, ConnectionError.Code.NetworkConnectionLost,
        ConnectionError.Code.DataNotAllowed, ConnectionError.Code.InternationalRoamingOff
    )

    fun text(error: Throwable): String {
        val connection = (error as? IOException)?.let(ConnectionError::from)
        if (connection != null && connection.code in offlineCodes) {
            return "You are not connected to the internet, so only your own adventures are listed."
        }
        // A library's own text can hold an address, so a failed connection is described by its fixed text.
        val detail = (error as? ParsingError)?.reason ?: connection?.message ?: error.message
            ?: error.javaClass.simpleName
        return "The published adventures couldn't be searched ($detail), so only your own are listed."
    }
}
