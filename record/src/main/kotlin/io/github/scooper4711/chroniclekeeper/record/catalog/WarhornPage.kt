package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One page of a search of Warhorn's catalog.
 *
 * The answer comes from outside the app, so it is read with a `Json` of its own that ignores keys it doesn't know,
 * into wire classes that are private to this file and never saved.
 */
internal class WarhornPage private constructor(
    val scenarios: List<WarhornScenario>,
    /** Where the next page starts, or null after the last one. */
    val nextCursor: String?
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Reads the answer to `WarhornQuery`, which is either the scenarios or the reasons there are none. */
        fun read(reply: ByteArray): WarhornPage {
            val parsed = try {
                json.decodeFromString(ReplyWire.serializer(), String(reply, Charsets.UTF_8))
            } catch (_: SerializationException) {
                throw ParsingError(WarhornCatalog.OPERATION, "the answer isn't the one the app expects")
            } catch (_: IllegalArgumentException) {
                throw ParsingError(WarhornCatalog.OPERATION, "the answer isn't the one the app expects")
            }
            val found = parsed.data?.globalScenarios ?: throw ParsingError(
                WarhornCatalog.OPERATION, parsed.errors?.firstOrNull()?.message ?: "the answer has no scenarios"
            )
            val next = if (found.pageInfo.hasNextPage) found.pageInfo.endCursor else null
            return WarhornPage(found.nodes.map { it.scenario }, next)
        }
    }
}

/** Warhorn's answer: the scenarios, or the reasons there are none. */
@Serializable
private class ReplyWire(val data: ContentWire? = null, val errors: List<FailureWire>? = null)

@Serializable
private class ContentWire(val globalScenarios: ConnectionWire)

@Serializable
private class FailureWire(val message: String)

@Serializable
private class ConnectionWire(val nodes: List<ScenarioWire>, val pageInfo: PageInfoWire)

@Serializable
private class PageInfoWire(val hasNextPage: Boolean, val endCursor: String? = null)

@Serializable
private class ScenarioWire(
    val name: String,
    val minLevel: Int? = null,
    val maxLevel: Int? = null,
    val isCustom: Boolean,
    val coverArtUrl: String? = null,
    val campaign: CampaignWire? = null,
    val tags: List<TagWire>
) {
    val scenario: WarhornScenario
        get() = WarhornScenario(
            name = name, minLevel = minLevel, maxLevel = maxLevel, isCustom = isCustom, coverArtUrl = coverArtUrl,
            campaignCode = campaign?.code, tags = tags.map { it.name }
        )
}

@Serializable
private class CampaignWire(val code: String? = null)

@Serializable
private class TagWire(val name: String)
