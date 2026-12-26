package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.text
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.signin.R as SignInR
import io.github.scooper4711.chroniclekeeper.ui.ACCOUNT_MENU_ITEM
import io.github.scooper4711.chroniclekeeper.ui.SIDEBAR
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The sign-in screen of a device nobody signed in on: Sign In waits for both fields, the demo opens the browser, and
 * leaving the demo comes back to empty fields. Nothing here signs in.
 */
@RunWith(AndroidJUnit4::class)
class SignInTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val email get() = compose.onNodeWithText(text(SignInR.string.email_address))
    private val password get() = compose.onNodeWithText(text(SignInR.string.password))
    private val signIn get() = compose.onNodeWithText(text(SignInR.string.sign_in))

    @Before
    fun startSignedOut() = AppLaunch.reset()

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    @Test
    fun signInWaitsForBothFields() {
        AppLaunch.launch(demo = false).use {
            compose.waitForText(text(SignInR.string.sign_in))
            signIn.assertIsNotEnabled()
            email.performTextInput("player@example.com")
            signIn.assertIsNotEnabled()
            password.performTextInput("sample-password")
            signIn.assertIsEnabled()
        }
    }

    @Test
    fun leavingTheDemoComesBackToEmptyFields() {
        AppLaunch.launch(demo = false).use {
            compose.waitForText(text(SignInR.string.sign_in))
            email.performTextInput("player@example.com")
            password.performTextInput("sample-password")
            compose.onNodeWithText(text(SignInR.string.try_the_demo)).performScrollTo().performClick()
            compose.waitForTag(SIDEBAR)
            compose.onNodeWithContentDescription(text(R.string.account)).performClick()
            compose.onNodeWithTag(ACCOUNT_MENU_ITEM).performClick()
            compose.waitForText(text(SignInR.string.sign_in))
            email.assert(isEmpty)
            password.assert(isEmpty)
        }
    }

    private companion object {
        val isEmpty = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(""))
    }
}
