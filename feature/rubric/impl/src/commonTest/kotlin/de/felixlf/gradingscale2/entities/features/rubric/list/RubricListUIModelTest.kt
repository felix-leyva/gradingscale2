package de.felixlf.gradingscale2.entities.features.rubric.list

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RubricListUIModelTest {
    private fun rubric(id: String, isDraft: Boolean, subject: String? = null) =
        Rubric(id = id, name = "Rubric $id", subject = subject, gradeScaleId = "s", criteria = persistentListOf(), isDraft = isDraft)

    @Test
    fun list_splitsByDraftKeepingOrder() = runTest {
        val rubrics = MutableStateFlow<ImmutableList<Rubric>>(
            persistentListOf(rubric("a", isDraft = false, subject = "Spanish"), rubric("d", isDraft = true), rubric("b", isDraft = false)),
        )
        val sut = RubricListUIModelImpl(scope = backgroundScope, getRubrics = { rubrics })
        sut.uiState.test {
            assertEquals(RubricListUIState.Loading, awaitItem())
            val loaded = awaitItem()
            assertEquals(listOf(RubricListItem("d", "Rubric d", null)), loaded.drafts)
            assertEquals(listOf(RubricListItem("a", "Rubric a", "Spanish"), RubricListItem("b", "Rubric b", null)), loaded.rubrics)
            rubrics.value = persistentListOf()
            val empty = awaitItem()
            assertTrue(empty.isEmpty)
            assertTrue(empty.drafts.isEmpty() && empty.rubrics.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun list_loadingIsNotEmpty() {
        assertEquals(false, RubricListUIState.Loading.isEmpty)
    }
}
