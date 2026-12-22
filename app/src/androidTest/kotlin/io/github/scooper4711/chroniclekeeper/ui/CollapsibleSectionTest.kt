package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.screens.Folds
import io.github.scooper4711.chroniclekeeper.screens.MemoryFolds
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A section's fold, kept wherever the section is drawn (#98), and its title as a heading. */
@RunWith(AndroidJUnit4::class)
class CollapsibleSectionTest {
    @get:Rule
    val compose = createComposeRule()

    private val folds = MemoryFolds()
    private val isWide = mutableStateOf(false)

    /** The wide page draws the section in another column: here, a Row in place of a Column. */
    @Test
    fun aFoldIsKeptWhenTheSectionMovesToAnotherParent() {
        show()
        compose.onNodeWithTag(sectionToggleTag(ID)).performClick()
        compose.onNodeWithText(CONTENT).assertDoesNotExist()
        compose.runOnIdle { isWide.value = true }
        compose.onNodeWithText(CONTENT).assertDoesNotExist()
        assertTrue(folds.isFolded(Folds.sectionKey(ID)))
        compose.onNodeWithTag(sectionToggleTag(ID)).performClick()
        compose.onNodeWithText(CONTENT).assertExists()
    }

    @Test
    fun theTitleIsAHeading() {
        show()
        compose.onNodeWithTag(sectionToggleTag(ID))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    private fun show() = compose.setContent {
        CompositionLocalProvider(LocalFolds provides folds) {
            if (isWide.value) Row { Section() } else Column { Section() }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Section() = CollapsibleSection("Boons", ID) { Text(CONTENT) }

    private companion object {
        const val ID = "boons"
        const val CONTENT = "What the section holds"
    }
}
