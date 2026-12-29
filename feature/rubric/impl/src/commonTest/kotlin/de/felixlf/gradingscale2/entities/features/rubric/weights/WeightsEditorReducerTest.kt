package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeightsEditorReducerTest {

    @Test
    fun openInitializesMainAndSubCriteriaHandlesEmptyAndMissingParentSafely() {
        val criteria = persistentListOf(
            Criterion(id = "distractor-1", name = "Distractor A", weight = 0.20),
            Criterion(id = "distractor-2", name = "Distractor B", weight = 0.20),
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 0.40,
                subCriteria = persistentListOf(
                    Criterion(id = "sub-distractor", name = "Accents", weight = 0.25),
                    Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
                    Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
                ),
            ),
            Criterion(id = "exec", name = "Execution", weight = 0.20),
        )

        // SubCriteria resolves parent by ID even when parentIndex in request is stale, and keeps blank name empty
        val subDraft = WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.SubCriteria(
                parentCriterionId = "grammar",
                parentIndex = 0,
                focusedIndex = 1,
            ),
            inUseWarning = "Used by evaluations",
        )
        val subState = WeightsEditorReducer.toUIState(subDraft)
        assertTrue(subState.isInitialized)
        assertEquals(WeightEditorScope.SubCriteria(parentName = "Grammar", parentIndex = 2), subState.scope)
        assertEquals(1, subState.focusedIndex)
        assertEquals("conjugation", subState.focusedItem?.id)
        assertEquals(listOf(25, 50, 25), subState.items.map { it.weightPercent })
        assertEquals("Used by evaluations", subState.inUseWarning)

        // Main criteria resolves focusedIndex by criterionId and handles blank warning -> null
        val mainDraft = WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.MainCriteria(criterionId = "grammar", focusedIndex = 0),
            inUseWarning = "   ",
        )
        val mainState = WeightsEditorReducer.toUIState(mainDraft)
        assertEquals(WeightEditorScope.MainCriteria, mainState.scope)
        assertEquals(2, mainState.focusedIndex)
        assertEquals("grammar", mainState.focusedItem?.id)
        assertNull(mainState.inUseWarning)

        // Blank parent name & out-of-range focusedIndex coerce safely
        val blankParentCriteria = persistentListOf(
            Criterion(
                id = "blank-parent",
                name = "",
                weight = 1.0,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "", weight = 0.40),
                    Criterion(id = "s2", name = "Detail", weight = 0.60),
                ),
            ),
        )
        val blankParentState = WeightsEditorReducer.toUIState(
            WeightsEditorReducer.createInitialDraft(
                criteria = blankParentCriteria,
                request = WeightEditRequest.SubCriteria("blank-parent", 0, focusedIndex = 99),
                inUseWarning = null,
            ),
        )
        assertEquals(WeightEditorScope.SubCriteria(parentName = "", parentIndex = 0), blankParentState.scope)
        assertEquals(1, blankParentState.focusedIndex)

        // Missing parentCriterionId & empty criteria never crash
        val missingParentDraft = WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.SubCriteria("missing-id", parentIndex = 1, focusedIndex = 0),
            inUseWarning = null,
        )
        val missingParentState = WeightsEditorReducer.toUIState(missingParentDraft)
        assertTrue(missingParentState.items.isEmpty())
        assertEquals(-1, missingParentState.focusedIndex)
        assertNull(missingParentState.focusedItem)
        assertEquals(criteria, WeightsEditorReducer.buildUpdatedCriteria(missingParentDraft))

        val emptyMainState = WeightsEditorReducer.toUIState(
            WeightsEditorReducer.createInitialDraft(
                criteria = persistentListOf(),
                request = WeightEditRequest.MainCriteria("none", focusedIndex = -5),
                inUseWarning = null,
            ),
        )
        assertTrue(emptyMainState.items.isEmpty())
        assertFalse(emptyMainState.isSplitEvenlyEnabled)

        // Non-1.0 caller criterion weights normalize cleanly via WeightMath.fill
        val unnormalizedState = WeightsEditorReducer.toUIState(
            WeightsEditorReducer.createInitialDraft(
                criteria = persistentListOf(
                    Criterion(id = "a", name = "A", weight = 0.30),
                    Criterion(id = "b", name = "B", weight = 0.30),
                ),
                request = WeightEditRequest.MainCriteria("a", focusedIndex = 0),
                inUseWarning = null,
            ),
        )
        assertEquals(listOf(50, 50), unnormalizedState.items.map { it.weightPercent })

        val zeroSumState = WeightsEditorReducer.toUIState(
            WeightsEditorReducer.createInitialDraft(
                criteria = persistentListOf(
                    Criterion(id = "a", name = "A", weight = 0.0),
                    Criterion(id = "b", name = "B", weight = 0.0),
                ),
                request = WeightEditRequest.MainCriteria("b", focusedIndex = 1),
                inUseWarning = null,
            ),
        )
        assertEquals(listOf(50, 50), zeroSumState.items.map { it.weightPercent })
    }

    @Test
    fun computeDisplayPercentagesPreservesLockedIntegersAndTiedRemainders() {
        assertEquals(emptyList(), WeightsEditorReducer.computeDisplayPercentages(persistentListOf(), persistentListOf()))
        assertEquals(
            listOf(100),
            WeightsEditorReducer.computeDisplayPercentages(persistentListOf(1.0), persistentListOf(false)),
        )
        assertEquals(
            listOf(60, 40),
            WeightsEditorReducer.computeDisplayPercentages(persistentListOf(0.6, 0.4), persistentListOf(true, true)),
        )
        assertEquals(
            listOf(100, 0),
            WeightsEditorReducer.computeDisplayPercentages(persistentListOf(1.0, 0.0), persistentListOf(true, false)),
        )
        assertEquals(
            listOf(50, 50, 0),
            WeightsEditorReducer.computeDisplayPercentages(persistentListOf(0.6, 0.6, 0.0), persistentListOf(true, true, false)),
        )

        // Tied fractional remainders with zero sibling & locked integer
        val tiedResult = WeightsEditorReducer.computeDisplayPercentages(
            weights = persistentListOf(0.25, 0.375, 0.0, 0.375),
            locks = persistentListOf(true, false, false, false),
        )
        assertEquals(listOf(25, 38, 0, 37), tiedResult)
        assertEquals(100, tiedResult.sum())

        // Locking a 34% item from 1/3 thirds keeps 34% immutable across subsequent unlocked edits
        val thirdsCriteria = persistentListOf(
            Criterion(id = "c1", name = "One", weight = 1.0 / 3.0),
            Criterion(id = "c2", name = "Two", weight = 1.0 / 3.0),
            Criterion(id = "c3", name = "Three", weight = 1.0 / 3.0),
        )
        var draft = WeightsEditorReducer.createInitialDraft(
            criteria = thirdsCriteria,
            request = WeightEditRequest.MainCriteria("c1", 0),
            inUseWarning = null,
        )
        draft = WeightsEditorReducer.splitEvenly(draft)
        assertEquals(listOf(34, 33, 33), WeightsEditorReducer.toUIState(draft).items.map { it.weightPercent })
        draft = WeightsEditorReducer.toggleLock(draft, 0)
        draft = WeightsEditorReducer.applyWeightPercent(draft, index = 1, percent = 41)
        val afterEdit = WeightsEditorReducer.toUIState(draft)
        assertEquals(listOf(34, 41, 25), afterEdit.items.map { it.weightPercent })
        assertEquals(100, afterEdit.items.sumOf { it.weightPercent })
    }

    @Test
    fun dragBoundaryTransfersOnlyBetweenAdjacentUnlockedNeighbours() {
        val criteria = persistentListOf(
            Criterion(id = "distractor-left", name = "Left", weight = 0.20),
            Criterion(id = "mid-a", name = "Mid A", weight = 0.30),
            Criterion(id = "mid-b", name = "Mid B", weight = 0.30),
            Criterion(id = "distractor-right", name = "Right", weight = 0.20),
        )
        var draft = WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.MainCriteria("mid-a", 1),
            inUseWarning = null,
        )
        // Lock distractor-left (0) and leave distractor-right (3) unlocked; drag boundary 1<->2
        draft = WeightsEditorReducer.toggleLock(draft, 0)
        val stateWithHandles = WeightsEditorReducer.toUIState(draft)
        assertEquals(listOf(1 to 2, 2 to 3), stateWithHandles.handles.map { it.leftIndex to it.rightIndex })

        val dragged = WeightsEditorReducer.applyBoundaryDrag(draft, leftIndex = 1, newLeftFraction = 0.45)
        assertEquals(0.20, dragged.weights[0], 1e-9)
        assertEquals(0.45, dragged.weights[1], 1e-9)
        assertEquals(0.15, dragged.weights[2], 1e-9)
        assertEquals(0.20, dragged.weights[3], 1e-9)

        // Clamp to 0.0 and pairTotal (0.60)
        val clampedLow = WeightsEditorReducer.applyBoundaryDrag(draft, leftIndex = 1, newLeftFraction = -0.20)
        assertEquals(0.0, clampedLow.weights[1], 1e-9)
        assertEquals(0.60, clampedLow.weights[2], 1e-9)
        val clampedHigh = WeightsEditorReducer.applyBoundaryDrag(draft, leftIndex = 1, newLeftFraction = 0.90)
        assertEquals(0.60, clampedHigh.weights[1], 1e-9)
        assertEquals(0.0, clampedHigh.weights[2], 1e-9)

        // Drag involving locked neighbour (0<->1) is ignored
        assertEquals(draft, WeightsEditorReducer.applyBoundaryDrag(draft, leftIndex = 0, newLeftFraction = 0.10))
        // Drag out of bounds is ignored
        assertEquals(draft, WeightsEditorReducer.applyBoundaryDrag(draft, leftIndex = -1, newLeftFraction = 0.10))
        assertEquals(draft, WeightsEditorReducer.applyBoundaryDrag(draft, leftIndex = 3, newLeftFraction = 0.10))
    }

    @Test
    fun fieldValidationMarksInvalidImmediatelyForLockedMaxAndWholeNumbers() {
        val criteria = persistentListOf(
            Criterion(id = "accents", name = "Accents", weight = 0.25),
            Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
            Criterion(id = "structure", name = "Structure", weight = 0.25),
        )
        val base = WeightsEditorReducer.toggleLock(
            WeightsEditorReducer.createInitialDraft(
                criteria = criteria,
                request = WeightEditRequest.MainCriteria("conjugation", 1),
                inUseWarning = null,
            ),
            index = 0,
        )

        // Exceeds locked max (maxAllowed = 75, locked = 25)
        for (tooHigh in listOf("76", "80", "100")) {
            val evaluated = WeightsEditorReducer.evaluateFieldInput(base, index = 1, rawText = tooHigh)
            val feedback = WeightsEditorReducer.toUIState(evaluated).items[1].feedback
            assertEquals(
                WeightFieldFeedback.ImmediateError(WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25)),
                feedback,
            )
        }

        // Exact boundaries 75 and 0 clear errors
        for (boundary in listOf("75", "0")) {
            val evaluated = WeightsEditorReducer.evaluateFieldInput(
                WeightsEditorReducer.evaluateFieldInput(base, 1, "80"),
                index = 1,
                rawText = boundary,
            )
            assertNull(WeightsEditorReducer.toUIState(evaluated).items[1].feedback)
        }

        // Leading zero "05" is valid and normalizes to 5 on commit
        val leadingZero = WeightsEditorReducer.evaluateFieldInput(base, index = 1, rawText = "05")
        val committedLeadingZero = WeightsEditorReducer.resolveFieldCommitById(leadingZero, criteria[1].id)
        val committedState = WeightsEditorReducer.toUIState(committedLeadingZero)
        assertEquals(5, committedState.items[1].weightPercent)
        assertEquals("5", committedState.items[1].fieldText)
        assertEquals(listOf(25, 5, 70), committedState.items.map { it.weightPercent })

        // Non-whole-number / invalid strings
        for (bad in listOf("50.5", "50,5", "-1", "+50", "", "   ", "abc", "50%", "999999999999")) {
            val evaluated = WeightsEditorReducer.evaluateFieldInput(base, index = 1, rawText = bad)
            val feedback = WeightsEditorReducer.toUIState(evaluated).items[1].feedback
            assertEquals(
                WeightFieldFeedback.ImmediateError(WeightFieldFeedback.InvalidReason.NotWholeNumberInRange(75)),
                feedback,
            )
        }

        // Exceeding 100 with no locks active -> ExceedsMaxHundred; 4-digit input -> NotWholeNumberInRange(100)
        val unlockedBase = WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.MainCriteria("conjugation", 1),
            inUseWarning = null,
        )
        val over100 = WeightsEditorReducer.evaluateFieldInput(unlockedBase, index = 1, rawText = "101")
        assertEquals(
            WeightFieldFeedback.ImmediateError(WeightFieldFeedback.InvalidReason.ExceedsMaxHundred),
            WeightsEditorReducer.toUIState(over100).items[1].feedback,
        )
        val fourDigits = WeightsEditorReducer.evaluateFieldInput(unlockedBase, index = 1, rawText = "1000")
        assertEquals(
            WeightFieldFeedback.ImmediateError(WeightFieldFeedback.InvalidReason.NotWholeNumberInRange(100)),
            WeightsEditorReducer.toUIState(fourDigits).items[1].feedback,
        )
    }

    @Test
    fun soleUnlockedWeightDisablesControlsAndGuardsSingleCriterionNote() {
        val threeCriteria = persistentListOf(
            Criterion(id = "c1", name = "C1", weight = 0.25),
            Criterion(id = "c2", name = "C2", weight = 0.50),
            Criterion(id = "c3", name = "C3", weight = 0.25),
        )
        var draft = WeightsEditorReducer.createInitialDraft(
            criteria = threeCriteria,
            request = WeightEditRequest.MainCriteria("c2", 1),
            inUseWarning = null,
        )
        draft = WeightsEditorReducer.toggleLock(draft, 0)
        draft = WeightsEditorReducer.toggleLock(draft, 2)
        val soleState = WeightsEditorReducer.toUIState(draft)

        assertEquals(1, soleState.items.count { !it.isLocked })
        assertFalse(soleState.isSplitEvenlyEnabled)
        val soleItem = soleState.items[1]
        assertFalse(soleItem.canChange)
        assertTrue(soleItem.showSoleUnlockedNote)
        assertFalse(soleItem.canToggleLock)

        // Attempting to lock the sole unlocked item is blocked safely
        assertEquals(draft, WeightsEditorReducer.toggleLock(draft, 1))

        // Unlocking a sibling restores editability and clears note
        val unlockedSibling = WeightsEditorReducer.toggleLock(draft, 0)
        val unlockedState = WeightsEditorReducer.toUIState(unlockedSibling)
        assertEquals(2, unlockedState.items.count { !it.isLocked })
        assertTrue(unlockedState.isSplitEvenlyEnabled)
        assertTrue(unlockedState.items[1].canChange)
        assertFalse(unlockedState.items[1].showSoleUnlockedNote)
        assertTrue(unlockedState.items[1].canToggleLock)

        // 1-criterion rubric disables editing & lock without showing "Unlock another one"
        val singleDraft = WeightsEditorReducer.createInitialDraft(
            criteria = persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)),
            request = WeightEditRequest.MainCriteria("only", 0),
            inUseWarning = null,
        )
        val singleState = WeightsEditorReducer.toUIState(singleDraft)
        assertEquals(1, singleState.items.size)
        assertFalse(singleState.items[0].canChange)
        assertFalse(singleState.items[0].canToggleLock)
        assertFalse(singleState.items[0].showSoleUnlockedNote)
        assertFalse(singleState.isSplitEvenlyEnabled)
    }

    @Test
    fun buildUpdatedCriteriaPreservesIdsNamesAndNestedSubCriteria() {
        val criteria = persistentListOf(
            Criterion(
                id = "vocab",
                name = "Vocabulary",
                weight = 0.30,
                subCriteria = persistentListOf(
                    Criterion(id = "range", name = "Range", weight = 0.60),
                    Criterion(id = "word", name = "Word choice", weight = 0.40),
                ),
            ),
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 0.40,
                subCriteria = persistentListOf(
                    Criterion(id = "accents", name = "Accents", weight = 0.25),
                    Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
                    Criterion(id = "structure", name = "Structure", weight = 0.25),
                ),
            ),
            Criterion(id = "exec", name = "Execution", weight = 0.30),
        )

        var subDraft = WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.SubCriteria("grammar", parentIndex = 1, focusedIndex = 1),
            inUseWarning = null,
        )
        subDraft = WeightsEditorReducer.applyWeightPercent(subDraft, index = 1, percent = 70)
        val applySub = assertIs<WeightsEditorApplyResult.Applied>(WeightsEditorReducer.resolveForApply(subDraft))
        val updatedRubricFromSub = Rubric(
            id = "r1",
            name = "Oral Exam",
            gradeScaleId = "gs1",
            criteria = applySub.updatedCriteria,
        )
        assertEquals(listOf(0.30, 0.40, 0.30), updatedRubricFromSub.criteria.map { it.weight })
        assertEquals(listOf(0.60, 0.40), updatedRubricFromSub.criteria[0].subCriteria.map { it.weight })
        assertEquals(0.70, updatedRubricFromSub.criteria[1].subCriteria[1].weight, 1e-9)
        assertEquals(1.0, updatedRubricFromSub.criteria[1].subCriteria.sumOf { it.weight }, 1e-9)

        var mainDraft = WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.MainCriteria("vocab", 0),
            inUseWarning = null,
        )
        mainDraft = WeightsEditorReducer.applyWeightPercent(mainDraft, index = 0, percent = 50)
        val applyMain = assertIs<WeightsEditorApplyResult.Applied>(WeightsEditorReducer.resolveForApply(mainDraft))
        val updatedRubricFromMain = Rubric(
            id = "r1",
            name = "Oral Exam",
            gradeScaleId = "gs1",
            criteria = applyMain.updatedCriteria,
        )
        assertEquals(0.50, updatedRubricFromMain.criteria[0].weight, 1e-9)
        assertEquals(listOf("range", "word"), updatedRubricFromMain.criteria[0].subCriteria.map { it.id })
        assertEquals(listOf(0.60, 0.40), updatedRubricFromMain.criteria[0].subCriteria.map { it.weight })
        assertEquals(1.0, updatedRubricFromMain.criteria.sumOf { it.weight }, 1e-9)
    }

    @Test
    fun apply_thirdsUntouched_keepsWeights() {
        val criteria = mains(THIRD, THIRD, THIRD)

        assertEquals(criteria, applied(openMain(criteria)))
    }

    @Test
    fun apply_fourWeightsUntouched_keepsWeights() {
        // 0.5 / 0.3 / 0.2 after "Add criterion": the app itself makes weights that are no whole percents.
        val criteria = mains(0.375, 0.225, 0.15, 0.25)

        assertEquals(criteria, applied(openMain(criteria)))
    }

    @Test
    fun apply_subWeightsUntouched_keepsWeights() {
        val criteria = persistentListOf(
            Criterion(id = "distractor", name = "Distractor", weight = 0.5),
            Criterion(id = "parent", name = "Parent", weight = 0.5, subCriteria = mains(THIRD, THIRD, THIRD)),
        )
        val draft = WeightsEditorReducer.createInitialDraft(criteria, WeightEditRequest.SubCriteria("parent", 1, 0), inUseWarning = null)

        assertEquals(criteria, applied(draft))
        assertEquals(
            listOf(0.5, 0.25, 0.25),
            applied(WeightsEditorReducer.applyWeightPercent(draft, index = 0, percent = 50))[1].subCriteria.map { it.weight },
        )
    }

    @Test
    fun apply_sameNumbersAgain_keepsWeights() {
        val criteria = mains(THIRD, THIRD, THIRD)
        val open = openMain(criteria)

        val thereAndBack = WeightsEditorReducer.applyWeightPercent(
            WeightsEditorReducer.applyWeightPercent(open, index = 0, percent = 50),
            index = 0,
            percent = 34,
        )
        assertEquals(criteria, applied(thereAndBack))

        val locked = WeightsEditorReducer.toggleLock(open, index = 0)
        assertEquals(criteria, applied(locked), "locking alone changes no number")
        assertEquals(criteria, applied(WeightsEditorReducer.toggleLock(locked, index = 0)))

        val sameNumberTyped = WeightsEditorReducer.evaluateFieldInput(open, index = 0, rawText = "34")
        assertEquals(criteria, applied(sameNumberTyped), "a pending field with the shown number")
    }

    @Test
    fun apply_thirds_keepsFinalGrade() {
        val rubric = Rubric(id = "r1", name = "Oral exam", gradeScaleId = "de", criteria = mains(THIRD, THIRD, THIRD))
        val grades = listOf("de-3", "de-1", "de-3").mapIndexed { index, levelKey ->
            CriterionGrade(evaluationId = "e1", studentId = "s1", criterionId = "c$index", levelKey = levelKey)
        }.toImmutableList()
        fun finalGrade(criteria: PersistentList<Criterion>) =
            RubricCalculator.calculate(rubric.copy(criteria = criteria), EvaluationTestFixtures.germanScale, grades).finalGrade?.namedGrade

        assertEquals("2", finalGrade(rubric.criteria))
        assertEquals("2", finalGrade(applied(openMain(rubric.criteria))))
    }

    @Test
    fun apply_changedNumbers_writesTheShownPercents() {
        val draft = WeightsEditorReducer.applyWeightPercent(openMain(mains(THIRD, THIRD, THIRD)), index = 0, percent = 50)

        assertEquals(listOf(0.5, 0.25, 0.25), applied(draft).map { it.weight })
    }

    @Test
    fun apply_sourceThatDoesNotSumToOne_isRepaired() {
        val draft = openMain(mains(0.3, 0.3, 0.3))

        assertEquals(listOf(0.34, 0.33, 0.33), applied(draft).map { it.weight })
    }

    private fun mains(vararg weights: Double): PersistentList<Criterion> =
        weights.mapIndexed { index, weight -> Criterion(id = "c$index", name = "Criterion $index", weight = weight) }.toPersistentList()

    private fun openMain(criteria: PersistentList<Criterion>): WeightsEditorDraftState =
        WeightsEditorReducer.createInitialDraft(criteria, WeightEditRequest.MainCriteria("c0", focusedIndex = 0), inUseWarning = null)

    private fun applied(draft: WeightsEditorDraftState): PersistentList<Criterion> =
        assertIs<WeightsEditorApplyResult.Applied>(WeightsEditorReducer.resolveForApply(draft)).updatedCriteria

    @Test
    fun maxAllowedPercent_withoutLockedSiblings_is100() = assertEquals(100, maxAllowed(0, locked = emptySet()))

    /** The own lock never lowers the limit, so an item shows the same limit before and after it is locked. */
    @Test
    fun maxAllowedPercent_ignoresTheOwnLock() = assertEquals(100, maxAllowed(1, locked = setOf(1)))

    @Test
    fun maxAllowedPercent_leavesWhatTheLockedSiblingsHold() {
        assertEquals(70, maxAllowed(0, locked = setOf(1)))
        assertEquals(30, maxAllowed(0, locked = setOf(0, 1, 3)))
    }

    @Test
    fun maxAllowedPercent_whenTheSiblingsHoldEverything_is0() = assertEquals(
        0,
        WeightsDonutStateBuilder.maxAllowedPercent(
            index = 1,
            displayPercents = persistentListOf(60, 0, 40),
            locks = persistentListOf(true, false, true),
        ),
    )

    @Test
    fun maxAllowedPercent_isTheSameForSliderFieldAndStoredValue() {
        val draft = WeightsEditorReducer.toggleLock(openMain(mains(0.30, 0.45, 0.25)), index = 0)

        assertEquals(70, WeightsEditorReducer.toUIState(draft).items[1].maxAllowedPercent)
        assertNull(WeightsEditorReducer.toUIState(WeightsEditorReducer.evaluateFieldInput(draft, 1, "70")).items[1].feedback)
        assertEquals(
            WeightFieldFeedback.ImmediateError(WeightFieldFeedback.InvalidReason.ExceedsLockedMax(maxAllowed = 70, lockedPercent = 30)),
            WeightsEditorReducer.toUIState(WeightsEditorReducer.evaluateFieldInput(draft, 1, "71")).items[1].feedback,
        )
        assertEquals(
            listOf(30, 70, 0),
            WeightsEditorReducer.toUIState(WeightsEditorReducer.applyWeightPercent(draft, 1, 100)).items.map { it.weightPercent },
        )
    }

    /** Siblings at 10, 30, 20 and 40 %. */
    private fun maxAllowed(index: Int, locked: Set<Int>): Int = WeightsDonutStateBuilder.maxAllowedPercent(
        index = index,
        displayPercents = persistentListOf(10, 30, 20, 40),
        locks = List(4) { it in locked }.toImmutableList(),
    )

    @Test
    fun randomizedActionSequencesPreserveAllInvariants() {
        val random = Random(15_008)
        repeat(200) { seedIndex ->
            val count = random.nextInt(1, 7)
            val initialCriteria = buildCriteria(count, seedIndex)
            var draft = WeightsEditorReducer.createInitialDraft(
                criteria = initialCriteria,
                request = WeightEditRequest.MainCriteria(initialCriteria[0].id, focusedIndex = 0),
                inUseWarning = null,
            )

            repeat(30) {
                val stateBefore = WeightsEditorReducer.toUIState(draft)
                val lockedSnapshot = stateBefore.items
                    .filter { it.isLocked }
                    .associate { it.id to it.weightPercent }

                draft = when (random.nextInt(6)) {
                    0 -> if (count >= 2) {
                        val left = random.nextInt(count - 1)
                        WeightsEditorReducer.applyBoundaryDrag(draft, left, random.nextDouble(-0.1, 1.1))
                    } else {
                        draft
                    }
                    1 -> WeightsEditorReducer.applyWeightPercent(
                        draft,
                        random.nextInt(count),
                        random.nextInt(-10, 110),
                    )
                    2 -> WeightsEditorReducer.toggleLock(draft, random.nextInt(count))
                    3 -> WeightsEditorReducer.splitEvenly(draft)
                    4 -> {
                        val idx = random.nextInt(count)
                        val text = when (random.nextInt(4)) {
                            0 -> random.nextInt(0, 101).toString()
                            1 -> "105"
                            2 -> "12.5"
                            else -> "abc"
                        }
                        val evaluated = WeightsEditorReducer.evaluateFieldInput(draft, idx, text)
                        WeightsEditorReducer.resolveFieldCommitById(evaluated, initialCriteria[idx].id)
                    }
                    else -> WeightsEditorReducer.focusCriterion(draft, random.nextInt(count))
                }

                val stateAfter = WeightsEditorReducer.toUIState(draft)
                assertEquals(100, stateAfter.items.sumOf { it.weightPercent })
                assertTrue(stateAfter.items.all { it.weightPercent in 0..100 })
                assertTrue(stateAfter.items.any { !it.isLocked })

                // Locked weights that remained locked never drifted
                stateAfter.items.filter { it.isLocked }.forEach { item ->
                    lockedSnapshot[item.id]?.let { prevLockedPercent ->
                        assertEquals(prevLockedPercent, item.weightPercent)
                    }
                }

                val updated = WeightsEditorReducer.buildUpdatedCriteria(draft)
                val rubric = Rubric(
                    id = "rubric-$seedIndex",
                    name = "Randomized",
                    gradeScaleId = "gs",
                    criteria = updated,
                )
                assertEquals(1.0, rubric.criteria.sumOf { it.weight }, 1e-9)
            }
        }
    }

    private val opened = persistentListOf(
        Criterion(id = "a", name = "Accents", weight = 0.50),
        Criterion(id = "b", name = "Building", weight = 0.30),
        Criterion(id = "c", name = "Conjugation", weight = 0.20),
    )
    private val openedOn = WeightEditRequest.MainCriteria(criterionId = "b", focusedIndex = 1)

    private fun openedDraft() = WeightsEditorReducer.createInitialDraft(opened, openedOn, inUseWarning = null)

    private fun moveTo(draft: WeightsEditorDraftState, criteria: PersistentList<Criterion>, request: WeightEditRequest = openedOn) =
        WeightsEditorReducer.moveTo(draft, criteria, request, inUseWarning = "In use")

    @Test
    fun moveTo_sameCriteria_keepsTheWeightsSetHere_andTakesTheRestOver() {
        val draft = WeightsEditorReducer.toggleLock(openedDraft(), 2)
        val renamed = opened.map { it.copy(name = it.name + "!", weight = 1.0 / 3) }.toPersistentList()

        val state = WeightsEditorReducer.toUIState(checkNotNull(moveTo(draft, renamed)))

        assertEquals(listOf("Accents!", "Building!", "Conjugation!"), state.items.map { it.name })
        assertEquals(listOf(50, 30, 20), state.items.map { it.weightPercent })
        assertEquals(listOf(false, false, true), state.items.map { it.isLocked })
        assertEquals("In use", state.inUseWarning)
    }

    @Test
    fun moveTo_startsAgain_whenNothingWasSetHere_orTheWeightsDoNotFit() {
        val touched = WeightsEditorReducer.toggleLock(openedDraft(), 2)
        val otherWeights = opened.map { it.copy(weight = 1.0 / 3) }.toPersistentList()

        assertNull(moveTo(openedDraft(), otherWeights), "nothing set here")
        assertNull(moveTo(WeightsEditorReducer.focusCriterion(openedDraft(), 0), otherWeights), "only another slice is looked at")
        assertNull(moveTo(touched.copy(inUseWarning = "In use"), opened), "nothing new: opened again")
        assertNull(moveTo(touched, otherWeights.removingAt(0)), "a criterion is gone")
        assertNull(moveTo(touched, otherWeights.reversed().toPersistentList()), "another order")
        assertNull(moveTo(touched, otherWeights, openedOn.copy(focusedIndex = 2)), "opened for another criterion")
        assertNull(moveTo(touched.copy(isInitialized = false), otherWeights), "not open yet")
    }

    /** The first grade on another device brings the warning: the tree is the same. */
    @Test
    fun moveTo_onlyTheWarningChanged_keepsTheDraft() {
        val touched = WeightsEditorReducer.toggleLock(openedDraft(), 2)
        val typed = WeightsEditorReducer.evaluateFieldInput(touched, 0, "4")

        assertEquals(typed.copy(inUseWarning = "In use"), moveTo(typed, opened))
        assertEquals(typed, WeightsEditorReducer.moveTo(typed.copy(inUseWarning = "In use"), opened, openedOn, inUseWarning = null))
    }

    private fun buildCriteria(
        count: Int,
        seed: Int,
    ): PersistentList<Criterion> {
        val base = 100 / count
        val remainder = 100 % count
        return (0 until count).fold(persistentListOf()) { acc, index ->
            val weight = (base + if (index < remainder) 1 else 0) / 100.0
            acc.adding(Criterion(id = "c-$seed-$index", name = "Criterion $index", weight = weight))
        }
    }

    private companion object {
        const val THIRD = 1.0 / 3.0
    }
}
