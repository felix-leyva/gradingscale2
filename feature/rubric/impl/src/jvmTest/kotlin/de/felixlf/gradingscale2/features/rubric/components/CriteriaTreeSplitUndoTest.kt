package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** JVM only: the snackbar text is a real resource. */
@OptIn(ExperimentalTestApi::class)
class CriteriaTreeSplitUndoTest {
    private val before = persistentListOf(
        Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 0.6,
            subCriteria = persistentListOf(Criterion(id = "range", name = "Range", weight = 1.0)),
        ),
        Criterion(id = "exec", name = " ", weight = 0.4),
    )
    private var criteria = before

    /** The drop empties the collapsed "Vocabulary", so its collapsed state is lost unless Undo brings it back. */
    @Test
    fun `Undo restores the criteria and the collapsed rows`() = runComposeUiTest {
        val state = CriteriaTreeState(initialCollapsedIds = persistentSetOf("vocab"))
        val callbacks = CriteriaTreeCallbacks(
            onCriteriaChange = { criteria = it },
            onWeightClick = {},
            confirmSplit = { _, proceed -> true.also { proceed() } },
        )
        lateinit var undoController: CriteriaTreeUndoController
        setContent {
            val scope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }
            undoController = remember {
                CriteriaTreeUndoController(state, snackbarHostState, scope, PendingUndos(), getLatestCallbacks = { callbacks })
            }
            AppTheme { SnackbarHost(snackbarHostState) }
        }
        val coordinator = CriteriaSplitCoordinator(
            state = state,
            getLatestCriteria = { criteria },
            getLatestCallbacks = { callbacks },
            onSplitResult = { undoController.handleSplitResult(it) },
        )

        runOnIdle {
            coordinator.drop(
                CriteriaDrop(
                    drag = ActiveCriteriaDrag.Sub(mainIndex = 0, subIndex = 0, criterionId = "range"),
                    target = CriteriaDropTarget.MoveSub(toMainIndex = 1, toSubIndex = 0, highlightRowKey = "main-exec"),
                ),
            )
        }
        assertEquals(listOf("range"), criteria[1].subCriteria.map { it.id })
        assertEquals(persistentSetOf(), state.collapsedIds)

        waitUntilExactlyOneExists(hasText("Grades for “Name missing” deleted"))
        onNodeWithText("Undo").performClick()
        waitForIdle()

        assertEquals(before, criteria)
        assertEquals(persistentSetOf("vocab"), state.collapsedIds)
    }
}
