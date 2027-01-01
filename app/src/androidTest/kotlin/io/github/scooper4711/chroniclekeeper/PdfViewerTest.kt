package io.github.scooper4711.chroniclekeeper

import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.device.pdf.DemoPdf
import io.github.scooper4711.chroniclekeeper.ui.PdfViewer
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The PDF viewer hosted on a demo PDF in the demo boons' folder: its page, its three actions, and Back. */
@RunWith(AndroidJUnit4::class)
class PdfViewerTest {
    @get:Rule
    val compose = createComposeRule()

    private val folder = File(AppLaunch.app.cacheDir, DemoBoons.FOLDER)
    private val file = File(folder, "Sample Boon.pdf")
    private var backs = 0

    @Before
    fun makeTheFolder() {
        folder.mkdirs()
    }

    private fun show(bytes: ByteArray) {
        file.writeBytes(bytes)
        compose.setContent { PdfViewer(file, "Sample Boon", onBack = { backs++ }) }
    }

    private fun showDemoPdf() =
        show(DemoPdf.page("Sample Boon\n\nA made-up boon.\n\nDemo boon: not a real document."))

    @After
    fun removeThePdf() {
        folder.deleteRecursively()
    }

    @Test
    fun thePageShowsAsPageOneOfOne() {
        showDemoPdf()
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodesWithContentDescription("Page 1 of 1").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Page 1 of 1").assertIsDisplayed()
    }

    @Test
    fun theTitleAndTheThreeActionsAreThere() {
        showDemoPdf()
        compose.onNodeWithText("Sample Boon").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open in another app").assertIsDisplayed()
        compose.onNodeWithContentDescription("Send this PDF").assertIsDisplayed()
        compose.onNodeWithContentDescription("Print this PDF").assertIsDisplayed()
    }

    @Test
    fun backCallsTheDismissCallback() {
        showDemoPdf()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun aDamagedPdfSaysItCantBeShownAndOffersNoActions() {
        show(ByteArray(64) { (it * 37).toByte() })
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodesWithText("This PDF can't be shown.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Open in another app").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Send this PDF").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Print this PDF").assertIsNotEnabled()
    }

    /** The made-up page is 1 point wide and 14,400 high: it took the app down with it. */
    @Test
    fun aPageFarTooTallForAScreenIsShownSmall() {
        show(tallPage())
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodesWithContentDescription("Page 1 of 1").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Page 1 of 1").assertIsDisplayed()
    }

    private fun tallPage(): ByteArray {
        val document = PdfDocument()
        document.finishPage(document.startPage(PdfDocument.PageInfo.Builder(1, 14_400, 1).create()))
        return ByteArrayOutputStream().also { document.writeTo(it) }.toByteArray().also { document.close() }
    }

    @Test
    fun theActionsAreEnabledOnceThePagesShow() {
        showDemoPdf()
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodesWithContentDescription("Page 1 of 1").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Send this PDF").assertIsEnabled()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
