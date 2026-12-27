package de.felixlf.gradingscale2.features.rubric.list

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListItem
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class FindSharedCardTest {
    private val empty = RubricListUIState(isLoading = false, drafts = persistentListOf(), rubrics = persistentListOf())
    private val filled = empty.copy(rubrics = persistentListOf(RubricListItem(id = "r", name = "Essay", subject = null)))

    private fun list(state: RubricListUIState, onFindShared: (() -> Unit)?, isCardExpected: Boolean) =
        runDesktopComposeUiTest(width = 400, height = 800) {
            setContent {
                AppTheme {
                    RubricListContent(state, CriteriaTreeLayout.Phone, {}, {}, onFindShared = onFindShared)
                }
            }
            val card = onNodeWithText("Find shared rubrics")
            if (isCardExpected) card.performClick() else card.assertDoesNotExist()
        }

    @Test
    fun theCardLeadsToSharedRubrics_withAndWithoutOwnOnes() {
        var found = 0

        list(empty, onFindShared = { found++ }, isCardExpected = true)
        list(filled, onFindShared = { found++ }, isCardExpected = true)

        assertEquals(2, found)
    }

    @Test
    fun withoutSharing_thereIsNoCard() {
        list(empty, onFindShared = null, isCardExpected = false)
        list(filled, onFindShared = null, isCardExpected = false)
    }
}
