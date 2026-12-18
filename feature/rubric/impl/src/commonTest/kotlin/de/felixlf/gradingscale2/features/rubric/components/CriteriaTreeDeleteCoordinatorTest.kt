package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CriteriaTreeDeleteCoordinatorTest {

    @Test
    fun immediateDeleteRemovesCriterionWithExactWeightsAndPreservesUndoSnapshot() {
        var currentCriteria = sampleCriteria()
        var currentCollapsedIds = persistentSetOf("vocab", "grammar")
        var deleteResult: DeleteResult? = null

        requestCriteriaDelete(
            target = CriterionDeleteTarget(criterion = currentCriteria[0]),
            confirmDelete = null,
            getLatestCriteria = { currentCriteria },
            getLatestCollapsedIds = { currentCollapsedIds },
            onDeleted = { result ->
                deleteResult = result
                currentCriteria = result.updatedCriteria
                currentCollapsedIds = result.updatedCollapsedIds
            },
        )

        val captured = assertNotNull(deleteResult)
        assertEquals(listOf("grammar", "exec"), currentCriteria.map { it.id })
        val rescaled = currentCriteria.map { it.weight }
        listOf(4.0 / 7.0, 3.0 / 7.0).zip(rescaled).forEach { (expected, actual) ->
            assertTrue(abs(expected - actual) <= WeightMath.EPSILON, "Expected $expected, got $actual")
        }
        assertTrue(WeightMath.sumsToTotal(rescaled))
        assertEquals(persistentSetOf("grammar"), currentCollapsedIds)

        currentCriteria = captured.snapshot.previousCriteria
        currentCollapsedIds = captured.snapshot.previousCollapsedIds
        assertEquals(sampleCriteria(), currentCriteria)
        assertEquals(persistentSetOf("vocab", "grammar"), currentCollapsedIds)
    }

    @Test
    fun gatedDeleteHandlesCancellationDoubleProceedConcurrentRemovalAndFreshMetadata() {
        var currentCriteria = sampleCriteria()
        var currentCollapsedIds = persistentSetOf("vocab", "grammar")
        var onDeletedCalls = 0
        var lastResult: DeleteResult? = null
        var pendingProceed: (() -> Unit)? = null

        val subTarget = CriterionDeleteTarget(
            criterion = currentCriteria[1].subCriteria[0],
            parentCriterionId = "grammar",
        )

        // Cancelled confirmation never mutates state
        requestCriteriaDelete(
            target = subTarget,
            confirmDelete = { _, _ -> },
            getLatestCriteria = { currentCriteria },
            getLatestCollapsedIds = { currentCollapsedIds },
            onDeleted = { onDeletedCalls++ },
        )
        assertEquals(0, onDeletedCalls)
        assertEquals(sampleCriteria(), currentCriteria)

        // Gated delete with concurrent move, rename, and collapse change before proceed()
        requestCriteriaDelete(
            target = subTarget,
            confirmDelete = { receivedTarget, proceed ->
                assertEquals(subTarget, receivedTarget)
                pendingProceed = proceed
            },
            getLatestCriteria = { currentCriteria },
            getLatestCollapsedIds = { currentCollapsedIds },
            onDeleted = { result ->
                onDeletedCalls++
                lastResult = result
                currentCriteria = result.updatedCriteria
                currentCollapsedIds = result.updatedCollapsedIds
            },
        )
        assertEquals(0, onDeletedCalls)

        currentCriteria = CriteriaTreeOperations.moveMainCriterion(currentCriteria, fromIndex = 1, toIndex = 0)
        currentCriteria = CriteriaTreeOperations.renameSubCriterion(
            criteria = currentCriteria,
            mainIndex = 0,
            subIndex = 0,
            name = "Accents Renamed",
        )
        currentCollapsedIds = persistentSetOf("vocab")

        pendingProceed?.invoke()
        // Calling proceed a second time must be an idempotent no-op
        pendingProceed?.invoke()

        assertEquals(1, onDeletedCalls)
        val captured = assertNotNull(lastResult)
        assertEquals("Accents Renamed", captured.snapshot.target.criterion.name)
        assertEquals(persistentSetOf("vocab"), captured.snapshot.previousCollapsedIds)
        assertEquals(listOf("conjugation"), currentCriteria[0].subCriteria.map { it.id })
        assertEquals(listOf(1.0), currentCriteria[0].subCriteria.map { it.weight })

        // Deleting sole sub of collapsed main prunes that main ID from updatedCollapsedIds while retaining it in snapshot
        val vocabSubTarget = CriterionDeleteTarget(
            criterion = currentCriteria[1].subCriteria[0],
            parentCriterionId = "vocab",
        )
        val vocabDelete = assertNotNull(
            executeCriteriaDelete(currentCriteria, persistentSetOf("vocab"), vocabSubTarget),
        )
        assertEquals(persistentSetOf(), vocabDelete.updatedCollapsedIds)
        assertEquals(persistentSetOf("vocab"), vocabDelete.snapshot.previousCollapsedIds)

        // Concurrent removal before proceed() leaves state untouched
        var removedBeforeProceedCalls = 0
        var staleProceed: (() -> Unit)? = null
        requestCriteriaDelete(
            target = CriterionDeleteTarget(criterion = currentCriteria[2]),
            confirmDelete = { _, proceed -> staleProceed = proceed },
            getLatestCriteria = { currentCriteria },
            getLatestCollapsedIds = { currentCollapsedIds },
            onDeleted = { removedBeforeProceedCalls++ },
        )
        currentCriteria = CriteriaTreeOperations.deleteMainCriterion(currentCriteria, mainIndex = 2)
        staleProceed?.invoke()
        assertEquals(0, removedBeforeProceedCalls)
    }

    @Test
    fun criterionDeleteTargetPropertiesAndDirectExecuteEdgeCases() {
        val criteria = sampleCriteria()

        val vocabTarget = CriterionDeleteTarget(criterion = criteria[0])
        assertTrue(vocabTarget.isMain)
        assertEquals(1, vocabTarget.subCriteriaCount)

        val grammarTarget = CriterionDeleteTarget(criterion = criteria[1])
        assertTrue(grammarTarget.isMain)
        assertEquals(2, grammarTarget.subCriteriaCount)

        val execTarget = CriterionDeleteTarget(criterion = criteria[2])
        assertTrue(execTarget.isMain)
        assertEquals(0, execTarget.subCriteriaCount)

        val subTarget = CriterionDeleteTarget(
            criterion = criteria[1].subCriteria[0],
            parentCriterionId = "grammar",
        )
        assertFalse(subTarget.isMain)
        assertEquals(0, subTarget.subCriteriaCount)

        // Deleting sole remaining main yields empty criteria and empty collapsedIds
        val singleMain = persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0))
        val soleResult = assertNotNull(
            executeCriteriaDelete(singleMain, persistentSetOf(), CriterionDeleteTarget(singleMain.single())),
        )
        assertTrue(soleResult.updatedCriteria.isEmpty())
        assertEquals(persistentSetOf(), soleResult.updatedCollapsedIds)
        assertEquals(singleMain, soleResult.snapshot.previousCriteria)

        // Missing main, missing parent, missing sub -> null
        assertNull(
            executeCriteriaDelete(
                criteria,
                persistentSetOf(),
                CriterionDeleteTarget(Criterion(id = "missing", name = "Missing", weight = 0.0)),
            ),
        )
        assertNull(
            executeCriteriaDelete(
                criteria,
                persistentSetOf(),
                CriterionDeleteTarget(criteria[1].subCriteria[0], parentCriterionId = "missing-parent"),
            ),
        )
        assertNull(
            executeCriteriaDelete(
                criteria,
                persistentSetOf(),
                CriterionDeleteTarget(
                    Criterion(id = "missing-sub", name = "Missing", weight = 0.0),
                    parentCriterionId = "grammar",
                ),
            ),
        )
    }

    private fun sampleCriteria(): PersistentList<Criterion> = persistentListOf(
        Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 0.3,
            subCriteria = persistentListOf(
                Criterion(id = "range", name = "Range", weight = 1.0),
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
