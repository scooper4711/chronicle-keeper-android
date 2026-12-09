package io.github.scooper4711.chroniclekeeper.record.roster

/**
 * A chronicle sheet the user added before paizo.com lists its session (R1.14). What was read from it is kept with
 * the other readings, under a key of its own, and the app shows it as a session until the report arrives.
 *
 * Only the key is here so far, because a session's own keys need it. The rest of the Swift `UnreportedSheet`
 * comes with `UnreportedSessions`, and this object moves into that file then.
 */
object UnreportedSheet {
    internal const val KEY_PREFIX = "unreported/"

    /** The key an unreported sheet's reading, gold, correction and purchases are filed under. */
    fun key(id: String): String = KEY_PREFIX + id
}
