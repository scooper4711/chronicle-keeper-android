package io.github.scooper4711.chroniclekeeper.record.catalog

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The GraphQL request for one page of scenarios whose name contains the text. The body is made by the JSON
 * encoder, so the text being searched for can hold any character without changing the query.
 */
@Serializable
internal class WarhornQuery private constructor(val query: String, val variables: Variables) {
    @Serializable
    class Variables(val query: String, val first: Int, val after: String? = null)

    /** The body as the Swift's `JSONEncoder` writes it: a missing cursor is left out, not written as null. */
    fun encoded(): ByteArray = encoder.encodeToString(serializer(), this).toByteArray(Charsets.UTF_8)

    companion object {
        private val encoder = Json { explicitNulls = false }

        fun of(text: String, cursor: String?): WarhornQuery =
            WarhornQuery(DOCUMENT, Variables(text, WarhornCatalog.PAGE_SIZE, cursor))

        val DOCUMENT: String = listOf(
            "query Adventures(\$query: String, \$first: Int, \$after: String) {",
            "  globalScenarios(query: \$query, first: \$first, after: \$after) {",
            "    nodes { name minLevel maxLevel isCustom coverArtUrl campaign { code } tags { name } }",
            "    pageInfo { hasNextPage endCursor }",
            "  }",
            "}"
        ).joinToString("\n")
    }
}
