package io.github.scooper4711.chroniclekeeper.recordfiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class BackupFileTest {
    private fun read(text: String): BackupFile = BackupFile.of(table(text))

    @Test
    fun itComesBackAsItWas() {
        val file = BackupFile("0.9.0", RecordFixture.savedAt, BackupFile.Counts(2, 1234, 0, 7))
        assertEquals(file, BackupFile.of(CSVTable.of(file.data())))
        val unknown = BackupFile("0.9.0", saved = null, counts = null)
        assertEquals(unknown, BackupFile.of(CSVTable.of(unknown.data())))
    }

    @Test
    fun aNewerFormatIsRefused() {
        val newer = BackupFile.CURRENT_FORMAT + 1
        val failure = assertFailsWith<UnknownBackup.NewerFormat> { read("Format,Version\n$newer,9.0.0\n") }
        assertEquals(newer, failure.format)
    }

    @Test
    fun aFileWithoutAFormatIsRefused() {
        val texts = listOf(
            "Format,Version\n,1.7.0\n", "Version\n1.7.0\n", "Format\nnew\n", "Format\n0\n", "Format\n"
        )
        for (text in texts) assertFailsWith<UnknownBackup.NoFormat>(text) { read(text) }
    }

    @Test
    fun aColumnFromALaterVersionDoesNoHarm() {
        val file = read("Format,Mood,Characters\n1,good,2\n")
        assertEquals(1, file.format)
        assertNull(file.counts)
    }
}
