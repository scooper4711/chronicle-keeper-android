package io.github.scooper4711.chroniclekeeper.record.vectors

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Compares two JSON trees and names the first difference, with the path to it and both values. Two numbers are equal
 * when their values are (`1` and `1.0`); a key missing on one side differs from any value, `null` included; two
 * lists of different lengths differ at the first index one of them lacks. Object keys are compared in the order of
 * the file's keys, which is sorted.
 */
object JsonComparer {
    /** The first difference between the file's tree and the computed one, or null when they are equal. */
    fun firstDifference(file: JsonElement, computed: JsonElement, path: String = ""): String? = when {
        file is JsonObject && computed is JsonObject -> objectDifference(file, computed, path)
        file is JsonArray && computed is JsonArray -> arrayDifference(file, computed, path)
        file is JsonPrimitive && computed is JsonPrimitive -> primitiveDifference(file, computed, path)
        else -> "${label(path)}: file ${show(file)}, computed ${show(computed)}"
    }

    private fun objectDifference(file: JsonObject, computed: JsonObject, path: String): String? {
        for (key in (file.keys + computed.keys).sorted()) {
            val at = if (path.isEmpty()) key else "$path.$key"
            val fileValue = file[key]
            val computedValue = computed[key]
            if (fileValue == null || computedValue == null) {
                return "${label(at)}: file ${fileValue?.let(::show) ?: "missing"}, " +
                    "computed ${computedValue?.let(::show) ?: "missing"}"
            }
            firstDifference(fileValue, computedValue, at)?.let { return it }
        }
        return null
    }

    private fun arrayDifference(file: JsonArray, computed: JsonArray, path: String): String? {
        for (index in 0 until maxOf(file.size, computed.size)) {
            val at = "$path[$index]"
            if (index >= file.size || index >= computed.size) {
                return "${label(at)}: file ${file.getOrNull(index)?.let(::show) ?: "missing"}, " +
                    "computed ${computed.getOrNull(index)?.let(::show) ?: "missing"} " +
                    "(file has ${file.size} items, computed ${computed.size})"
            }
            firstDifference(file[index], computed[index], at)?.let { return it }
        }
        return null
    }

    private fun primitiveDifference(file: JsonPrimitive, computed: JsonPrimitive, path: String): String? {
        if (file.isString != computed.isString || file is JsonNull != computed is JsonNull) {
            return "${label(path)}: file ${show(file)}, computed ${show(computed)}"
        }
        val equal = if (file.isString || file is JsonNull) {
            file.content == computed.content
        } else {
            sameNumber(file.content, computed.content)
        }
        return if (equal) null else "${label(path)}: file ${show(file)}, computed ${show(computed)}"
    }

    private fun sameNumber(first: String, second: String): Boolean {
        val firstNumber = first.toBigDecimalOrNull()
        val secondNumber = second.toBigDecimalOrNull()
        if (firstNumber == null || secondNumber == null) return first == second
        return firstNumber.compareTo(secondNumber) == 0
    }

    private fun label(path: String): String = path.ifEmpty { "(whole file)" }

    private fun show(element: JsonElement): String =
        if (element is JsonPrimitive && !element.isString) element.content else element.toString()
}
