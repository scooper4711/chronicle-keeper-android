package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import java.text.NumberFormat
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionCaptionTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    /** A 1st-level character's session: in its level range by default, held (3rd-4th) when `held`. */
    private fun progress(reputation: Double?, xp: Double? = null, held: Boolean = false): SessionProgress {
        val session = if (held) {
            SessionFactory.session(
                title = "#6-04: A Mid-Tier Scenario",
                summary = "A Pathfinder Society Scenario designed for 3rd- through 4th-level characters",
                reputation = reputation
            )
        } else {
            SessionFactory.session(reputation = reputation)
        }
        val overrides = if (xp != null) mapOf(session.keyWithinCharacter to SessionOverride(xp = xp)) else emptyMap()
        return pathfinder.history(listOf(session), CharacterSettings(overrides = overrides)).first()
    }

    @Test
    fun theCaptionNamesTheKindXPAndReputation() {
        val caption = SessionCaption.text(progress(reputation = 4.0), showsReputation = true)
        assertEquals("Scenario \u00B7 4 XP \u00B7 4 Rep", caption)
    }

    @Test
    fun noReputationIsLeftOut() {
        val withoutReputation = progress(reputation = null, xp = 4.0)
        assertEquals("Scenario \u00B7 4 XP", SessionCaption.text(withoutReputation, showsReputation = true))
        assertEquals("Scenario \u00B7 4 XP", SessionCaption.text(progress(reputation = 4.0), showsReputation = false))
    }

    /**
     * A held Chronicle the character hasn't reached yet isn't lost: it waits (R2.6). The Swift renamed this test
     * aWaitingChronicleIsNotCountedYet in c7f0219; the name follows when the port's pin moves there.
     */
    @Test
    fun lostXPFollowsTheXP() {
        val caption = SessionCaption.text(progress(reputation = 4.0, xp = 50.0, held = true), showsReputation = true)
        assertEquals("Scenario \u00B7 50 XP (not counted yet) \u00B7 4 Rep", caption)
    }

    @Test
    fun halvesKeepOneDecimal() {
        val oneDecimal = NumberFormat.getNumberInstance().apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }
        assertEquals(oneDecimal.format(2.5), XPText.of(2.5))
        assertEquals("4", XPText.of(4.0))
    }
}
