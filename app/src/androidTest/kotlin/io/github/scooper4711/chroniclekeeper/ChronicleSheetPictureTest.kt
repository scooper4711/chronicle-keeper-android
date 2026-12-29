package io.github.scooper4711.chroniclekeeper

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.device.image.SheetPictures
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.screens.ChronicleItem
import io.github.scooper4711.chroniclekeeper.ui.ADD_CHRONICLE
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.CHRONICLE_MENU
import io.github.scooper4711.chroniclekeeper.ui.CHRONICLE_SECTION
import io.github.scooper4711.chroniclekeeper.ui.CONFIRMATION
import io.github.scooper4711.chroniclekeeper.ui.SESSION_DETAIL
import io.github.scooper4711.chroniclekeeper.ui.adventureRowTag
import io.github.scooper4711.chroniclekeeper.ui.chronicleItemTag
import io.github.scooper4711.chroniclekeeper.ui.sheetFieldTag
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A picture of a paper sheet on the demo account. The camera app can't be driven (and none may be there), so the
 * photo is a JPEG drawn here and given to the same path the camera's result takes: it becomes a one-page PDF, which
 * the page's screen takes as it takes a chosen PDF, and the confirmation opens with its fields empty.
 */
@RunWith(AndroidJUnit4::class)
class ChronicleSheetPictureTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val valeria = "123456-2001"
    private val screen
        get() = AppLaunch.app.appScreen.browser.characterPage
    private val withoutSheet
        get() = AppLaunch.demoRoster.characters.first { it.id == valeria }.sessions.last().id

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun openValeria() {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        compose.onNodeWithText("Valeria Stonebrook").performClick()
        compose.waitForTag(CHARACTER_HEADING)
        compose.waitForTag(adventureRowTag(0))
    }

    private fun openSessionWithoutSheet() {
        openValeria()
        screen.openSession(withoutSheet)
        compose.waitForTag(SESSION_DETAIL)
        compose.waitForTag(CHRONICLE_SECTION)
    }

    /** A made-up photo: a plain gray JPEG, taller than wide, as a camera app would leave it. */
    private fun drawnPhoto(): ByteArray {
        val bitmap = Bitmap.createBitmap(850, 1100, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF808080.toInt())
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            out.toByteArray()
        }
    }

    /** An app that declares the camera permission is refused the camera app's picture until it is granted. */
    @Test
    fun theBuiltAppDeclaresNoCameraPermission() {
        val declared = AppLaunch.app.packageManager
            .getPackageInfo(AppLaunch.app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions
        assertFalse(Manifest.permission.CAMERA in declared.orEmpty())
    }

    @Test
    fun theMenuOffersToTakeAPictureWhereTheDeviceHasACamera() {
        assumeTrue(AppLaunch.app.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        openSessionWithoutSheet()
        compose.onNodeWithTag(CHRONICLE_MENU).performScrollTo().performClick()
        compose.onNodeWithTag(chronicleItemTag(ChronicleItem.TakePicture)).assertIsDisplayed()
        compose.onNodeWithText(ChronicleItem.TakePicture.title).assertIsDisplayed()
    }

    @Test
    fun addChronicleOffersThePdfAndThePicture() {
        assumeTrue(AppLaunch.app.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        openValeria()
        compose.onNodeWithTag(ADD_CHRONICLE).performScrollTo().performClick()
        compose.onNodeWithTag(chronicleItemTag(ChronicleItem.AttachPdf)).assertIsDisplayed()
        compose.onNodeWithTag(chronicleItemTag(ChronicleItem.TakePicture)).assertIsDisplayed()
    }

    @Test
    fun aPhotoBecomesAPdfWhoseConfirmationOpensWithEmptyFields() {
        openSessionWithoutSheet()
        val pictures = SheetPictures(AppLaunch.app.cacheDir)
        val photo = checkNotNull(pictures.newFile()).apply { writeBytes(drawnPhoto()) }
        val pdf = runBlocking { pictures.taken(photo) }
        assertTrue("The photo made no PDF", pdf.isNotEmpty())
        screen.chronicle.attach(valeria, withoutSheet, pdf)
        compose.waitForTag(CONFIRMATION)
        val isEmpty = SemanticsMatcher("has no text") {
            it.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty().isEmpty()
        }
        compose.onNodeWithTag(sheetFieldTag(SheetField.Xp)).performScrollTo().assert(isEmpty)
    }
}
