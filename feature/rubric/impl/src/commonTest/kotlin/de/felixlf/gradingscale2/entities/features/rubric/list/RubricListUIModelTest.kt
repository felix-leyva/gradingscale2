package de.felixlf.gradingscale2.entities.features.rubric.list

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

class RubricListUIModelTest {
    private fun rubric(id: String, isDraft: Boolean, subject: String? = null) =
        Rubric(id = id, name = "Rubric $id", subject = subject, gradeScaleId = "s", criteria = persistentListOf(), isDraft = isDraft)

    @Test
    fun list_splitsByDraftKeepingOrder() = runTest {
        val rubrics = MutableStateFlow<ImmutableList<Rubric>>(
            persistentListOf(rubric("a", isDraft = false, subject = "Spanish"), rubric("d", isDraft = true), rubric("b", isDraft = false)),
        )
        val sut = RubricListUIModelImpl(
            scope = backgroundScope,
            getRubrics = { rubrics },
            getImportedItems = { flowOf(persistentListOf()) },
        )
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
    fun list_saysWhichRubricsAreImported() = runTest {
        val origin = ImportedItem(SharedType.Rubrics, "b", "share", "DE", "Berlin", 1)
        val scaleOrigin = ImportedItem(SharedType.GradeScales, "a", "share", "DE", null, 1)
        val rubrics = persistentListOf(rubric("a", isDraft = false), rubric("b", isDraft = false))
        val sut = RubricListUIModelImpl(
            scope = backgroundScope,
            getRubrics = { flowOf(rubrics) },
            getImportedItems = { flowOf(persistentListOf(scaleOrigin, origin)) },
        )

        sut.uiState.test {
            var loaded = awaitItem()
            while (loaded.rubrics.none { it.importedFrom != null }) loaded = awaitItem()
            assertEquals(listOf(null, origin), loaded.rubrics.map { it.importedFrom })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun list_loadingIsNotEmpty() {
        assertEquals(false, RubricListUIState.Loading.isEmpty)
    }
}
