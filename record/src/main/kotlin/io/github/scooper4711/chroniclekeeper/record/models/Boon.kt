package io.github.scooper4711.chroniclekeeper.record.models

import java.net.URLDecoder
import kotlinx.serialization.Serializable

/** A boon the player has bought or earned, as the Boons tab lists it, with the link to its PDF. */
@Serializable
data class Boon(
    /** The character's name; the Boons tab doesn't show the character number. */
    val characterName: String,
    val name: String,
    val summary: String,
    /**
     * The Quantity column, which counts the boon across the whole account: every character's row of a boon bought
     * for four characters says 4. Each character's copy is a row of its own, so this isn't one character's count.
     */
    val quantity: Int,
    val isConsumable: Boolean,
    /** Uses left on a consumable boon, when the site shows a number. */
    val remainingUses: Int?,
    /** The link to the boon's PDF, as text. */
    val downloadURL: String
) {
    constructor(fields: BoonFields) : this(
        characterName = fields.characterName,
        name = fields.name,
        summary = fields.summary,
        quantity = fields.quantity,
        isConsumable = fields.isConsumable,
        remainingUses = fields.remainingUses,
        downloadURL = fields.downloadURL
    )

    /**
     * paizo.com's own keys for the character and the reward, from the download link; they stay the same across
     * refreshes. The name stands in when the link has neither.
     */
    val id: String
        get() {
            val items = queryItems(downloadURL)
            val keys = listOf("character", "reward").mapNotNull { key ->
                items.firstOrNull { it.first == key }?.second
            }
            return if (keys.size == 2) keys.joinToString("/") else "$characterName/$name"
        }

    /**
     * The link's query, read by hand. `java.net.URI` refuses a link with a space or a "|" in it, which the Apple
     * app reads, and the id would then fall back to the name, which two boons can share.
     */
    private fun queryItems(link: String): List<Pair<String, String?>> {
        val query = link.substringBefore("#").substringAfter("?", "")
        return query.split("&").filter { it.isNotEmpty() }.map { item ->
            val value = if ("=" in item) item.substringAfter("=") else null
            decode(item.substringBefore("=")) to value?.let(::decode)
        }
    }

    /**
     * Undoes the percent escapes and nothing else: a "+" stays a plus, as it does in the Apple app. Text with a
     * broken escape stays as it is, so a boon's file name with a percent sign in it ("50% Off") doesn't cost the
     * link its other keys.
     */
    private fun decode(text: String): String =
        try {
            URLDecoder.decode(text.replace("+", "%2B"), "UTF-8")
        } catch (_: IllegalArgumentException) {
            text
        }
}

/** The values a `Boon` is made from, so it isn't built from a long argument list. */
data class BoonFields(
    val characterName: String = "",
    val name: String = "",
    val summary: String = "",
    val quantity: Int = 1,
    val isConsumable: Boolean = false,
    val remainingUses: Int? = null,
    val downloadURL: String = "file:///"
)
