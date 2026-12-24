package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.XPText

/**
 * The lines of a session's details (the Swift's second `SessionExplanation`, which is `SessionFactText` there). Where
 * the Swift's two enums each have an `xp`, the Kotlin keeps both names as they are: `SessionExplanation.xp` says why
 * some XP didn't count, `SessionFactText.xp` is the line "4 XP awarded".
 */
object SessionFactText {
    /** "Scenario · Levels 1–4". */
    fun adventure(progress: SessionProgress): String {
        val kind = progress.kind.displayName
        val range = AdventureClassifier.levelRange(progress.session.adventure) ?: return kind
        return "$kind \u00B7 ${range.displayText}"
    }

    fun level(progress: SessionProgress): String {
        val level = progress.waitsForLevel
        return when {
            level != null -> "Waits for level $level, played at level ${progress.levelWhenPlayed}"
            (progress.isOutOfLevelRange || progress.wasHeld) && !progress.countsBelowLevel ->
                "Credited at level ${progress.creditLevel}, played at level ${progress.levelWhenPlayed}"
            else -> "Level ${progress.creditLevel} when played"
        }
    }

    /** "4 XP awarded", with what was lost of it. */
    fun xp(progress: SessionProgress): String {
        val awarded = "${XPText.of(progress.xp)} XP awarded"
        if (!progress.counts) return "$awarded, not counted"
        if (progress.waitsForLevel != null) return "$awarded, not counted yet"
        return if (progress.xpLost > 0) "$awarded, ${XPText.of(progress.xpLost)} lost" else awarded
    }

    /** "10 of 12 XP into level 3". */
    fun progress(progress: SessionProgress, perLevel: Double): String =
        "${XPText.of(progress.creditProgress)} of ${XPText.of(perLevel)} XP into level ${progress.creditLevel}"

    /** "4 with Envoy's Alliance", or empty when the session gave none. */
    fun reputation(session: PlayedSession): String {
        val earned = session.reputation ?: return ""
        return if (session.faction.isEmpty()) XPText.of(earned) else "${XPText.of(earned)} with ${session.faction}"
    }

    /** "12 Achievement Points · 1 GM credit". */
    fun points(points: SessionPoints): String {
        val earned = "${XPText.of(points.achievementPoints)} Achievement Points"
        if (points.gmCredits <= 0) return earned
        val plural = if (points.gmCredits == 1.0) "" else "s"
        return "$earned \u00B7 ${XPText.of(points.gmCredits)} GM credit$plural"
    }

    /**
     * "Lantern Fair 2026 · Event 1234, session 3", without the numbers for a session that has no event code, and
     * "None" for one that has neither.
     */
    fun event(session: PlayedSession): String {
        val numbers =
            if (session.eventCode.isEmpty()) "" else "Event ${session.eventCode}, session ${session.sessionNumber}"
        val parts = listOf(session.eventName, numbers).filter { it.isNotEmpty() }
        return if (parts.isEmpty()) "None" else parts.joinToString(" \u00B7 ")
    }
}
