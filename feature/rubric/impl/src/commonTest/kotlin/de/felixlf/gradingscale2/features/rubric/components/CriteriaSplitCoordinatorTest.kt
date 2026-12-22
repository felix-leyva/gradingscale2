package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Driven through the real row callbacks, so add and drop cannot take a path around the question. */
class CriteriaSplitCoordinatorTest {
    private var criteria = sampleCriteria()
    private val state = CriteriaTreeState(initialCollapsedIds = persistentSetOf("grammar"))
    private val splits = mutableListOf<CriterionSplit>()
    private val proceeds = mutableListOf<() -> Unit>()
    private val results = mutableListOf<SplitResult>()
    private var gradedIds = setOf("exec")

    /** Same rule as the editor: only a criterion with grades opens a question. */
    private val askWhenGraded: (CriterionSplit, () -> Unit) -> Boolean = { split, proceed ->
        val hasGrades = split.criterion.id in gradedIds
        if (hasGrades) {
            splits += split
            proceeds += proceed
        }
        hasGrades
    }
    private var confirmSplit: ((CriterionSplit, () -> Unit) -> Boolean)? = askWhenGraded

    private val provider = DefaultCriteriaTreeRowCallbacksProvider(
        state = state,
        getDefaultSubName = { "New sub" },
        getCreateId = { "new-sub" },
        onDeleteResult = {},
        onSplitResult = { result ->
            results += result
            criteria = result.updatedCriteria
            state.collapsedIds = result.updatedCollapsedIds
        },
        getLatestCriteria = { criteria },
        getLatestVisibleRows = ::visibleRows,
        getLatestCallbacks = {
            CriteriaTreeCallbacks(onCriteriaChange = { criteria = it }, onWeightClick = {}, confirmSplit = confirmSplit)
        },
    )

    @Test
    fun addSub_onGradedLeaf_asksAndChangesNothing() {
        provider.onAddSubClick("exec")

        assertEquals(listOf<CriterionSplit>(CriterionSplit.AddSub(sampleCriteria()[2])), splits)
        assertEquals(sampleCriteria(), criteria)
        assertTrue(results.isEmpty())
    }

    @Test
    fun addSub_withoutGrades_changesAtOnceWithoutUndo() {
        gradedIds = setOf("vocab")

        provider.onAddSubClick("exec")

        assertTrue(splits.isEmpty())
        assertEquals(listOf("new-sub"), criteria[2].subCriteria.map { it.id })
        assertTrue(results.isEmpty())
    }

    @Test
    fun addSub_withoutConfirmSplit_neverAsks() {
        confirmSplit = null

        provider.onAddSubClick("exec")

        assertEquals(listOf("new-sub"), criteria[2].subCriteria.map { it.id })
        assertTrue(results.isEmpty())
    }

    @Test
    fun addSub_toMainWithSubs_neverAsks() {
        gradedIds = setOf("vocab", "exec")

        provider.onAddSubClick("vocab")

        assertTrue(splits.isEmpty())
        assertEquals(listOf("range", "word-choice", "new-sub"), criteria[0].subCriteria.map { it.id })
    }

    @Test
    fun addSub_unknownParent_doesNothing() {
        provider.onAddSubClick("gone")

        assertEquals(sampleCriteria(), criteria)
        assertTrue(splits.isEmpty())
    }

    @Test
    fun dropSub_onGradedLeaf_asks() {
        listOf("main-exec", "add-exec").forEach { targetRowKey ->
            splits.clear()

            dragOnto(subId = "range", targetRowKey = targetRowKey)

            assertEquals(
                listOf<CriterionSplit>(CriterionSplit.MoveSub(sampleCriteria()[2], movedName = "Range")),
                splits,
                targetRowKey,
            )
            assertEquals(sampleCriteria(), criteria, targetRowKey)
            assertNull(state.activeDrag, targetRowKey)
        }
    }

    @Test
    fun dropSub_onMainWithSubs_movesAtOnceAndExpandsIt() {
        gradedIds = setOf("vocab", "grammar", "exec")

        dragOnto(subId = "range", targetRowKey = "main-grammar")

        assertTrue(splits.isEmpty())
        assertEquals(listOf("range", "accents", "conjugation"), criteria[1].subCriteria.map { it.id })
        assertEquals(persistentSetOf(), state.collapsedIds)
        assertTrue(results.isEmpty())
    }

    @Test
    fun dropMain_onGradedLeaf_neverAsks() {
        val row = provider.mainCallbacks(criteria[0]).dragCallbacks
        layOutRows()
        row.onDragStart()
        row.onDragDelta(distance(from = "main-vocab", to = "main-exec"))
        row.onDragEnd()

        assertTrue(splits.isEmpty())
        assertEquals(listOf("grammar", "exec", "vocab"), criteria.map { it.id })
    }

    @Test
    fun proceed_usesNewestCriteria() {
        provider.onAddSubClick("exec")
        criteria = CriteriaTreeOperations.renameMainCriterion(criteria, mainIndex = 2, name = "Execution 2")

        proceeds.single().invoke()

        assertEquals("Execution 2", criteria[2].name)
        assertEquals(listOf("new-sub"), criteria[2].subCriteria.map { it.id })
        assertEquals("Execution 2", results.single().splitCriterion.name)
    }

