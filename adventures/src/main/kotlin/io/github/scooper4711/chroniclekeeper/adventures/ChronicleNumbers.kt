package io.github.scooper4711.chroniclekeeper.adventures

/**
 * The numbers of a character's Chronicles (#308 there): which the app counts, and how the ones somebody knows settle
 * the order of one day's sessions. It works on positions and numbers alone and knows nothing of sessions.
 */
object ChronicleNumbers {
    /** The numbers a Chronicle can have. */
    val allowed: IntRange = 1..999

    /** What is known of one Chronicle's number. */
    sealed interface Entry {
        /** The player typed it, or it was read from the sheet. */
        data class Known(val number: Int) : Entry

        /** A Chronicle nobody gave a number. */
        data object Open : Entry

        /** No Chronicle was earned, as for a repeat without a Replay. */
        data object NoChronicle : Entry

        companion object {
            /** A known number stands even for a Chronicle that doesn't count: the player has the paper. */
            fun of(known: Int?, isEarned: Boolean): Entry = when {
                known != null -> Known(known)
                isEarned -> Open
                else -> NoChronicle
            }
        }
    }

    /**
     * The number of each entry, oldest first; null where no Chronicle was earned. A known number stays. The others
     * count on from the highest number so far and leave out every known one, so no counted number is there twice.
     */
    fun counting(entries: List<Entry>): List<Int?> {
        val taken = entries.filterIsInstance<Entry.Known>().map { it.number }.toSet()
        var last = 0
        return entries.map { entry ->
            when (entry) {
                Entry.NoChronicle -> null
                is Entry.Known -> entry.number.also { last = maxOf(last, it) }
                Entry.Open -> generateSequence(last + 1) { it + 1 }.first { it !in taken }.also { last = it }
            }
        }
    }

    /** A session in its settled place. */
    data class Settled<Session>(
        val session: Session,
        /**
         * The number of the Chronicle before it, where that one only comes first because of the numbers; null where
         * the order would be the same without them.
         */
        val movedAfter: Int?
    )

    /**
     * The sessions, oldest first, with each day's numbered ones in the order of their numbers. They only change
     * places among themselves: one without a number stays where it is, equal numbers keep the order they came in, and
     * nothing leaves its day.
     *
     * This isn't part of comparing two sessions. With numbers on only some of them, such a comparison can go in a
     * circle (by number C before A, by level A before B and B before C), and a sort then gives any order.
     */
    fun <Session, Day> settling(
        sessions: List<Session>,
        day: (Session) -> Day,
        number: (Session) -> Int?
    ): List<Settled<Session>> {
        val settled = sessions.map { Settled(it, null) }.toMutableList()
        var start = 0
        while (start < sessions.size) {
            var end = start + 1
            while (end < sessions.size && day(sessions[end]) == day(sessions[start])) end += 1
            val numbered = (start until end).mapNotNull { place ->
                number(sessions[place])?.let { Numbered(place, it) }
            }
            settleDay(numbered).forEach { (place, source, movedAfter) ->
                settled[place] = Settled(sessions[source], movedAfter)
            }
            start = end
        }
        return settled
    }

    /** One day's numbered sessions, as they stood, each place with the session that goes there. */
    private fun settleDay(numbered: List<Numbered>): List<Move> {
        // Stable, so equal numbers keep the order they came in.
        val inOrder = numbered.sortedBy { it.number }
        return numbered.zip(inOrder).mapIndexed { index, (target, source) ->
            val before = inOrder.getOrNull(index - 1)?.takeIf { it.place > source.place }
            Move(target.place, source.place, before?.number)
        }
    }

    /** Where a numbered session stood before, and its number. */
    private data class Numbered(val place: Int, val number: Int)

    /** The session that stood at `source` goes to `place`. */
    private data class Move(val place: Int, val source: Int, val movedAfter: Int?)
}
