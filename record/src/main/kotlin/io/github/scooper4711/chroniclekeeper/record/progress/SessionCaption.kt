package io.github.scooper4711.chroniclekeeper.record.progress

import java.text.NumberFormat

/** XP as people write it: whole numbers plain, halves (slow-track quests) with one decimal. */
object XPText {
    fun of(xp: Double): String {
        val format = NumberFormat.getNumberInstance()
        format.minimumFractionDigits = 0
        format.maximumFractionDigits = 1
        return format.format(xp)
    }
}

/**
 * The small gray line under an adventure's title: "Scenario · 4 XP · 2 Rep", with "(4 lost)" after the XP when the
 * Applying Credit rule cost some, and without the reputation when the session gave none or the campaign has none.
 */
object SessionCaption {
    fun text(progress: SessionProgress, showsReputation: Boolean): String {
        val parts = mutableListOf(progress.kind.displayName, xp(progress))
        val reputation = progress.session.reputation
        if (showsReputation && reputation != null) {
            parts.add("${XPText.of(reputation)} Rep")
        }
        return parts.joinToString(" \u00B7 ")
    }

    /**
     * "(4 lost)" to the level cap, "(not counted yet)" for a Chronicle still held (R2.6, R2.13), or "(not counted)"
     * for a duplicate credit (R2.12).
     */
    fun lostText(progress: SessionProgress): String = when {
        !progress.counts -> "(not counted)"
        progress.waitsForLevel == null -> "(${XPText.of(progress.xpLost)} lost)"
        else -> "(not counted yet)"
    }

    private fun xp(progress: SessionProgress): String {
        val lost = if (progress.xpLost > 0 || !progress.counts) " " + lostText(progress) else ""
        return "${XPText.of(progress.xp)} XP$lost"
    }
}
