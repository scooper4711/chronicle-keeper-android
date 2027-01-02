package io.github.scooper4711.chroniclekeeper.levelnotice

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import java.time.Instant

/**
 * A session for the demo account that brings the notice up: paizo.com gives no levels, and the adventure's number is
 * one the table knows as for levels 3 to 6. The title is made up.
 */
object DemoLevelNotice {
    const val CHARACTER = "${DemoAccount.PLAYER_NUMBER}-2002"

    val session: PlayedSession = PlayedSession(
        PlayedSessionFields(
            date = Instant.ofEpochSecond(1_794_000_000),
            gameMaster = "Imaginary GM",
            adventure = AdventureReference(productID = "", title = "#6-06: The Glass Orchard", summary = ""),
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 0.0, campaign = Campaign.Pathfinder2),
            eventCode = "90099",
            eventName = "Demo Game Day",
            sessionNumber = 99,
            playerNumber = CHARACTER,
            characterName = "Pip Underbough",
            reputation = 4.0
        )
    )

    /** The demo account with that session. */
    fun snapshot(): AccountSnapshot = addedTo(DemoAccount.snapshot())

    /** `account`, which is a demo account, with that session. */
    fun addedTo(account: AccountSnapshot): AccountSnapshot = account.copy(sessions = account.sessions + session)
}
