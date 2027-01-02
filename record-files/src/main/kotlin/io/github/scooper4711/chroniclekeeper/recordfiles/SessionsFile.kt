package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import java.math.BigDecimal
import java.time.LocalDate

/** sessions.csv: what the player added to each adventure, such as its gold. */
object SessionsFile {
    const val NAME = "sessions.csv"

    enum class Heading(override val heading: String) : Column {
        Character("Character"), Date("Date"), Scenario("Scenario"), Title("Title"), Gold("Gold"),
        EarnedIncome("Earned Income"), Chronicle("Chronicle"), ChronicleFrom("Chronicle From"), GameMaster("GM"),
        XP("XP"), Track("Track"), Replay("Replay"), PregenLevel("Pregen Level"), CreditApplied("Credit Applied"),
        SessionID("Session ID")
    }

    val headings: List<String> = Heading.entries.map { it.heading }

    /**
     * How the app came by a Chronicle's number. One it only counted is never taken for a known one: it moves on when
     * an older session turns up.
     */
    enum class NumberOrigin {
        Typed, Sheet, Counted;

        internal val word: String
            get() = name.lowercase()
    }

    fun data(characters: List<CharacterRecord>): ByteArray = csvData(Heading.entries, characters.flatMap(::lines))

    fun rows(table: CSVTable, answers: FileAnswers = FileAnswers()): List<Row> {
        val numbers = listOf(Heading.Gold, Heading.EarnedIncome, Heading.Chronicle, Heading.XP, Heading.PregenLevel)
        val parser = CellParser(table, numbers, listOf(Heading.Date), answers)
        return table.lines.map { Row(it.number, LineReader(it, parser)) }
    }

    /** Every session of the character, oldest first, then what was added to sessions paizo.com no longer lists. */
    private fun lines(character: CharacterRecord): List<Map<Heading, String>> {
        val settings = character.settings
        val listed = character.sessions.reversed().map { progress ->
            val session = progress.session
            added(session.keyWithinCharacter, settings.overrideFor(session), character) + described(progress)
        }
        val keys = character.sessions.map { it.session.keyWithinCharacter }.toSet()
        val unlisted = (settings.sessionKeys() - keys).sorted().filterNot { isUnderOneOf(keys, it) }
        return listed + unlisted.map { added(it, settings.overrides[it], character) }
    }

    private fun described(progress: SessionProgress): Map<Heading, String> {
        val session = progress.session
        val origin = if (progress.knownNumber == null) NumberOrigin.Counted else NumberOrigin.Typed
        return mapOf(
            Heading.Date to PaizoDay.text(progress.date.day),
            Heading.Scenario to AdventureClassifier.code(session.adventure)?.let(ScenarioText::text).orEmpty(),
            Heading.Title to session.adventure.shownTitle,
            Heading.GameMaster to session.gameMaster,
            Heading.Chronicle to progress.chronicleNumber?.toString().orEmpty(),
            Heading.ChronicleFrom to if (progress.chronicleNumber == null) "" else origin.word
        )
    }

    private fun added(key: String, override: SessionOverride?, character: CharacterRecord): Map<Heading, String> {
        val wealth = character.settings.wealth
        val number = wealth.chronicleNumbers[key]
        return mapOf(
            Heading.Character to character.id,
            Heading.Gold to character.amountText(wealth.earned[key]),
            Heading.EarnedIncome to character.amountText(wealth.earnedIncome[key]),
            Heading.Chronicle to number?.toString().orEmpty(),
            Heading.ChronicleFrom to if (number == null) "" else NumberOrigin.Typed.word,
            Heading.XP to override?.xp?.let(DecimalText::text).orEmpty(),
            Heading.Track to override?.track?.name.orEmpty(),
            Heading.Replay to wealth.replays[key]?.let { if (it) "Yes" else "No" }.orEmpty(),
            Heading.PregenLevel to wealth.pregenLevels[key]?.toString().orEmpty(),
            Heading.CreditApplied to wealth.creditTimings[key].orEmpty(),
            Heading.SessionID to key
        )
    }

    class Row internal constructor(val number: Int, reader: LineReader) {
        val character: Cell<String> = reader.text(Heading.Character)
        val date: Cell<LocalDate> = reader.day(Heading.Date)

