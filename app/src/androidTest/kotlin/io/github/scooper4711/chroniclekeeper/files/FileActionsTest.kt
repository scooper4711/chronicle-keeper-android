package io.github.scooper4711.chroniclekeeper.files

import android.content.ClipData
import android.content.Intent
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.ChronicleKeeperApplication
import io.github.scooper4711.chroniclekeeper.screens.FileActionResult
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Open and Share build the right chooser for a file in the boons folder, and refuse any other file. */
@RunWith(AndroidJUnit4::class)
class FileActionsTest {
    private val app: ChronicleKeeperApplication = ApplicationProvider.getApplicationContext()
    private val started = mutableListOf<Intent>()
    private val actions = FileActions(app) { started += it }
    private val boons = File(app.filesDir, "Account/Boons")
    private val boon = File(boons, "Sample Boon.pdf")
    private val outside = File(app.filesDir, "Account/snapshot.json")

    @After
    fun removeTheFiles() {
        boons.deleteRecursively()
    }

    @Test
    fun openOffersAViewOfThePdfWithAReadGrant() {
        val view = inner(actions.openChooser(boon()))
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals("application/pdf", view.type)
        assertEquals("content", view.data?.scheme)
        assertEquals("${app.packageName}.files", view.data?.authority)
        assertTrue(view.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun shareSendsTheFileAndNothingElse() {
        val chooser = actions.shareChooser(boon())
        val send = inner(chooser)
        val uri = IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, android.net.Uri::class.java)
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/pdf", send.type)
        assertEquals("${app.packageName}.files", uri?.authority)
        assertEquals(uri, send.clipData?.getItemAt(0)?.uri)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(null, send.getStringExtra(Intent.EXTRA_TEXT))
        assertEquals(null, send.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals("Share", chooser.getCharSequenceExtra(Intent.EXTRA_TITLE))
    }

    @Test
    fun theChooserCarriesTheGrantToo() {
        val chooser = actions.shareChooser(boon())
        assertTrue(chooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertTrue(chooser.clipData is ClipData)
    }

    @Test
    fun aFileOutsideTheFoldersIsRefusedWithoutAThrow() {
        outside.parentFile?.mkdirs()
        outside.writeText("{}")
        try {
            assertEquals(FileActionResult.REFUSED, actions.open(outside))
            assertEquals(FileActionResult.REFUSED, actions.share(outside))
            assertTrue("nothing was started", started.isEmpty())
        } finally {
            outside.delete()
        }
    }

    @Test
    fun theDemoFoldersInTheCacheAreServedToo() {
        val demo = File(app.cacheDir, "Demo Boons/Sample Boon.pdf").apply { parentFile?.mkdirs(); writeText("x") }
        try {
            assertEquals("${app.packageName}.files", inner(actions.openChooser(demo)).data?.authority)
        } finally {
            demo.parentFile?.deleteRecursively()
        }
    }

    private fun boon(): File = boon.apply { parentFile?.mkdirs(); writeText("x") }

    private fun inner(chooser: Intent): Intent =
        requireNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
}
