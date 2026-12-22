package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.saveable.SaverScope
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CriteriaTreeStateTest {

    @Test
    fun collapseExpandAndPruningUpdateCollapsedIdsCleanly() {
        val criteria = sampleCriteria()
        val state = CriteriaTreeState(initialCollapsedIds = persistentSetOf("vocab", "exec", "stale"))

        assertEquals(persistentSetOf("vocab"), state.effectiveCollapsedIds(criteria))

        state.toggleExpanded("grammar")
        assertEquals(persistentSetOf("vocab", "grammar"), state.effectiveCollapsedIds(criteria))

        state.toggleExpanded("vocab")
        assertEquals(persistentSetOf("grammar"), state.effectiveCollapsedIds(criteria))

        state.collapseAll(criteria)
        assertEquals(persistentSetOf("vocab", "grammar"), state.collapsedIds)

        state.expandAll()
        assertEquals(persistentSetOf(), state.collapsedIds)
    }

    @Test
    fun dragLifecycleReportsMainAndSubDropsCancelAndNoTarget() {
        val criteria = sampleCriteria()
        val state = CriteriaTreeState(initialCollapsedIds = persistentSetOf("grammar"))
        val rows = buildVisibleCriteriaRows(criteria, state.collapsedIds)
        rows.forEachIndexed { index, row ->
            state.updateRowBounds(row.key, RowVerticalBounds(top = index * 50f, bottom = (index + 1) * 50f))
        }

        // updateDrag without activeDrag is a no-op
        state.updateDrag(deltaY = 200f, visibleRows = rows, criteria = criteria)
        assertNull(state.activeDrag)
        assertNull(state.hoveredTarget)

        // beginDrag without moving over another target -> finishDrag returns null and clears drag
        state.beginDrag("main-vocab", ActiveCriteriaDrag.Main(0, "vocab"))
        assertEquals(ActiveCriteriaDrag.Main(0, "vocab"), state.activeDrag)
        assertNull(state.finishDrag())
        assertNull(state.activeDrag)
        assertNull(state.hoveredTarget)

        // Main reorder via delta
        state.beginDrag("main-vocab", ActiveCriteriaDrag.Main(0, "vocab"))
        state.updateDrag(deltaY = 250f, visibleRows = rows, criteria = criteria)
        assertEquals(CriteriaDropTarget.MoveMain(2, "main-exec"), state.hoveredTarget)
        assertEquals(
            CriteriaDrop(ActiveCriteriaDrag.Main(0, "vocab"), CriteriaDropTarget.MoveMain(2, "main-exec")),
            state.finishDrag(),
        )
        assertNull(state.activeDrag)
        assertNull(state.hoveredTarget)

        // Cancel drag resets accumulated offset and target
        state.beginDrag("main-vocab", ActiveCriteriaDrag.Main(0, "vocab"))
        state.updateDrag(deltaY = 250f, visibleRows = rows, criteria = criteria)
        state.cancelDrag()
        assertNull(state.activeDrag)
        assertNull(state.hoveredTarget)
        assertNull(state.finishDrag())

        // The drop is only reported: collapsed rows change when it is made (CriteriaSplitCoordinatorTest)
        state.beginDrag("sub-word-choice", ActiveCriteriaDrag.Sub(0, 1, "word-choice"))
        state.updateDrag(deltaY = 100f, visibleRows = rows, criteria = criteria)
        assertEquals(CriteriaDropTarget.MoveSub(1, 0, "main-grammar"), state.hoveredTarget)
        assertEquals(
            CriteriaDrop(ActiveCriteriaDrag.Sub(0, 1, "word-choice"), CriteriaDropTarget.MoveSub(1, 0, "main-grammar")),
            state.finishDrag(),
        )
        assertEquals(persistentSetOf("grammar"), state.collapsedIds)

        // Removing row bounds prevents hitting that row unless fallback/nearest applies
        state.removeRowBounds("main-grammar")
        state.beginDrag("sub-range", ActiveCriteriaDrag.Sub(0, 0, "range"))
        state.updateDrag(deltaY = 250f, visibleRows = rows, criteria = criteria)
        assertEquals(CriteriaDropTarget.MoveSub(2, 0, "add-exec"), state.hoveredTarget)
        state.cancelDrag()
    }

    @Test
    fun clearStaleDragIfRemovedPreservesMatchingDragWithDistractorsAndClearsWhenMissing() {
        val criteria = sampleCriteria()
        val rows = buildVisibleCriteriaRows(criteria, persistentSetOf())
        val state = CriteriaTreeState()

        // Main present after distractors stays active
        state.beginDrag("main-exec", ActiveCriteriaDrag.Main(2, "exec"))
        state.clearStaleDragIfRemoved(rows)
        assertNotNull(state.activeDrag)

        // Sub present after distractors stays active
        state.beginDrag("sub-conjugation", ActiveCriteriaDrag.Sub(1, 1, "conjugation"))
        state.clearStaleDragIfRemoved(rows)
        assertNotNull(state.activeDrag)

        // Collapsing parent removes sub row -> clears stale drag
        val collapsedRows = buildVisibleCriteriaRows(criteria, persistentSetOf("grammar"))
        state.clearStaleDragIfRemoved(collapsedRows)
        assertNull(state.activeDrag)

        // Removing main removes main row -> clears stale drag
        state.beginDrag("main-exec", ActiveCriteriaDrag.Main(2, "exec"))
        val withoutExecRows = buildVisibleCriteriaRows(
            CriteriaTreeOperations.deleteMainCriterion(criteria, 2),
            persistentSetOf(),
        )
        state.clearStaleDragIfRemoved(withoutExecRows)
        assertNull(state.activeDrag)
    }

    @Test
    fun saverRoundTripsCollapsedIds() {
        val state = CriteriaTreeState(initialCollapsedIds = persistentSetOf("vocab", "grammar"))
        val restored = with(CriteriaTreeState.Saver) {
            val scope = SaverScope { true }
            val saved = assertNotNull(scope.save(state))
            assertNotNull(restore(saved))
        }
        assertEquals(persistentSetOf("vocab", "grammar"), restored.collapsedIds)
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
