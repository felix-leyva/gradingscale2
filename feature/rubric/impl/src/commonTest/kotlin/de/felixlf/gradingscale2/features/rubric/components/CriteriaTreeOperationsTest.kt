package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CriteriaTreeOperationsTest {

    @Test
    fun addMainCriterionProducesExactSpecWeightsAndPreservesExistingSubs() {
        val emptyAdded = CriteriaTreeOperations.addMainCriterion(
            criteria = persistentListOf(),
            newId = "m1",
            defaultName = "Vocabulary",
        )
        assertEquals(1, emptyAdded.size)
        assertEquals(1.0, emptyAdded.single().weight)

        val twoAdded = CriteriaTreeOperations.addMainCriterion(
            criteria = emptyAdded,
            newId = "m2",
            defaultName = "Grammar",
        )
        assertEquals(listOf(0.5, 0.5), twoAdded.map { it.weight })

        val threeEqual = CriteriaTreeOperations.addMainCriterion(
            criteria = twoAdded,
            newId = "m3",
            defaultName = "Execution",
        )
        assertExactThirds(threeEqual)

        val sampleAdded = CriteriaTreeOperations.addMainCriterion(
            criteria = sampleCriteria(),
            newId = "m4",
            defaultName = "Pronunciation",
        )
        assertWeightsClose(listOf(0.225, 0.3, 0.225, 0.25), sampleAdded)
        assertEquals("m4", sampleAdded.last().id)
        assertEquals("Pronunciation", sampleAdded.last().name)
        assertTrue(sampleAdded.last().subCriteria.isEmpty())
        assertEquals(listOf("range", "word-choice"), sampleAdded[0].subCriteria.map { it.id })

        val zeroMainAdded = CriteriaTreeOperations.addMainCriterion(
            criteria = persistentListOf(
                Criterion(id = "z1", name = "One", weight = 1.0),
                Criterion(id = "z2", name = "Two", weight = 0.0),
            ),
            newId = "z3",
            defaultName = "Three",
        )
        assertWeightsClose(listOf(2.0 / 3.0, 0.0, 1.0 / 3.0), zeroMainAdded)
        assertEquals(0.0, zeroMainAdded[1].weight)
    }

    @Test
    fun addSubCriterionProducesExactWeightsAndValidatesBounds() {
        val initial = persistentListOf(
            Criterion(id = "m1", name = "Grammar", weight = 0.4),
            Criterion(id = "m2", name = "Execution", weight = 0.6),
        )
        assertSame(initial, CriteriaTreeOperations.addSubCriterion(initial, -1, "s", "Sub"))
        assertSame(initial, CriteriaTreeOperations.addSubCriterion(initial, 2, "s", "Sub"))
        assertSame(persistentListOf(), CriteriaTreeOperations.addSubCriterion(persistentListOf(), 0, "s", "Sub"))

        val firstSub = CriteriaTreeOperations.addSubCriterion(
            criteria = initial,
            mainIndex = 0,
            newId = "s1",
            defaultName = "Accents",
        )
        assertEquals(listOf(0.4, 0.6), firstSub.map { it.weight })
        assertEquals(listOf(1.0), firstSub[0].subCriteria.map { it.weight })

        val secondSub = CriteriaTreeOperations.addSubCriterion(
            criteria = firstSub,
            mainIndex = 0,
            newId = "s2",
            defaultName = "Conjugation",
        )
        assertEquals(listOf(0.5, 0.5), secondSub[0].subCriteria.map { it.weight })

        val thirdSub = CriteriaTreeOperations.addSubCriterion(
            criteria = secondSub,
            mainIndex = 0,
            newId = "s3",
            defaultName = "Sentence structure",
        )
        assertExactThirds(thirdSub[0].subCriteria)
        assertEquals(listOf(0.4, 0.6), thirdSub.map { it.weight })

        val fromSixtyForty = CriteriaTreeOperations.addSubCriterion(
            criteria = sampleCriteria(),
            mainIndex = 0,
            newId = "s3",
            defaultName = "Fluency",
        )
        assertWeightsClose(listOf(0.4, 4.0 / 15.0, 1.0 / 3.0), fromSixtyForty[0].subCriteria)

        val zeroSubParent = persistentListOf(
            Criterion(
                id = "m1",
                name = "M1",
                weight = 1.0,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "S1", weight = 1.0),
                    Criterion(id = "s2", name = "S2", weight = 0.0),
                ),
            ),
        )
        val zeroSubAdded = CriteriaTreeOperations.addSubCriterion(zeroSubParent, 0, "s3", "S3")
        assertWeightsClose(listOf(2.0 / 3.0, 0.0, 1.0 / 3.0), zeroSubAdded[0].subCriteria)
    }

    @Test
    fun renameHandlesBlankNamesSameNameIdentityAndOutOfBounds() {
        val initial = sampleCriteria()
        assertSame(initial, CriteriaTreeOperations.renameMainCriterion(initial, -1, "X"))
        assertSame(initial, CriteriaTreeOperations.renameMainCriterion(initial, 3, "X"))
        assertSame(initial, CriteriaTreeOperations.renameMainCriterion(initial, 0, "Vocabulary"))

        assertSame(initial, CriteriaTreeOperations.renameSubCriterion(initial, -1, 0, "X"))
        assertSame(initial, CriteriaTreeOperations.renameSubCriterion(initial, 3, 0, "X"))
        assertSame(initial, CriteriaTreeOperations.renameSubCriterion(initial, 0, -1, "X"))
        assertSame(initial, CriteriaTreeOperations.renameSubCriterion(initial, 0, 2, "X"))
        assertSame(initial, CriteriaTreeOperations.renameSubCriterion(initial, 2, 0, "X"))
        assertSame(initial, CriteriaTreeOperations.renameSubCriterion(initial, 0, 0, "Range"))

        val blankMain = CriteriaTreeOperations.renameMainCriterion(initial, mainIndex = 0, name = "")
        assertEquals("", blankMain[0].name)

        val blankSub = CriteriaTreeOperations.renameSubCriterion(blankMain, mainIndex = 0, subIndex = 1, name = "   ")
        assertEquals("   ", blankSub[0].subCriteria[1].name)
    }

    @Test
    fun deleteOperationsRescaleExactWeightsHandleZerosAndOutOfBounds() {
        val initial = sampleCriteria()
        assertSame(initial, CriteriaTreeOperations.deleteMainCriterion(initial, -1))
        assertSame(initial, CriteriaTreeOperations.deleteMainCriterion(initial, 3))
        assertSame(initial, CriteriaTreeOperations.deleteSubCriterion(initial, -1, 0))
        assertSame(initial, CriteriaTreeOperations.deleteSubCriterion(initial, 3, 0))
        assertSame(initial, CriteriaTreeOperations.deleteSubCriterion(initial, 0, -1))
        assertSame(initial, CriteriaTreeOperations.deleteSubCriterion(initial, 0, 2))
        assertSame(initial, CriteriaTreeOperations.deleteSubCriterion(initial, 2, 0))

        val afterDeleteGrammar = CriteriaTreeOperations.deleteMainCriterion(initial, mainIndex = 1)
        assertEquals(listOf("vocab", "exec"), afterDeleteGrammar.map { it.id })
        assertEquals(listOf(0.5, 0.5), afterDeleteGrammar.map { it.weight })

        val afterDeleteVocab = CriteriaTreeOperations.deleteMainCriterion(initial, mainIndex = 0)
        assertEquals(listOf("grammar", "exec"), afterDeleteVocab.map { it.id })
        assertWeightsClose(listOf(4.0 / 7.0, 3.0 / 7.0), afterDeleteVocab)

        val allZerosRemaining = persistentListOf(
            Criterion(id = "m1", name = "Full", weight = 1.0),
            Criterion(id = "m2", name = "ZeroA", weight = 0.0),
            Criterion(id = "m3", name = "ZeroB", weight = 0.0),
        )
        val afterDeleteFullMain = CriteriaTreeOperations.deleteMainCriterion(allZerosRemaining, mainIndex = 0)
        assertEquals(listOf(0.5, 0.5), afterDeleteFullMain.map { it.weight })

        val afterDeleteLastMain = CriteriaTreeOperations.deleteMainCriterion(
            persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)),
            mainIndex = 0,
        )
        assertTrue(afterDeleteLastMain.isEmpty())

        val afterDeleteGrammarAccents = CriteriaTreeOperations.deleteSubCriterion(initial, mainIndex = 1, subIndex = 0)
        assertEquals(listOf("conjugation", "structure"), afterDeleteGrammarAccents[1].subCriteria.map { it.id })
        assertWeightsClose(listOf(2.0 / 3.0, 1.0 / 3.0), afterDeleteGrammarAccents[1].subCriteria)
        assertEquals(0.4, afterDeleteGrammarAccents[1].weight)

        val zeroSubsParent = persistentListOf(
            Criterion(
                id = "m1",
                name = "Parent",
                weight = 1.0,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Full", weight = 1.0),
                    Criterion(id = "s2", name = "Z1", weight = 0.0),
                    Criterion(id = "s3", name = "Z2", weight = 0.0),
                ),
            ),
        )
        val afterDeleteFullSub = CriteriaTreeOperations.deleteSubCriterion(zeroSubsParent, 0, 0)
        assertEquals(listOf(0.5, 0.5), afterDeleteFullSub[0].subCriteria.map { it.weight })

        val afterDeleteLastSub = CriteriaTreeOperations.deleteSubCriterion(
            CriteriaTreeOperations.deleteSubCriterion(initial, 0, 0),
            mainIndex = 0,
            subIndex = 0,
        )
        assertTrue(afterDeleteLastSub[0].isLeaf)
        assertTrue(afterDeleteLastSub[0].subCriteria.isEmpty())
    }

    @Test
    fun deleteByTargetAndFindTargetByIdCoverAllPaths() {
        val initial = sampleCriteria()
        val reordered = CriteriaTreeOperations.moveMainCriterion(initial, fromIndex = 1, toIndex = 0)

        // Main at index 0 (kills < 0 -> <= 0 mutation) and non-zero main with distractors before it
        val mainAtZeroTarget = CriterionDeleteTarget(criterion = reordered[0])
        assertEquals(mainAtZeroTarget, CriteriaTreeLookup.findTargetById(reordered, mainAtZeroTarget))
        val afterMainZero = assertNotNull(CriteriaTreeOperations.deleteByTarget(reordered, mainAtZeroTarget))
        assertEquals(listOf("vocab", "exec"), afterMainZero.map { it.id })

        val mainAtEndTarget = CriterionDeleteTarget(criterion = reordered[2])
        assertEquals(mainAtEndTarget, CriteriaTreeLookup.findTargetById(reordered, mainAtEndTarget))
        val afterMainEnd = assertNotNull(CriteriaTreeOperations.deleteByTarget(reordered, mainAtEndTarget))
        assertEquals(listOf("grammar", "vocab"), afterMainEnd.map { it.id })

        // Sub at index 0 and non-zero sub with distractors before it
        val subAtZeroTarget = CriterionDeleteTarget(criterion = reordered[0].subCriteria[0], parentCriterionId = "grammar")
        val afterSubZero = assertNotNull(CriteriaTreeOperations.deleteByTarget(reordered, subAtZeroTarget))
        assertEquals(listOf("conjugation", "structure"), afterSubZero[0].subCriteria.map { it.id })

        val subAtNonZeroTarget = CriterionDeleteTarget(
            criterion = initial[1].subCriteria[1],
            parentCriterionId = "grammar",
        )
        assertEquals(subAtNonZeroTarget, CriteriaTreeLookup.findTargetById(initial, subAtNonZeroTarget))
        val afterSubNonZero = assertNotNull(CriteriaTreeOperations.deleteByTarget(initial, subAtNonZeroTarget))
        assertEquals(listOf("accents", "structure"), afterSubNonZero[1].subCriteria.map { it.id })

        // findSubLocation with distractor leaf + parent mains and distractor subs before target
        val leafFirst = persistentListOf(
            Criterion(id = "leaf", name = "Leaf", weight = 0.2),
            initial[0],
            initial[1],
        )
        assertEquals(
            SubCriterionLocation(mainIndex = 2, subIndex = 1),
            CriteriaTreeLookup.findSubLocation(leafFirst, "conjugation"),
        )
        assertNull(CriteriaTreeLookup.findSubLocation(leafFirst, "missing-sub"))

        // Missing main
        val missingMain = CriterionDeleteTarget(criterion = Criterion(id = "missing", name = "Missing", weight = 0.0))
        assertNull(CriteriaTreeLookup.findTargetById(reordered, missingMain))
        assertNull(CriteriaTreeOperations.deleteByTarget(reordered, missingMain))

        // Missing parent for sub
        val missingParentSub = CriterionDeleteTarget(
            criterion = reordered[0].subCriteria[0],
            parentCriterionId = "missing-parent",
        )
        assertNull(CriteriaTreeLookup.findTargetById(reordered, missingParentSub))
        assertNull(CriteriaTreeOperations.deleteByTarget(reordered, missingParentSub))

        // Existing parent, missing sub ID
        val missingSub = CriterionDeleteTarget(
            criterion = Criterion(id = "missing-sub", name = "Missing", weight = 0.0),
            parentCriterionId = "grammar",
        )
        assertNull(CriteriaTreeLookup.findTargetById(reordered, missingSub))
        assertNull(CriteriaTreeOperations.deleteByTarget(reordered, missingSub))
    }

    @Test
    fun moveMainAndSubCriteriaHandleBoundsClampingDirectionsAndCrossMainRescaling() {
        val initial = sampleCriteria()

        assertSame(initial, CriteriaTreeOperations.moveMainCriterion(initial, -1, 0))
        assertSame(initial, CriteriaTreeOperations.moveMainCriterion(initial, 3, 0))
        assertSame(initial, CriteriaTreeOperations.moveMainCriterion(initial, 0, -1))
        assertSame(initial, CriteriaTreeOperations.moveMainCriterion(initial, 0, 3))
        assertSame(initial, CriteriaTreeOperations.moveMainCriterion(initial, 1, 1))

        val movedMainForward = CriteriaTreeOperations.moveMainCriterion(initial, fromIndex = 0, toIndex = 2)
        assertEquals(listOf("grammar", "exec", "vocab"), movedMainForward.map { it.id })

        val movedMainReverse = CriteriaTreeOperations.moveMainCriterion(initial, fromIndex = 2, toIndex = 0)
        assertEquals(listOf("exec", "vocab", "grammar"), movedMainReverse.map { it.id })

        // Sub out-of-bounds
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, -1, 0, 0, 0))
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, 0, 0, 3, 0))
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, 0, -1, 1, 0))
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, 0, 2, 1, 0))
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, 2, 0, 0, 0))

        // Same-main moves + clamping
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, 1, 1, 1, 1))
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, 1, 0, 1, -5))
        assertSame(initial, CriteriaTreeOperations.moveSubCriterion(initial, 1, 2, 1, 99))

        val subClampTop = CriteriaTreeOperations.moveSubCriterion(initial, 1, 2, 1, -5)
        assertEquals(listOf("structure", "accents", "conjugation"), subClampTop[1].subCriteria.map { it.id })

        val subClampBottom = CriteriaTreeOperations.moveSubCriterion(initial, 1, 0, 1, 99)
        assertEquals(listOf("conjugation", "structure", "accents"), subClampBottom[1].subCriteria.map { it.id })

        // Cross-main into non-empty target: [0.25, 0.5, 0.25] + 0.4 rescaled by 1.4 -> [5/28, 2/7, 5/14, 5/28]
        val crossMainMiddle = CriteriaTreeOperations.moveSubCriterion(
            criteria = initial,
            fromMainIndex = 0,
            fromSubIndex = 1,
            toMainIndex = 1,
            toSubIndex = 1,
        )
        assertEquals(listOf("range"), crossMainMiddle[0].subCriteria.map { it.id })
        assertEquals(listOf(1.0), crossMainMiddle[0].subCriteria.map { it.weight })
        assertEquals(
            listOf("accents", "word-choice", "conjugation", "structure"),
            crossMainMiddle[1].subCriteria.map { it.id },
        )
        assertWeightsClose(listOf(5.0 / 28.0, 2.0 / 7.0, 5.0 / 14.0, 5.0 / 28.0), crossMainMiddle[1].subCriteria)

        // Cross-main into leaf target + clamping
        val crossMainToLeaf = CriteriaTreeOperations.moveSubCriterion(initial, 0, 0, 2, 99)
        assertEquals(listOf(1.0), crossMainToLeaf[0].subCriteria.map { it.weight })
        assertEquals(listOf("range"), crossMainToLeaf[2].subCriteria.map { it.id })
        assertEquals(listOf(1.0), crossMainToLeaf[2].subCriteria.map { it.weight })

        // Cross-main moving the 1.0-weight sub out of [1.0, 0.0, 0.0] rescales source to [0.5, 0.5]
        val zeroSource = persistentListOf(
            Criterion(
                id = "m1",
                name = "Source",
                weight = 0.5,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Full", weight = 1.0),
                    Criterion(id = "s2", name = "Z1", weight = 0.0),
                    Criterion(id = "s3", name = "Z2", weight = 0.0),
                ),
            ),
            Criterion(id = "m2", name = "Target", weight = 0.5),
        )
        val movedFullOut = CriteriaTreeOperations.moveSubCriterion(zeroSource, 0, 0, 1, -5)
        assertEquals(listOf(0.5, 0.5), movedFullOut[0].subCriteria.map { it.weight })
        assertEquals(listOf("s1"), movedFullOut[1].subCriteria.map { it.id })
        assertEquals(listOf(1.0), movedFullOut[1].subCriteria.map { it.weight })
    }

    @Test
    fun collapseAllAndPruneMaintainValidParentIdsOnly() {
        assertEquals(persistentSetOf(), CriteriaTreeLookup.collapseAllIds(persistentListOf()))
        assertEquals(
            persistentSetOf(),
            CriteriaTreeLookup.collapseAllIds(
                persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)),
            ),
        )

        val initial = sampleCriteria()
        val collapsed = CriteriaTreeLookup.collapseAllIds(initial)
        assertEquals(persistentSetOf("vocab", "grammar"), collapsed)
        assertEquals(
            persistentSetOf(),
            CriteriaTreeLookup.pruneCollapsedIds(persistentSetOf(), initial),
        )
        assertEquals(
            persistentSetOf(),
            CriteriaTreeLookup.pruneCollapsedIds(collapsed, persistentListOf()),
        )

        val afterRemoveLastVocabSub = CriteriaTreeOperations.deleteSubCriterion(
            CriteriaTreeOperations.deleteSubCriterion(initial, mainIndex = 0, subIndex = 0),
            mainIndex = 0,
            subIndex = 0,
        )
        val pruned = CriteriaTreeLookup.pruneCollapsedIds(collapsed.adding("stale"), afterRemoveLastVocabSub)
        assertEquals(persistentSetOf("grammar"), pruned)
    }

    @Test
    fun randomizedOperationSequencesPreserveAllRubricAndCriterionInvariants() {
        val random = Random(14_026)
        var nextId = 1

        repeat(200) { seedIndex ->
            var criteria: PersistentList<Criterion> = if (seedIndex % 4 == 0) {
                persistentListOf(
                    Criterion(id = "init-${nextId++}", name = "Full", weight = 1.0),
                    Criterion(id = "init-${nextId++}", name = "Zero", weight = 0.0),
                )
            } else {
                persistentListOf(
                    Criterion(id = "init-${nextId++}", name = "Initial", weight = 1.0),
                )
            }
            var collapsed = persistentSetOf<String>()

            repeat(30) {
                when (random.nextInt(8)) {
                    0 -> if (criteria.size < 8) {
                        criteria = CriteriaTreeOperations.addMainCriterion(
                            criteria = criteria,
                            newId = "m-${nextId++}",
                            defaultName = "New criterion",
                        )
                    }
                    1 -> if (criteria.isNotEmpty()) {
                        val mainIdx = random.nextInt(criteria.size)
                        if (criteria[mainIdx].subCriteria.size < 6) {
                            criteria = CriteriaTreeOperations.addSubCriterion(
                                criteria = criteria,
                                mainIndex = mainIdx,
                                newId = "s-${nextId++}",
                                defaultName = "New sub-criterion",
                            )
                        }
                    }
                    2 -> if (criteria.isNotEmpty()) {
                        val mainIdx = random.nextInt(criteria.size)
                        val name = if (random.nextBoolean()) "" else "Renamed $nextId"
                        criteria = if (criteria[mainIdx].subCriteria.isNotEmpty() && random.nextBoolean()) {
                            val subIdx = random.nextInt(criteria[mainIdx].subCriteria.size)
                            CriteriaTreeOperations.renameSubCriterion(criteria, mainIdx, subIdx, name)
                        } else {
                            CriteriaTreeOperations.renameMainCriterion(criteria, mainIdx, name)
                        }
                    }
                    3 -> if (criteria.isNotEmpty()) {
                        val mainIdx = random.nextInt(criteria.size)
                        criteria = CriteriaTreeOperations.deleteByTarget(
                            criteria = criteria,
                            target = CriterionDeleteTarget(criterion = criteria[mainIdx]),
                        ) ?: criteria
                    }
                    4 -> {
                        val withSubs = criteria.indices.filter { criteria[it].subCriteria.isNotEmpty() }
                        if (withSubs.isNotEmpty()) {
                            val mainIdx = withSubs[random.nextInt(withSubs.size)]
                            val subIdx = random.nextInt(criteria[mainIdx].subCriteria.size)
                            criteria = CriteriaTreeOperations.deleteSubCriterion(criteria, mainIdx, subIdx)
                        }
                    }
                    5 -> if (criteria.size >= 2) {
                        criteria = CriteriaTreeOperations.moveMainCriterion(
                            criteria = criteria,
                            fromIndex = random.nextInt(criteria.size),
                            toIndex = random.nextInt(criteria.size),
                        )
                    }
                    6 -> {
                        val withSubs = criteria.indices.filter { criteria[it].subCriteria.isNotEmpty() }
                        if (withSubs.isNotEmpty() && criteria.isNotEmpty()) {
                            val fromMain = withSubs[random.nextInt(withSubs.size)]
                            val fromSub = random.nextInt(criteria[fromMain].subCriteria.size)
                            val toMain = random.nextInt(criteria.size)
                            val toSub = random.nextInt(criteria[toMain].subCriteria.size + 1)
                            criteria = CriteriaTreeOperations.moveSubCriterion(
                                criteria = criteria,
                                fromMainIndex = fromMain,
                                fromSubIndex = fromSub,
                                toMainIndex = toMain,
                                toSubIndex = toSub,
                            )
                        }
                    }
                    else -> {
                        collapsed = CriteriaTreeLookup.pruneCollapsedIds(
                            collapsedIds = CriteriaTreeLookup.collapseAllIds(criteria),
                            criteria = criteria,
                        )
                    }
                }

                val rubric = Rubric(
                    id = "rubric-test",
                    name = "Test",
                    gradeScaleId = "gs",
                    criteria = criteria,
                )
                if (rubric.criteria.isNotEmpty()) {
                    assertTrue(WeightMath.sumsToTotal(rubric.criteria.map { it.weight }))
                }
                rubric.criteria.forEach { main ->
                    if (main.subCriteria.isNotEmpty()) {
                        assertTrue(WeightMath.sumsToTotal(main.subCriteria.map { it.weight }))
                    }
                }
                collapsed = CriteriaTreeLookup.pruneCollapsedIds(collapsed, criteria)
                assertTrue(collapsed.all { id -> criteria.any { it.id == id && it.subCriteria.isNotEmpty() } })
            }
        }
    }

    /**
     * The third sibling of an even split must store exact thirds (no 34/33/33 integer rounding):
     * equal existing shares, a sum accepted by [WeightMath.sumsToTotal], and a `33.33%` badge each.
     */
    private fun assertExactThirds(siblings: List<Criterion>) {
        val weights = siblings.map { it.weight }
        assertWeightsClose(listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0), siblings)
        assertEquals(weights[0], weights[1])
        assertEquals(1.0 / 3.0, weights[2])
        assertTrue(WeightMath.sumsToTotal(weights), "thirds must sum to 1.0 within epsilon: $weights")
        assertEquals(listOf("33.33", "33.33", "33.33"), weights.map { it.fractionToPercentText() })
    }

    private fun assertWeightsClose(expected: List<Double>, actual: List<Criterion>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (expectedWeight, criterion) ->
            assertTrue(
                abs(expectedWeight - criterion.weight) <= WeightMath.EPSILON,
                "Expected ${criterion.id} weight $expectedWeight ± ${WeightMath.EPSILON}, got ${criterion.weight}",
            )
        }
        assertTrue(WeightMath.sumsToTotal(actual.map { it.weight }), "siblings must sum to 1.0: $actual")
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
                Criterion(id = "accents", name = "Accents", weight = 0.25),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.5),
                Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
            ),
        ),
        Criterion(
            id = "exec",
            name = "Execution",
            weight = 0.3,
        ),
    )
}
