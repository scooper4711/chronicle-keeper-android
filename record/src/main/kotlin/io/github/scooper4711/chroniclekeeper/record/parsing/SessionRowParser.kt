package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.adventures.PageText.SPACE
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Reads one 13-cell row of the Sessions table:
 * Date | GM | Scenario | Points | Event code | Event | Session | Player | Character | Faction | Rep | Notes | Edit
 */
internal object SessionRowParser {
    private val productPattern = Regex("/products/([A-Za-z0-9]+)")

    /** The row's cells, which the caller has counted: there must be at least 12. */
    fun session(row: Element): PlayedSession {
        val cells = row.children().filter { it.tagName() == "td" }
        val points = PointsParser.points(cells[3].html())
        val reputation = ReputationText(cells[10].text())
        return PlayedSession(
            PlayedSessionFields(
                date = date(cells[0]),
                gameMaster = cells[1].text(),
                adventure = adventure(cells[2]),
                points = points,
                eventCode = cells[4].text(),
                eventName = cells[5].text(),
                sessionNumber = PageText.pageNumber(cells[6].text()) ?: 0,
                playerNumber = cells[7].text(),
                characterName = cells[8].text(),
                faction = dashMeansEmpty(cells[9].text()),
                reputation = reputation.value,
                isGameMaster = reputation.isGameMaster || points.gmCredits > 0,
                notes = cells[11].text()
            )
        )
    }

    /** The day as `<time datetime="2026-11-07T08:00:00Z">` gives it, or null when there is none or it is no date. */
    private fun date(cell: Element): Instant? {
        val stamp = cell.select("time").firstOrNull()?.attr("datetime") ?: ""
        if (stamp.isEmpty()) return null
        return try {
            OffsetDateTime.parse(stamp, stampFormat).toInstant()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun adventure(cell: Element): AdventureReference {
        val link = cell.select("a").firstOrNull()
            ?: return AdventureReference(productID = "", title = cell.text(), summary = "")
        val productID = productPattern.find(link.attr("href"))?.groupValues?.get(1) ?: ""
        return AdventureReference(productID = productID, title = link.text(), summary = link.attr("title"))
    }

    private fun dashMeansEmpty(text: String): String = if (text == "\u2014" || text == "-") "" else text

    /** Like Foundation's ISO 8601 formatter: whole seconds and a zone ("Z" or "+01:00"), no fractions. */
    private val stampFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")
}

/** The Prest. / Rep. column: "4", "GM 4", "—". */
internal class ReputationText(text: String) {
    val isGameMaster: Boolean = text.startsWith("GM")
    val value: Double? = PageText.decimal(PageText.trimmedOfSpaces(text.replace("GM", "")))
}

/**
 * The Points column: lines such as "6.00 Achievement Points - PFS(2ed)" and
 * "1.00 Pathfinder Society (second edition) GM Credits", separated by `<br>`.
 */
internal object PointsParser {
    private val lineBreak = Regex("<br$SPACE*/?>")
    private val achievementPattern = Regex("([\\d.]+) Achievement Points - (.+)")
    private val creditsPattern = Regex("([\\d.]+) (.+) GM Credits")

    fun points(html: String): SessionPoints {
        val lines = lineBreak.split(html).filter { it.isNotEmpty() }.map { Jsoup.parseBodyFragment(it).text() }
        var achievementPoints = 0.0
        var gmCredits = 0.0
        var campaign: Campaign = Campaign.Other("")
        for (line in lines) {
            val achievement = achievementPattern.matchEntire(line)
            val credits = creditsPattern.matchEntire(line)
            if (achievement != null) {
                achievementPoints += PageText.decimal(achievement.groupValues[1]) ?: 0.0
                campaign = Campaign(achievement.groupValues[2])
            } else if (credits != null) {
                gmCredits += PageText.decimal(credits.groupValues[1]) ?: 0.0
                if (campaign is Campaign.Other) campaign = campaignFromCreditName(credits.groupValues[2])
            }
        }
        return SessionPoints(achievementPoints = achievementPoints, gmCredits = gmCredits, campaign = campaign)
    }

    private fun campaignFromCreditName(name: String): Campaign {
        val isStarfinder = "Starfinder" in name
        val isSecond = "second edition" in name
        return when {
            isStarfinder && isSecond -> Campaign.Starfinder2
            isStarfinder -> Campaign.Starfinder1
            isSecond -> Campaign.Pathfinder2
            else -> Campaign.Pathfinder1
        }
    }
}
