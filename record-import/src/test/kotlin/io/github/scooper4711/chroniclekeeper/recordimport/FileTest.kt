package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.recordfiles.DayText
import io.github.scooper4711.chroniclekeeper.recordfiles.FileAnswers
import io.github.scooper4711.chroniclekeeper.recordfiles.NumberText
import io.github.scooper4711.chroniclekeeper.recordimport.FileReport.State
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileTest {
    private val trip = ImportTrip()

    private fun states(vararg texts: String): List<State> =
        trip.preview(*texts.map { ImportFixture.file(it) }.toTypedArray()).files.map { it.state }

    @Test
    fun theHeadingsAloneSayWhatAFileIs() {
        assertEquals(listOf<State>(State.Read(FileKind.Purchases)), states("item,Character\nRope,2001"))
        assertEquals(listOf<State>(State.Read(FileKind.Sessions)), states("Character,Date,Scenario,Gold\n"))
        assertEquals(listOf<State>(State.NotImported(FileKind.Characters)), states("Character,Starting Gold\n"))
        val sheets = states("Character,Session ID,Scenario,Gold,Cleared Warnings\n")
        assertEquals(listOf<State>(State.NotImported(FileKind.Sheets)), sheets)
        assertEquals(listOf<State>(State.NotImported(FileKind.Backup)), states("Format,App,Version\n1,x,1"))
        assertEquals(listOf<State>(State.Unclear(emptyList())), states("One,Two\n1,2"))
        val both = State.Unclear(listOf(FileKind.Purchases, FileKind.Sessions))
        assertEquals(listOf<State>(both), states("Character,Item,Scenario\n2001,Rope,#6-02"))
        assertEquals(listOf<State>(State.LacksColumn("Character")), states("Item,Price\nRope,1"))
    }

    @Test
    fun aFileThatCannotBeReadSaysWhy() {
        val latin = ImportFile("a.csv", byteArrayOf(0x49, 0x74, 0xE6.toByte(), 0x0A))
        assertEquals(listOf<State>(State.NotUnicode), trip.preview(latin).files.map { it.state })
        assertEquals(listOf<State>(State.OpenQuote(line = 2)), states("Character,Item\n2001,\"Rope"))
        assertEquals(listOf<State>(State.Empty), states(""))
        assertEquals(listOf<State>(State.HeadingTwice("Item")), states("Item,Item\n"))
    }

    @Test
    fun anAnswerSaysWhatAnUnclearFileIs() {
        val file = ImportFixture.file("Character,Item,Scenario,Shop\n2001,Longsword,#6-02,Sandpoint")
        trip.answerFile(file) { it.copy(kind = FileKind.Purchases) }
        val preview = trip.preview(file)
        assertEquals(State.Read(FileKind.Purchases), preview.files.first().state)
        assertEquals(listOf("Scenario", "Shop"), preview.files.first().unknownHeadings)
        assertEquals(listOf<LineOutcome>(LineOutcome.Adds), preview.outcomes)
    }

    @Test
    fun theSameBytesAreReadOnce() {
        val text = "Character,Item\n2001,Longsword"
        val preview = trip.preview(ImportFixture.file(text, "one.csv"), ImportFixture.file(text, "two.csv"))
        assertEquals(listOf(State.Read(FileKind.Purchases), State.SameAs("one.csv")), preview.files.map { it.state })
        assertEquals(1, preview.added.size)
    }

    @Test
    fun aFileThatMeansTwoThingsIsAskedAboutOnce() {
        val file = ImportFixture.file(
            "Character,Item,Price,Bought After\n2001,Rope,\"1,234\",11/12/2026\n2001,Hook,\"2,345\","
        )
        val open = trip.preview(file)
        val both = listOf(FileAnswers.Question.DayOrder, FileAnswers.Question.DecimalMark)
        assertEquals(both, open.files.first().questions)
        assertEquals(waits(WaitReason.SettledByFile("Price", "2,345")), open.line(3).outcome)
        read(file, FileAnswers(NumberText.DecimalMark.Comma, DayText.Order.DayFirst))
        val settled = trip.preview(file)
        assertEquals(emptyList(), settled.files.first().questions)
        val unreadable = listOf("1,234", "2,345").map { waits(WaitReason.Unreadable("Price", it)) }
        assertEquals<List<LineOutcome>>(unreadable, settled.outcomes)
        read(file, FileAnswers(NumberText.DecimalMark.Point, DayText.Order.DayFirst))
        assertEquals(listOf(123_400L, 234_500L), trip.preview(file).added.map { it.unitPrice })
        assertEquals("1234#3", trip.preview(file).line(2).boughtAfter?.key, "11/12 is December 11")
    }

    private fun read(file: ImportFile, reading: FileAnswers) = trip.answerFile(file) { it.copy(reading = reading) }

    @Test
    fun tooMuchIsRefusedBeforeItIsRead() {
        assertNull(refusal("a" to 4_000_000))
        assertEquals(ImportLimits.Refusal.FileTooLarge("b", 4_000_000), refusal("a" to 1, "b" to 4_000_001))
        val six = Array(6) { "a" to 4_000_000L }
        assertEquals(ImportLimits.Refusal.TooLargeTogether(20_000_000), refusal(*six))
        val files = (0..50).map { ImportFixture.file("Character,Item\n2001,Rope $it") }
        val preview = trip.preview(*files.toTypedArray())
        assertEquals(ImportPreview(refusal = ImportLimits.Refusal.TooManyFiles(count = 51, limit = 50)), preview)
    }

    private fun refusal(vararg sizes: Pair<String, Long>): ImportLimits.Refusal? =
        ImportLimits.refusal(sizes.map { (name, bytes) -> ImportLimits.FileSize(name, bytes) })

    @Test
    fun aCharacterTakesNoMoreThanTheCap() {
        val numbers = 1..ImportLimits.PER_CHARACTER
        val lines = numbers.joinToString("") { "2001,Rope $it,1\n" }
        val full = ImportFixture.file("Character,Item,Price\n$lines")
        val over = ImportFixture.file("Character,Item,Price\n2002,Rope,1\n2001,Net,1\n$lines")
        val refused = LineOutcome.Refused(LineRefusal.TooManyForCharacter(limit = 2_000))
        assertEquals(2_000, trip.preview(full).added.size)
        assertEquals(2_001, trip.preview(over).count(refused))
        assertEquals(listOf("Rope"), trip.preview(over).added.map { it.name })
        trip.write(full)
        val oneMore = ImportFixture.file("Character,Item,Price\n2001,Net,1")
        assertEquals(listOf<LineOutcome>(refused), trip.preview(oneMore).outcomes)
        val plays = numbers.joinToString("") { "2001,2026-01-01,#7-$it\n" }
        assertEquals(4, trip.preview(ImportFixture.file("Character,Date,Scenario\n$plays")).count(refused))
    }

    @Test
    fun answersCanBeSaved() {
        val file = ImportFixture.file("x")
        trip.answer(3, file) { it.copy(price = 50) }
        read(file, FileAnswers(NumberText.DecimalMark.Comma, DayText.Order.MonthFirst))
        trip.answers = trip.answers.copy(numbers = mapOf(ImportFixture.VALERIA to mapOf(3 to "1234#1")))
        val saved = SavedFormat.json.encodeToString(ImportAnswers.serializer(), trip.answers)
        assertEquals(trip.answers, SavedFormat.json.decodeFromString(ImportAnswers.serializer(), saved))
        assertTrue("\"monthFirst\"" in saved && "\",\"" in saved, saved)
    }
}
