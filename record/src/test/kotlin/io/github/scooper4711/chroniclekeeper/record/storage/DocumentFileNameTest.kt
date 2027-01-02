package io.github.scooper4711.chroniclekeeper.record.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Every rule of `DocumentFileName`: a name made differently from the Apple app's is a file that isn't found. */
class DocumentFileNameTest {
    private fun assertNamed(expected: String, name: String) = assertEquals(expected, DocumentFileName.of(name), name)

    @Test
    fun aSlashAndAColonBecomeDashes() {
        assertNamed("A-B- C", "A/B: C")
        assertNamed("a--b", "a/:b")
        assertNamed("a-b-c-d", "a/b/c:d")
    }

    @Test
    fun nothingElseIsReplaced() {
        assertNamed("a\\b?c#d*e|f\"g<h>i", "a\\b?c#d*e|f\"g<h>i")
        assertNamed("1234#1", "1234#1")
        assertNamed("a . b", "a . b")
    }

    @Test
    fun dotsAndWhiteSpaceAreTakenOffBothEnds() {
        assertNamed("Hidden", " ..Hidden. ")
        assertNamed("a", "..a..")
        assertNamed("a", " . a . ")
        assertNamed("a", "\t\n\r\u000B\u000Ca\n ")
        assertNamed("a b", ".a b.")
    }

    @Test
    fun everyUnicodeSpaceCounts() {
        assertNamed("a", "\u00A0a\u00A0")
        assertNamed("a", "\u2003a\u2009")
        assertNamed("a", "\u3000a\u3000")
        assertNamed("a", "\u0085a\u0085")
        assertNamed("a", "\u2028a\u2029")
    }

    @Test
    fun aSlashOrColonAtAnEndIsADashAndStays() {
        assertNamed("-a-", "/a:")
        assertNamed("-", "/")
        assertNamed("-", ":")
    }

    @Test
    fun aNameOfNothingIsFile() {
        assertNamed("File", "")
        assertNamed("File", " ")
        assertNamed("File", "...")
        assertNamed("File", " . . ")
        assertNamed("File", "\u00A0\u3000")
    }

    @Test
    fun aNameIsCutAtOneHundredTwentyCharacters() {
        assertNamed("a".repeat(120), "a".repeat(120))
        assertNamed("a".repeat(120), "a".repeat(121))
        assertNamed("a".repeat(120), "a".repeat(500))
    }

    @Test
    fun theCutComesAfterTheCleaningAndMayLeaveASpaceOrADotAtTheEnd() {
        assertNamed("a".repeat(119) + " ", "a".repeat(119) + " b")
        assertNamed("a".repeat(119) + ".", " " + "a".repeat(119) + ".b ")
        assertNamed("a".repeat(120), "..." + "a".repeat(130) + "...")
    }

    @Test
    fun theCutCountsCharactersAndNeverSplitsOne() {
        val face = "\uD83D\uDE00"
        assertNamed(face.repeat(120), face.repeat(120))
        assertNamed(face.repeat(120), face.repeat(121))
        assertNamed("a" + face.repeat(119), "a" + face.repeat(130))
    }

    @Test
    fun aNulCharacterBecomesADashSoThePathIsNeverRefused() {
        assertNamed("Sample-Hero", "Sample\u0000Hero")
        assertNamed("-", "\u0000")
    }

    /** The app makes a path of such a name, and deletes what is there: a stranger's file mustn't lead it elsewhere. */
    @Test
    fun aNameThatLeadsNowhereElseIsPlain() {
        for (name in listOf("1234#1", "Sample Boon", "123456-2001-ab12cd34.png", "a..b", "a".repeat(120))) {
            assertTrue(DocumentFileName.isPlain(name), name)
        }
        val others = listOf(
            "", ".", "..", "../x", "a/b", "/etc", "a/", ".hidden", "a.", " a", "a\n", "a:b", "a\u0000b", "a\u0007b",
            "a\\b", "a".repeat(121)
        )
        for (name in others) assertFalse(DocumentFileName.isPlain(name), name)
    }

    @Test
    fun aNameBelowAFolderHasAsManyPartsAsAskedFor() {
        assertTrue(DocumentFileName.isPlain("123456-2001/a", parts = 2))
        assertFalse(DocumentFileName.isPlain("123456-2001/a"))
        for (name in listOf("", "a", "a/", "/a", "a/b/c", "../a", "a/..", "a/b\\c")) {
            assertFalse(DocumentFileName.isPlain(name, parts = 2), name)
        }
    }
}
