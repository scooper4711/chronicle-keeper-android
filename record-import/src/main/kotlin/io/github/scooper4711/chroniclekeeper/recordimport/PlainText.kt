package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.recordfiles.isSpace

/** Names as people type them, made equal: whatever the case and the spaces, with straight or curly apostrophes. */
internal object PlainText {
    private const val CURLY_APOSTROPHES = "\u2018\u2019\u02BC"

    /** Without a pattern: a preview compares every item's name, and on a slow phone that shows. */
    fun of(text: String): String {
        val plain = StringBuilder(text.length)
        for (char in text.lowercase()) {
            when {
                !char.isSpace() -> plain.append(if (char in CURLY_APOSTROPHES) '\'' else char)
                plain.isNotEmpty() && plain.last() != ' ' -> plain.append(' ')
            }
        }
        return plain.toString().removeSuffix(" ")
    }

    /** The same for an item: "Healing Potion (Minor)" is the "Minor Healing Potion" too. */
    fun ofItem(name: String): String {
        val plain = of(name)
        val open = plain.lastIndexOf('(')
        if (open <= 0 || !plain.endsWith(")")) return plain
        val inside = plain.substring(open + 1, plain.length - 1)
        if (inside.isEmpty() || ')' in inside) return plain
        return inside + " " + plain.substring(0, open).removeSuffix(" ")
    }
}