        /** The adventure's code, as `AdventureClassifier` gives it. */
        val scenario: Cell<String> = reader.text(Heading.Scenario).map(ScenarioText::code)
        val title: Cell<String> = reader.text(Heading.Title)
        val gold: Cell<Amount> = reader.amount(Heading.Gold)
        val earnedIncome: Cell<Amount> = reader.amount(Heading.EarnedIncome)
        val chronicle: Cell<Int> = reader.whole(Heading.Chronicle, ChronicleNumbers.allowed)
        val chronicleFrom: Cell<NumberOrigin> = reader.word(Heading.ChronicleFrom, NumberOrigin.entries)
        val gameMaster: Cell<String> = reader.text(Heading.GameMaster)

        /** The XP and the track only where the player corrected what the app works out. */
        val xp: Cell<BigDecimal> = reader.number(Heading.XP, Limits.xp)
        val track: Cell<Track> = reader.word(Heading.Track, Track.entries)
        val replay: Cell<Boolean> = reader.yesOrNo(Heading.Replay)
        val pregenLevel: Cell<Int> = reader.whole(Heading.PregenLevel, Limits.characterLevel)

        /** A `CreditTiming`'s raw value, or a word a newer version wrote, kept as it is. */
        val creditApplied: Cell<String> = reader.text(Heading.CreditApplied)
        val sessionID: Cell<String> = reader.text(Heading.SessionID)

        /**
         * The Chronicle's number when somebody knows it. A file without a word on where it came from was made by
         * hand, so its number was typed; with a word this version doesn't know, the number isn't taken.
         */
        val knownChronicle: Cell<Int>
            get() = when (val from = chronicleFrom) {
                is Cell.Ambiguous -> from
                is Cell.Unreadable -> from
                is Cell.Value -> if (from.value == NumberOrigin.Counted) Cell.Empty else chronicle
                Cell.Missing, Cell.Empty -> chronicle
            }

        /**
         * The cells that can't be taken as they are. Two aren't among them: an unknown word in Chronicle From only
         * keeps the number out, and an adventure without a number may still be found by its title.
         */
        val troubles: List<CellTrouble>
            get() = listOfNotNull(
                date.trouble(Heading.Date, FileAnswers.Question.DayOrder),
                gold.trouble(Heading.Gold, FileAnswers.Question.DecimalMark),
                earnedIncome.trouble(Heading.EarnedIncome, FileAnswers.Question.DecimalMark),
                chronicle.trouble(Heading.Chronicle, FileAnswers.Question.DecimalMark),
                xp.trouble(Heading.XP, FileAnswers.Question.DecimalMark),
                track.trouble(Heading.Track),
                replay.trouble(Heading.Replay),
                pregenLevel.trouble(Heading.PregenLevel, FileAnswers.Question.DecimalMark)
            )

        /**
         * What the player added to a session whose ID the app knows, as the backup says it: that wins, empty or not.
         * `session` is null for one that paizo.com no longer lists.
         */
        fun restored(
            settings: CharacterSettings,
            key: String,
            session: PlayedSession?,
            currency: Currency
        ): CharacterSettings {
            val settled = settings.copy(wealth = restored(settings.wealth, key, currency))
            val existing = session?.let(settings::overrideFor)
                ?: settings.overrides.getOrElse(key) { SessionOverride() }
            val override = SessionOverride(
                track = track.over(existing.track),
                xp = xp.map { it.toDouble() }.over(existing.xp)
            )
            val kept = override.takeIf { it != SessionOverride() }
            if (session != null) return settled.withOverride(kept, session)
            val overrides = settings.overrides
            return settled.copy(overrides = if (kept == null) overrides - key else overrides + (key to kept))
        }

        private fun restored(wealth: CharacterWealth, key: String, currency: Currency) = wealth.copy(
            earned = wealth.earned.settled(key, gold.map { it.copper(currency) }),
            earnedIncome = wealth.earnedIncome.settled(key, earnedIncome.map { it.copper(currency) }),
            chronicleNumbers = wealth.chronicleNumbers.settled(key, knownChronicle),
            replays = wealth.replays.settled(key, replay),
            pregenLevels = wealth.pregenLevels.settled(key, pregenLevel),
            creditTimings = wealth.creditTimings.settled(key, creditApplied)
        )
    }
}

/** The keys of every session the player added something to. */
private fun CharacterSettings.sessionKeys(): Set<String> {
    // A correction is filed under the session's key and once more under its ID, which goes on with the name.
    val corrected = overrides.keys.filterNot { isUnderOneOf(overrides.keys, it) }
    val maps = with(wealth) { listOf(earned, earnedIncome, chronicleNumbers, replays, pregenLevels, creditTimings) }
    return maps.flatMap { it.keys }.toSet() + corrected
}

/** Whether `key` is a session's ID, with the character's name behind one of the keys. */
private fun isUnderOneOf(keys: Set<String>, key: String): Boolean = keys.any { key.startsWith("$it#") }
