package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CriteriaTreeDragDropTest {

    @Test
    fun buildVisibleCriteriaRowsEmitsAccurateMetadataAndRespectsLeafAndCollapsedState() {
        assertEquals(emptyList(), buildVisibleCriteriaRows(persistentListOf(), persistentSetOf()))

        val criteria = sampleCriteria()
        val expandedRows = buildVisibleCriteriaRows(criteria, collapsedIds = persistentSetOf())
        assertEquals(
            listOf(
                "main-vocab",
                "sub-range",
                "sub-word-choice",
                "add-vocab",
                "main-grammar",
                "sub-accents",
                "sub-conjugation",
                "add-grammar",
                "main-exec",
                "add-exec",
            ),
            expandedRows.map { it.key },
        )

        val mainVocab = expandedRows[0] as CriteriaTreeRow.Main
        assertEquals(0, mainVocab.mainIndex)
        assertEquals(3, mainVocab.totalMainCount)
        assertTrue(mainVocab.isExpanded)

        val subRange = expandedRows[1] as CriteriaTreeRow.Sub
        assertEquals(0, subRange.mainIndex)
        assertEquals(0, subRange.subIndex)
        assertEquals(2, subRange.totalSubCount)
        assertEquals("vocab", subRange.parentId)

        assertEquals(30f, RowVerticalBounds(top = 10f, bottom = 50f).centerY)

        val addVocab = expandedRows[3] as CriteriaTreeRow.AddSub
        assertEquals(0, addVocab.mainIndex)
        assertEquals("vocab", addVocab.parentId)
        assertEquals("Vocabulary", addVocab.parentName)
        assertTrue(addVocab.hasSubCriteria)

        val addExec = expandedRows[9] as CriteriaTreeRow.AddSub
        assertEquals(2, addExec.mainIndex)
        assertFalse(addExec.hasSubCriteria)

        // Leaf main ID inside collapsedIds must stay expanded and emit its AddSub row
        val collapsedRows = buildVisibleCriteriaRows(criteria, collapsedIds = persistentSetOf("vocab", "exec"))
        assertEquals(
            listOf(
                "main-vocab",
                "main-grammar",
                "sub-accents",
                "sub-conjugation",
                "add-grammar",
                "main-exec",
                "add-exec",
            ),
            collapsedRows.map { it.key },
        )
        assertFalse((collapsedRows[0] as CriteriaTreeRow.Main).isExpanded)
        assertTrue((collapsedRows[5] as CriteriaTreeRow.Main).isExpanded)
    }

    @Test
    fun resolveCriteriaDropTargetHandlesAllMainSubAddSubGapAndBoundaryCases() {
        val criteria = sampleCriteria()
        val rows = buildVisibleCriteriaRows(criteria, collapsedIds = persistentSetOf())
        val bounds = rows.mapIndexed { index, row ->
            row.key to RowVerticalBounds(top = index * 50f, bottom = (index + 1) * 50f)
        }.toMap()

        // Empty inputs
        assertNull(
            resolveCriteriaDropTarget(
                drag = ActiveCriteriaDrag.Main(0, "vocab"),
                pointerY = 10f,
                rows = persistentListOf(),
                criteria = criteria,
                boundsByKey = bounds,
            ),
        )
        assertNull(
            resolveCriteriaDropTarget(
                drag = ActiveCriteriaDrag.Main(0, "vocab"),
                pointerY = 10f,
                rows = rows,
                criteria = criteria,
                boundsByKey = emptyMap(),
            ),
        )
        assertNull(
            resolveCriteriaDropTarget(
                drag = ActiveCriteriaDrag.Main(0, "vocab"),
                pointerY = 10f,
                rows = rows,
                criteria = criteria,
                boundsByKey = mapOf("unmatched" to RowVerticalBounds(0f, 50f)),
            ),
        )

        // Main dragged over own header, sub, and AddSub -> null
        assertNull(resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(0, "vocab"), 25f, rows, criteria, bounds))
        assertNull(resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(0, "vocab"), 75f, rows, criteria, bounds))
        assertNull(resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(0, "vocab"), 175f, rows, criteria, bounds))

        // Main dragged over another main's header, sub, and AddSub -> MoveMain
        assertEquals(
            CriteriaDropTarget.MoveMain(1, "main-grammar"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(0, "vocab"), 225f, rows, criteria, bounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveMain(1, "main-grammar"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(0, "vocab"), 275f, rows, criteria, bounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveMain(2, "main-exec"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(0, "vocab"), 475f, rows, criteria, bounds),
        )

        // Sub dragged over self -> null; over own Main when subIndex == 0 -> null; when subIndex > 0 -> MoveSub(0, 0)
        assertNull(resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 0, "range"), 75f, rows, criteria, bounds))
        assertNull(resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 0, "range"), 25f, rows, criteria, bounds))
        assertEquals(
            CriteriaDropTarget.MoveSub(0, 0, "main-vocab"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 1, "word-choice"), 25f, rows, criteria, bounds),
        )

        // Sub dragged over own AddSub: last sub -> null; earlier sub -> MoveSub(0, 1)
        assertNull(resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 1, "word-choice"), 175f, rows, criteria, bounds))
        assertEquals(
            CriteriaDropTarget.MoveSub(0, 1, "add-vocab"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 0, "range"), 175f, rows, criteria, bounds),
        )

        // Single-sub main dragged over its own AddSub -> null
        val singleSubCriteria = persistentListOf(
            Criterion(
                id = "m1",
                name = "M1",
                weight = 1.0,
                subCriteria = persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)),
            ),
        )
        val singleRows = buildVisibleCriteriaRows(singleSubCriteria, persistentSetOf())
        val singleBounds = singleRows.mapIndexed { i, r -> r.key to RowVerticalBounds(i * 50f, (i + 1) * 50f) }.toMap()
        assertNull(resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 0, "only"), 125f, singleRows, singleSubCriteria, singleBounds))

        // Sub dragged across mains: onto same subIndex, onto header, onto non-empty AddSub, onto leaf AddSub
        assertEquals(
            CriteriaDropTarget.MoveSub(1, 0, "sub-accents"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 0, "range"), 275f, rows, criteria, bounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveSub(1, 0, "main-grammar"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 1, "word-choice"), 225f, rows, criteria, bounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveSub(1, 2, "add-grammar"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 0, "range"), 375f, rows, criteria, bounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveSub(2, 0, "add-exec"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Sub(0, 1, "word-choice"), 475f, rows, criteria, bounds),
        )

        // Sub dragged onto collapsed main header
        val collapsedGrammarRows = buildVisibleCriteriaRows(criteria, persistentSetOf("grammar"))
        val collapsedBounds = collapsedGrammarRows.mapIndexed { i, r ->
            r.key to RowVerticalBounds(i * 50f, (i + 1) * 50f)
        }.toMap()
        assertEquals(
            CriteriaDropTarget.MoveSub(1, 0, "main-grammar"),
            resolveCriteriaDropTarget(
                drag = ActiveCriteriaDrag.Sub(0, 1, "word-choice"),
                pointerY = collapsedBounds.getValue("main-grammar").centerY,
                rows = collapsedGrammarRows,
                criteria = criteria,
                boundsByKey = collapsedBounds,
            ),
        )

        // Exact edges and unsorted row input
        val reversedRows = rows.reversed().toImmutableList()
        assertEquals(
            CriteriaDropTarget.MoveMain(0, "main-vocab"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(2, "exec"), 0f, reversedRows, criteria, bounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveMain(2, "main-exec"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(0, "vocab"), 500f, reversedRows, criteria, bounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveMain(0, "main-vocab"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(2, "exec"), 50f, rows, criteria, bounds),
        )

        // Vertical gap between rows resolves to nearest row, never jumping to last row
        val gappedRows = persistentListOf(rows[0], rows[4])
        val gappedBounds = mapOf(
            rows[0].key to RowVerticalBounds(top = 0f, bottom = 48f),
            rows[4].key to RowVerticalBounds(top = 52f, bottom = 100f),
        )
        assertEquals(
            CriteriaDropTarget.MoveMain(0, "main-vocab"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(2, "exec"), 49f, gappedRows, criteria, gappedBounds),
        )
        assertEquals(
            CriteriaDropTarget.MoveMain(1, "main-grammar"),
            resolveCriteriaDropTarget(ActiveCriteriaDrag.Main(2, "exec"), 51f, gappedRows, criteria, gappedBounds),
        )

        // Stale out-of-bounds row in rows list returns null safely
        val twoMainCriteria = criteria.take(2).let { persistentListOf(it[0], it[1]) }
        assertNull(
            resolveCriteriaDropTarget(
                drag = ActiveCriteriaDrag.Main(0, "vocab"),
                pointerY = 475f,
                rows = rows,
                criteria = twoMainCriteria,
                boundsByKey = bounds,
            ),
        )
    }

    @Test
    fun applyCriteriaDropResolvesByIdAutoExpandsCollapsedTargetAndHandlesStaleIndices() {
        val criteria = sampleCriteria()

        // Even if ActiveCriteriaDrag carries stale indices, applyCriteriaDrop resolves by criterionId
        val mainDrop = assertNotNull(
            applyCriteriaDrop(
                criteria = criteria,
                collapsedIds = persistentSetOf("vocab"),
                drag = ActiveCriteriaDrag.Main(mainIndex = 99, criterionId = "vocab"),
                target = CriteriaDropTarget.MoveMain(toMainIndex = 2, highlightRowKey = "main-exec"),
            ),
        )
        assertEquals(listOf("grammar", "exec", "vocab"), mainDrop.updatedCriteria.map { it.id })
        assertEquals(persistentSetOf("vocab"), mainDrop.updatedCollapsedIds)

        // Moving sub into a collapsed target main auto-expands the target main
        val subDropIntoCollapsed = assertNotNull(
            applyCriteriaDrop(
                criteria = criteria,
                collapsedIds = persistentSetOf("grammar"),
                drag = ActiveCriteriaDrag.Sub(mainIndex = 99, subIndex = 99, criterionId = "range"),
                target = CriteriaDropTarget.MoveSub(toMainIndex = 1, toSubIndex = 0, highlightRowKey = "main-grammar"),
            ),
        )
        assertEquals(
            listOf("range", "accents", "conjugation"),
            subDropIntoCollapsed.updatedCriteria[1].subCriteria.map { it.id },
        )
        assertTrue(WeightMath.sumsToTotal(subDropIntoCollapsed.updatedCriteria[1].subCriteria.map { it.weight }))
        assertEquals(persistentSetOf(), subDropIntoCollapsed.updatedCollapsedIds)

        // Missing criterionId or mismatched drag/target returns null safely
        assertNull(
            applyCriteriaDrop(
                criteria = criteria,
                collapsedIds = persistentSetOf(),
                drag = ActiveCriteriaDrag.Main(0, "missing"),
                target = CriteriaDropTarget.MoveMain(1, "main-grammar"),
            ),
        )
        assertNull(
            applyCriteriaDrop(
                criteria = criteria,
                collapsedIds = persistentSetOf(),
                drag = ActiveCriteriaDrag.Sub(0, 0, "range"),
                target = CriteriaDropTarget.MoveMain(1, "main-grammar"),
            ),
        )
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
