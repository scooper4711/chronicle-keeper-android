package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.networking.CookielessHttpClient
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import io.github.scooper4711.chroniclekeeper.record.networking.HttpResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** A scenario the way Warhorn's API answers with it. Every value is made up. */
data class Listed(
    val name: String,
    val campaign: String? = "PFS2",
    val levels: List<Int?> = listOf(1, 4),
    val tags: List<String> = emptyList(),
    val isCustom: Boolean = false,
    val cover: String? = null
) {
    val json: JsonObject
        get() = buildJsonObject {
            put("name", name)
            put("minLevel", levels[0]?.let(::JsonPrimitive) ?: JsonNull)
            put("maxLevel", levels[1]?.let(::JsonPrimitive) ?: JsonNull)
            put("isCustom", isCustom)
            put("coverArtUrl", cover?.let(::JsonPrimitive) ?: JsonNull)
            put("campaign", campaign?.let { buildJsonObject { put("code", it) } } ?: JsonNull)
            put("tags", buildJsonArray { tags.forEach { add(buildJsonObject { put("name", it) }) } })
        }

    /** The scenario as the catalog reads it, from the JSON Warhorn would send. */
    internal fun scenario(): WarhornScenario = WarhornPage.read(reply(listOf(this), hasNext = false, cursor = "0"))
        .scenarios.single()

    companion object {
        /** Warhorn's answer to a search: these scenarios, and a cursor when another page follows. */
        fun reply(scenarios: List<Listed>, hasNext: Boolean, cursor: String): ByteArray = buildJsonObject {
            put("data", buildJsonObject {
                put("globalScenarios", buildJsonObject {
                    put("nodes", buildJsonArray { scenarios.forEach { add(it.json) } })
                    put("pageInfo", buildJsonObject {
                        put("hasNextPage", hasNext)
                        put("endCursor", cursor)
                    })
                })
            })
        }.toString().toByteArray(Charsets.UTF_8)
    }
}

/** Stands in for warhorn.net: answers each search text with its pages, and records what was asked. */
class WarhornStub : CookielessHttpClient {
    data class Asked(val text: String, val after: String?)

    private val lock = Any()
    private val pages = mutableMapOf<String, List<List<Listed>>>()
    private val asked = mutableListOf<Asked>()
    private val sent = mutableListOf<HttpRequest>()
    var status = 200

    /** Every page claims another one follows, as a search with endless matches would. */
    var isEndless = false

    fun answer(text: String, pages: List<List<Listed>>) {
        synchronized(lock) { this.pages[text] = pages }
    }

    val questions: List<Asked>
        get() = synchronized(lock) { asked.toList() }

    val requests: List<HttpRequest>
        get() = synchronized(lock) { sent.toList() }

    override suspend fun send(request: HttpRequest): HttpResponse {
        val body = Json.parseToJsonElement(String(request.body ?: ByteArray(0), Charsets.UTF_8)).jsonObject
        val variables = body["variables"]?.jsonObject ?: JsonObject(emptyMap())
        val question = Asked(variables.text("query").orEmpty(), variables.text("after"))
        val listed = synchronized(lock) {
            asked.add(question)
            sent.add(request)
            pages[question.text] ?: listOf(emptyList())
        }
        val index = question.after?.toIntOrNull() ?: 0
        val hasNext = isEndless || index + 1 < listed.size
        val page = listed[minOf(index, listed.size - 1)]
        return HttpResponse(Listed.reply(page, hasNext, "${index + 1}"), statusCode = status)
    }

    private fun JsonObject.text(key: String): String? {
        val value: JsonElement? = this[key]
        return value?.jsonPrimitive?.contentOrNull
    }
}
