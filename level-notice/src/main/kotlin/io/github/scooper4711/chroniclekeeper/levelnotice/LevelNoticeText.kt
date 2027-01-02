package io.github.scooper4711.chroniclekeeper.levelnotice

import io.github.scooper4711.chroniclekeeper.record.progress.XPText
import java.util.Locale

/** The notice's words, which are the Apple app's. */
object LevelNoticeText {
    /** The button that closes the notice. */
    const val DONE = "Done"

    fun title(notice: LevelNotice): String = when {
        notice.isEmpty -> "Nothing Left to Check"
        notice.hasWaitingXP -> "Some XP Is Now Waiting"
        else -> "Some XP Counts Differently"
    }

    fun introduction(notice: LevelNotice): String {
        if (notice.isEmpty) return "Every session here counts as it did before."
        val known = "Chronicle Keeper now knows the levels of more adventures. "
        if (!notice.hasWaitingXP) return known + "These sessions now count as the Guide to Organized Play says."
        return known + "These are for a higher level than your character had, so their XP waits until your character " +
            "reaches it, as the Guide to Organized Play says."
    }

    /** What the player can do, a paragraph each. */
    fun advice(notice: LevelNotice): List<String> {
        if (notice.isEmpty) return emptyList()
        if (!notice.hasWaitingXP) return listOf("Open a session to see why, or to change it.")
        val pregens = "Played with a pregen? Open the session and choose it under Played As."
        return listOfNotNull(
            pregens.takeIf { notice.canBePregens },
            "Was your character a higher level than shown here? Open the session and change Applies."
        )
    }

    fun explanation(session: SessionChange): String = when (val effect = session.effect) {
        is LevelEffect.Waits -> "Held until level ${effect.level}"
        // Said as a rule: the character can be above the levels already, when an earlier held Chronicle came first.
        is LevelEffect.Loses ->
            "${XPText.of(effect.xp)} XP no longer counts: this adventure can't take a character above its levels."
        is LevelEffect.Gains -> "${XPText.of(effect.xp)} XP more counts now"
        is LevelEffect.DropsPregen -> dropped(effect, session.offersPregens)
    }

    private fun dropped(effect: LevelEffect.DropsPregen, offersPregens: Boolean): String {
        val levels = effect.levels.displayText.lowercase(Locale.ROOT)
        val said = "Marked as a level ${effect.level} pregen, but this adventure is for $levels, so the mark no " +
            "longer counts."
        val another = if (offersPregens) " You can choose another under Played As." else ""
        return said + another + effect.waitsFor?.let { " Held until level $it." }.orEmpty()
    }
}
