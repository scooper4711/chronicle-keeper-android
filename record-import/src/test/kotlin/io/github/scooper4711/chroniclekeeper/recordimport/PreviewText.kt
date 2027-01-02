package io.github.scooper4711.chroniclekeeper.recordimport

import java.lang.reflect.Modifier
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/** A preview as the shared cases have it: an answer with nothing more to say is a word, otherwise an object. */
internal object PreviewText {
    fun of(preview: ImportPreview): JsonElement = objectOf(
        "files" to listOf(preview.files, ::file),
        "lines" to listOf(preview.lines, ::line),
        "numbers" to listOf(preview.numbers, ::numbers)
    )

    private fun file(file: FileReport) = objectOf(
        "id" to text(file.id),
        "name" to text(file.name),
        "state" to state(file.state),
        "unknownHeadings" to texts(file.unknownHeadings),
        "questions" to texts(file.questions.map { word(it.name) })
    )

    private fun state(state: FileReport.State): JsonElement = when (state) {
        is FileReport.State.Read -> objectOf("read" to text(word(state.kind.name)))
        is FileReport.State.NotImported -> objectOf("notImported" to text(word(state.kind.name)))
        is FileReport.State.LacksColumn -> objectOf("lacksColumn" to text(state.heading))
        is FileReport.State.HeadingTwice -> objectOf("headingTwice" to text(state.heading))
        is FileReport.State.Unclear ->
            objectOf("unclear" to objectOf("fits" to texts(state.fits.map { word(it.name) })))
        else -> case(state)
    }

    private fun line(line: LineReport) = objectOf(
        "file" to text(line.file),
        "line" to number(line.line),
        "text" to text(line.text),
        "character" to line.character?.let(::text),
        "outcome" to outcome(line.outcome),
        "notes" to listOf(line.notes, ::note),
        "boughtAfter" to line.boughtAfter?.let(::landing),
        "soldAfter" to line.soldAfter?.let(::landing)
    )

    private fun numbers(asked: CountedNumbers) = objectOf(
        "character" to text(asked.character),
        "lines" to number(asked.lines),
        "numbers" to listOf(asked.numbers) { objectOf("number" to number(it.number), "session" to landing(it.session)) }
    )

    private fun landing(landing: Landing) = objectOf(
        "key" to text(landing.key),
        "title" to text(landing.title),
        "day" to landing.day?.let(::text),
        "upTo" to landing.upTo?.let(::text)
    )

    private fun outcome(outcome: LineOutcome): JsonElement = when (outcome) {
        LineOutcome.Adds -> text("adds")
        is LineOutcome.Fills -> objectOf("fills" to texts(outcome.headings))
        LineOutcome.IsThere -> text("isThere")
        LineOutcome.LeftOut -> text("leftOut")
        is LineOutcome.Waits -> objectOf("waits" to reason(outcome.reason))
        is LineOutcome.Refused -> objectOf("refused" to refusal(outcome.reason))
    }

    private fun reason(reason: WaitReason): JsonElement =
        if (reason is WaitReason.AtAnotherPlace) objectOf("atAnotherPlace" to landing(reason.place)) else case(reason)

    private fun refusal(refusal: LineRefusal): JsonElement = case(refusal)

    private fun note(note: LineNote): JsonElement = case(note)

    /** Any case by its own name, with its values by theirs: a new one needs no line here. */
    private fun case(value: Any): JsonElement {
        val values = value.javaClass.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.map { field ->
            field.isAccessible = true
            field.name to valueOf(field.get(value))
        }
        val name = word(value.javaClass.simpleName)
        return if (values.isEmpty()) text(name) else objectOf(name to objectOf(*values.toTypedArray()))
    }

    private fun valueOf(value: Any?): JsonElement = when (value) {
        is Int -> number(value)
        is List<*> -> texts(value.map { "$it" })
        else -> text("$value")
    }

    private fun objectOf(vararg values: Pair<String, JsonElement?>): JsonObject = buildJsonObject {
        for ((name, value) in values) if (value != null) put(name, value)
    }

    private fun <Item> listOf(items: List<Item>, text: (Item) -> JsonElement): JsonElement =
        buildJsonArray { for (item in items) add(text(item)) }

    private fun texts(texts: List<String>) = listOf(texts, ::text)

    private fun text(text: String): JsonElement = JsonPrimitive(text)

    private fun number(number: Int): JsonElement = JsonPrimitive(number)

    /** A case of ours as Swift names it. */
    private fun word(name: String): String = name.replaceFirstChar { it.lowercaseChar() }
}