    @Test
    fun proceed_afterDrop_findsTheTargetByIdNotByPosition() {
        dragOnto(subId = "range", targetRowKey = "main-exec")
        criteria = CriteriaTreeOperations.moveMainCriterion(criteria, fromIndex = 2, toIndex = 0)

        proceeds.single().invoke()

        assertEquals(listOf("exec", "vocab", "grammar"), criteria.map { it.id })
        assertEquals(listOf("range"), criteria[0].subCriteria.map { it.id })
        assertEquals(listOf("word-choice"), criteria[1].subCriteria.map { it.id })
    }

    @Test
    fun proceed_twice_splitsOnce() {
        provider.onAddSubClick("exec")

        proceeds.single().invoke()
        proceeds.single().invoke()

        assertEquals(listOf("new-sub"), criteria[2].subCriteria.map { it.id })
        assertEquals(1, results.size)
    }

    @Test
    fun proceed_whenTargetIsGone_doesNothing() {
        provider.onAddSubClick("exec")
        dragOnto(subId = "range", targetRowKey = "main-exec")
        criteria = CriteriaTreeOperations.deleteMainCriterion(criteria, mainIndex = 2)
        val withoutTarget = criteria

        proceeds.forEach { it() }

        assertEquals(2, proceeds.size)
        assertEquals(withoutTarget, criteria)
        assertTrue(results.isEmpty())
    }

    @Test
    fun cancel_keepsTreeAndCollapsedRows() {
        state.collapsedIds = persistentSetOf("vocab", "grammar")
        provider.onAddSubClick("exec")
        state.collapsedIds = persistentSetOf("grammar")
        dragOnto(subId = "range", targetRowKey = "main-exec")

        assertEquals(2, splits.size)
        assertEquals(sampleCriteria(), criteria)
        assertEquals(persistentSetOf("grammar"), state.collapsedIds)
        assertNull(state.activeDrag)
        assertNull(state.hoveredTarget)
    }

    @Test
    fun proceed_reportsTheStateBeforeTheSplitForUndo() {
        dragOnto(subId = "range", targetRowKey = "main-exec")

        proceeds.single().invoke()

        val result = results.single()
        assertEquals(listOf("range"), result.updatedCriteria[2].subCriteria.map { it.id })
        assertEquals(sampleCriteria(), result.previousCriteria)
        assertEquals(persistentSetOf("grammar"), result.previousCollapsedIds)
    }

    @Test
    fun findSplitLeaf_reportsOnlyALeafThatGetsItsFirstSub() {
        val before = sampleCriteria()
        val operations = CriteriaTreeOperations

        assertNull(findSplitLeaf(before, before))
        assertNull(findSplitLeaf(before, operations.addSubCriterion(before, mainIndex = 0, newId = "new", defaultName = "New")))
        assertNull(findSplitLeaf(before, operations.addMainCriterion(before, newId = "new", defaultName = "New")))
        assertNull(findSplitLeaf(before, operations.deleteMainCriterion(before, mainIndex = 2)))
        assertNull(findSplitLeaf(before, operations.renameMainCriterion(before, mainIndex = 2, name = "Other")))

        val withoutVocabSubs = operations.deleteSubCriterion(
            operations.moveSubCriterion(before, fromMainIndex = 0, fromSubIndex = 0, toMainIndex = 1, toSubIndex = 0),
            mainIndex = 0,
            subIndex = 0,
        )
        assertNull(findSplitLeaf(before, withoutVocabSubs))

        val withNewSub = operations.addSubCriterion(before, mainIndex = 2, newId = "new", defaultName = "New")
        assertEquals(before[2], findSplitLeaf(before, withNewSub))
        val withMovedSub = operations.moveSubCriterion(before, fromMainIndex = 0, fromSubIndex = 0, toMainIndex = 2, toSubIndex = 0)
        assertEquals(before[2], findSplitLeaf(before, withMovedSub))
    }

    private fun dragOnto(subId: String, targetRowKey: String) {
        val main = criteria.first { main -> main.subCriteria.any { it.id == subId } }
        val row = provider.subCallbacks(main.id, main.subCriteria.first { it.id == subId }).dragCallbacks
        layOutRows()
        row.onDragStart()
        row.onDragDelta(distance(from = "sub-$subId", to = targetRowKey))
        row.onDragEnd()
    }

    private fun visibleRows() = buildVisibleCriteriaRows(criteria, state.effectiveCollapsedIds(criteria))

    private fun layOutRows() = visibleRows().forEachIndexed { index, row ->
        state.updateRowBounds(row.key, RowVerticalBounds(top = index * ROW_HEIGHT, bottom = (index + 1) * ROW_HEIGHT))
    }

    private fun distance(from: String, to: String): Float {
        val keys = visibleRows().map { it.key }
        return (keys.indexOf(to) - keys.indexOf(from)) * ROW_HEIGHT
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
        Criterion(id = "exec", name = "Execution", weight = 0.3),
    )

    private companion object {
        const val ROW_HEIGHT = 50f
    }
}
