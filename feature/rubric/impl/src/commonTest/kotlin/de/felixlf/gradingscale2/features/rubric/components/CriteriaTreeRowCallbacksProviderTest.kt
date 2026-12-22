package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CriteriaTreeRowCallbacksProviderTest {

    @Test
    fun mainAndSubCallbacksUpdateTargetWithDistractorsPresent() {
        var currentCriteria = sampleCriteria()
        val state = CriteriaTreeState()
        val visibleRows = { buildVisibleCriteriaRows(currentCriteria, state.effectiveCollapsedIds(currentCriteria)) }
        visibleRows().forEachIndexed { index, row ->
            state.updateRowBounds(row.key, RowVerticalBounds(top = index * 50f, bottom = (index + 1) * 50f))
        }

        var weightRequest: WeightEditRequest? = null
        var deleteResult: DeleteResult? = null
        var nextId = 1

        val provider = DefaultCriteriaTreeRowCallbacksProvider(
            state = state,
            getDefaultSubName = { "New sub" },
            getCreateId = { "id-${nextId++}" },
            onDeleteResult = { result ->
                deleteResult = result
                currentCriteria = result.updatedCriteria
            },
            onSplitResult = {},
            getLatestCriteria = { currentCriteria },
            getLatestVisibleRows = visibleRows,
            getLatestCallbacks = {
                CriteriaTreeCallbacks(
                    onCriteriaChange = { currentCriteria = it },
                    onWeightClick = { weightRequest = it },
                )
            },
        )

        // Target non-first main ("grammar") after distractor ("vocab")
        val grammarCallbacks = provider.mainCallbacks(currentCriteria[1])
        grammarCallbacks.onToggleExpand()
        assertEquals(setOf("grammar"), state.collapsedIds)
        grammarCallbacks.onToggleExpand()
        assertEquals(emptySet(), state.collapsedIds)

        grammarCallbacks.onNameChange("Grammar Updated")
        assertEquals("Grammar Updated", currentCriteria[1].name)

        grammarCallbacks.onWeightClick()
        assertEquals(WeightEditRequest.MainCriteria("grammar", focusedIndex = 1), weightRequest)

        grammarCallbacks.dragCallbacks.onMoveUp()
        assertEquals(listOf("grammar", "vocab", "exec"), currentCriteria.map { it.id })
        grammarCallbacks.dragCallbacks.onMoveDown()
        assertEquals(listOf("vocab", "grammar", "exec"), currentCriteria.map { it.id })

        // Main drag cancel & reorder
        grammarCallbacks.dragCallbacks.onDragStart()
        grammarCallbacks.dragCallbacks.onDragDelta(150f)
        assertNotNull(state.activeDrag)
        grammarCallbacks.dragCallbacks.onDragCancel()
        assertNull(state.activeDrag)

        // Target non-first sub ("conjugation") under non-first main ("grammar")
        val conjCallbacks = provider.subCallbacks("grammar", currentCriteria[1].subCriteria[1])
        conjCallbacks.onNameChange("Verbs")
        assertEquals("Verbs", currentCriteria[1].subCriteria[1].name)

        conjCallbacks.onWeightClick()
        assertEquals(
            WeightEditRequest.SubCriteria(parentCriterionId = "grammar", parentIndex = 1, focusedIndex = 1),
            weightRequest,
        )

        conjCallbacks.dragCallbacks.onMoveUp()
        assertEquals(listOf("conjugation", "accents"), currentCriteria[1].subCriteria.map { it.id })
        conjCallbacks.dragCallbacks.onMoveDown()
        assertEquals(listOf("accents", "conjugation"), currentCriteria[1].subCriteria.map { it.id })

        conjCallbacks.dragCallbacks.onDragStart()
        conjCallbacks.dragCallbacks.onDragDelta(-50f)
        conjCallbacks.dragCallbacks.onDragEnd()
        assertEquals(listOf("conjugation", "accents"), currentCriteria[1].subCriteria.map { it.id })

        // Add sub to non-first leaf main ("exec")
        provider.onAddSubClick("exec")
        assertEquals(listOf("id-1"), currentCriteria[2].subCriteria.map { it.id })
        assertEquals("New sub", currentCriteria[2].subCriteria.single().name)
        assertEquals(1.0, currentCriteria[2].subCriteria.single().weight)

        // Delete sub and main
        conjCallbacks.onDeleteClick()
        assertEquals("conjugation", assertNotNull(deleteResult).snapshot.target.criterion.id)
        assertEquals(listOf("accents"), currentCriteria[1].subCriteria.map { it.id })

        grammarCallbacks.onDeleteClick()
        assertEquals("grammar", assertNotNull(deleteResult).snapshot.target.criterion.id)
        assertEquals(listOf("vocab", "exec"), currentCriteria.map { it.id })
    }

    @Test
    fun noOpProviderDoesNotThrow() {
        val sample = sampleCriteria()
        val main = CriteriaTreeRowCallbacksProvider.NoOp.mainCallbacks(sample[0])
        main.onToggleExpand()
        main.onNameChange("X")
        main.onWeightClick()
        main.onDeleteClick()
        main.dragCallbacks.onMoveUp()
        main.dragCallbacks.onMoveDown()
        main.dragCallbacks.onDragStart()
        main.dragCallbacks.onDragDelta(1f)
        main.dragCallbacks.onDragEnd()
        main.dragCallbacks.onDragCancel()

        val sub = CriteriaTreeRowCallbacksProvider.NoOp.subCallbacks("vocab", sample[0].subCriteria[0])
        sub.onNameChange("Y")
        sub.onWeightClick()
        sub.onDeleteClick()
        CriteriaTreeRowCallbacksProvider.NoOp.onAddSubClick("vocab")
    }

    private fun sampleCriteria(): PersistentList<Criterion> = persistentListOf(
        Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 0.3,
            subCriteria = persistentListOf(
                Criterion(id = "range", name = "Range", weight = 0.6),
                Criterion(id = "word-choice", name = "Word choice", weight = 0.4),
            ),
        ),
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.4,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.5),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.5),
            ),
        ),
        Criterion(
            id = "exec",
            name = "Execution",
            weight = 0.3,
        ),
    )
}
