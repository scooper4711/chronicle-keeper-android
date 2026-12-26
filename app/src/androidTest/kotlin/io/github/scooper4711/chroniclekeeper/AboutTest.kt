package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.text
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.signin.R as SignInR
import io.github.scooper4711.chroniclekeeper.ui.SIDEBAR
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * About, from the Account menu: Paizo's notice with the app's name, and the bundle's licenses, here the sample's. It
 * opens from the sign-in screen too, where the password is asked for (#128).
 */
@RunWith(AndroidJUnit4::class)
class AboutTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    @Test
    fun theSignInScreenLeadsToThePrivacyPolicy() {
        AppLaunch.reset()
        AppLaunch.launch(demo = false).use {
            compose.waitForText(text(SignInR.string.sign_in))
            compose.onNodeWithText(text(R.string.about)).performScrollTo().performClick()
            compose.onNodeWithText("Privacy Policy").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun aLicensesNameOpensItsText() {
        AppLaunch.launch(demo = true).use {
            compose.waitForTag(SIDEBAR)
            compose.onNodeWithContentDescription(text(R.string.account)).performClick()
            compose.onNodeWithText(text(R.string.about)).performClick()
            compose.onNodeWithText("Chronicle Keeper is not published, endorsed", substring = true)
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Leave a Tip on Ko-fi").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Sample License").performScrollTo().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodes(hasText("Nothing here is licensed content", substring = true))
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
