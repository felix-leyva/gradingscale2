package de.felixlf.gradingscale2.features.rubric.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListItem
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RubricListContentTest {
    private val rubrics = RubricListUIState(
        isLoading = false,
        drafts = persistentListOf(RubricListItem(id = "d1", name = "Presentation", subject = null)),
        rubrics = persistentListOf(RubricListItem(id = "r1", name = "Oral exam", subject = null)),
    )

    @Test
    fun `The title and both groups are headings and there is no arrow`() = runList(rubrics) {
        listOf("Rubrics", "DRAFTS", "RUBRICS").forEach { onNodeWithText(it).assert(isHeading()) }
        onNode(hasContentDescription("Back", substring = true)).assertDoesNotExist()
    }

    /** A phone on its side: the text is higher than what the title leaves, and the button floats over its end. */
    @Test
    fun `At 200 percent text the empty list scrolls clear of the button`() {
        val empty = RubricListUIState(isLoading = false, drafts = persistentListOf(), rubrics = persistentListOf())
        runList(empty, width = 520, height = 312, fontScale = 2f) {
            val body = onNodeWithText("Create your first rubric with “New rubric”.").performScrollTo()
            waitForIdle()
            val button = onNodeWithContentDescription("New rubric").getUnclippedBoundsInRoot()
            assertTrue(body.getUnclippedBoundsInRoot().bottom <= button.top, "${body.getUnclippedBoundsInRoot()} under $button")
        }
        runList(empty, width = 300, height = 312, fontScale = 2f) {
            val body = onNodeWithText("Create your first rubric with “New rubric”.")
            val before = body.getUnclippedBoundsInRoot().top
            body.performScrollTo()
            assertTrue(body.getUnclippedBoundsInRoot().top < before, "it scrolls")
        }
    }

    private fun runList(
        uiState: RubricListUIState,
        width: Int = 400,
        height: Int = 800,
        fontScale: Float = 1f,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                AppTheme {
                    RubricListContent(uiState, CriteriaTreeLayout.Phone, onCreateRubric = {}, onOpenRubric = {})
                }
            }
        }
        waitForIdle()
        block()
    }
}
