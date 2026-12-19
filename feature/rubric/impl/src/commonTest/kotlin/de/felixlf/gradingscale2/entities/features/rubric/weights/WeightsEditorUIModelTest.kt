package de.felixlf.gradingscale2.entities.features.rubric.weights

import app.cash.turbine.test
import app.cash.turbine.turbineScope
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WeightsEditorUIModelTest {

    private fun TestScope.createSUT(): WeightsEditorUIModelImpl =
        WeightsEditorUIModelImpl(stateProducer = TestStateProducer(backgroundScope))

    @Test
    fun openInitializesMainAndSubCriteriaWithDistractorsAndGuardsPreOpenFrame() = runTest {
        val criteria = sampleCriteriaWithDistractors()
        val sut = createSUT()

        sut.uiState.test {
            val preOpen = awaitItem()
            assertFalse(preOpen.isInitialized)
            assertTrue(preOpen.items.isEmpty())

            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.SubCriteria(
                        parentCriterionId = "grammar",
                        parentIndex = 0,
                        focusedIndex = 1,
                    ),
                    inUseWarning = "This rubric is used by 3 evaluations.",
                ),
            )

            val subOpened = awaitItem()
            assertTrue(subOpened.isInitialized)
            assertEquals(WeightEditorScope.SubCriteria(parentName = "Grammar", parentIndex = 2), subOpened.scope)
            assertEquals(1, subOpened.focusedIndex)
            assertEquals("conjugation", subOpened.focusedItem?.id)
            assertEquals("This rubric is used by 3 evaluations.", subOpened.inUseWarning)
            assertEquals(listOf(25, 50, 25), subOpened.items.map { it.weightPercent })

            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria(criterionId = "grammar", focusedIndex = 0),
                    inUseWarning = null,
                ),
            )
            val mainOpened = awaitItem()
            assertEquals(WeightEditorScope.MainCriteria, mainOpened.scope)
            assertEquals(2, mainOpened.focusedIndex)
            assertNull(mainOpened.inUseWarning)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cancelDismissesViaEventFlowAndCancelsPendingTimers() = runTest {
        val criteria = sampleGrammarSubCriteriaAsMain()
        val originalSnapshot = criteria.toList()
        val sut = createSUT()

        turbineScope {
            val stateTurbine = sut.uiState.testIn(backgroundScope)
            val eventTurbine = sut.eventFlow().testIn(backgroundScope)

            stateTurbine.awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("conjugation", 1),
                ),
            )
            stateTurbine.awaitItem()

            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            stateTurbine.awaitItem()

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "80"))
            val errored = stateTurbine.awaitItem()
            assertIs<WeightFieldFeedback.ImmediateError>(errored.items[1].feedback)

            sut.sendCommand(WeightsEditorCommand.Cancel)
            assertEquals(WeightsEditorUIEvent.Dismiss, eventTurbine.awaitItem())

            // Advancing past 1.5 s must not fire any cancelled timer updates or additional events
            advanceTimeBy(2_000L)
            runCurrent()
            stateTurbine.expectNoEvents()
            eventTurbine.expectNoEvents()
            assertEquals(originalSnapshot, criteria.toList())

            stateTurbine.cancelAndIgnoreRemainingEvents()
            eventTurbine.cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun applyValidAndInvalidPendingFieldsOnEventFlow() = runTest {
        val criteria = sampleCriteriaWithDistractors()
        val sut = createSUT()

        turbineScope {
            val stateTurbine = sut.uiState.testIn(backgroundScope)
            val eventTurbine = sut.eventFlow().testIn(backgroundScope)

            stateTurbine.awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.SubCriteria(
                        parentCriterionId = "grammar",
                        parentIndex = 2,
                        focusedIndex = 1,
                    ),
                ),
            )
            stateTurbine.awaitItem()

            // Lock accents (25%), then type invalid "99" (> 75) and tap Apply -> reverts and keeps open
            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            stateTurbine.awaitItem()

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "99"))
            val invalidState = stateTurbine.awaitItem()
            assertIs<WeightFieldFeedback.ImmediateError>(invalidState.items[1].feedback)

            sut.sendCommand(WeightsEditorCommand.Apply)
            val revertedState = stateTurbine.awaitItem()
            assertEquals("50", revertedState.items[1].fieldText)
            assertEquals(
                WeightFieldFeedback.Reverted(
                    previousPercent = 50,
                    reason = WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25),
                ),
                revertedState.items[1].feedback,
            )
            eventTurbine.expectNoEvents()

            // Now type valid "60" and tap Apply before 1.5 s -> flushes and emits ApplyCriteria
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "60"))
            stateTurbine.awaitItem()
            sut.sendCommand(WeightsEditorCommand.Apply)
            val appliedEvent = assertIs<WeightsEditorUIEvent.ApplyCriteria>(eventTurbine.awaitItem())
            val rubric = Rubric(
                id = "r1",
                name = "Test",
                gradeScaleId = "gs1",
                criteria = appliedEvent.updatedCriteria,
            )
            assertEquals(listOf(0.25, 0.60, 0.15), rubric.criteria[2].subCriteria.map { it.weight })
            assertEquals(listOf(0.10, 0.30, 0.40, 0.20), rubric.criteria.map { it.weight })
            assertEquals(listOf("sub-a", "sub-b"), rubric.criteria[1].subCriteria.map { it.id })

            // Re-seeding via Open cancels stale timers from prior session
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("distractor-1", 0),
                ),
            )
            stateTurbine.awaitItem()
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 0, text = "45"))
            stateTurbine.awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("exec", 3),
                ),
            )
            val reseeded = stateTurbine.awaitItem()
            advanceTimeBy(2_000L)
            runCurrent()
            stateTurbine.expectNoEvents()
            assertEquals(10, reseeded.items[0].weightPercent)

            stateTurbine.cancelAndIgnoreRemainingEvents()
            eventTurbine.cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun sliderAndSplitEvenlyKeepSum100AndUpdateFocusedCriterion() = runTest {
        val criteria = sampleCriteriaWithDistractors()
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("distractor-1", 0),
                ),
            )
            awaitItem()

            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            awaitItem()

            // Active error on row 2 is cleared when slider moves row 2 (after distractors 0, 1)
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 2, text = "95"))
            val errored = awaitItem()
            assertIs<WeightFieldFeedback.ImmediateError>(errored.items[2].feedback)

            sut.sendCommand(WeightsEditorCommand.SetSliderPercent(index = 2, percent = 95))
            val sliderUpdated = awaitItem()
            assertEquals(2, sliderUpdated.focusedIndex)
            assertEquals(90, sliderUpdated.items[2].weightPercent)
            assertNull(sliderUpdated.items[2].feedback)
            assertEquals(10, sliderUpdated.items[0].weightPercent)
            assertEquals(100, sliderUpdated.items.sumOf { it.weightPercent })

            sut.sendCommand(WeightsEditorCommand.SplitEvenly)
            val split = awaitItem()
            assertEquals(listOf(10, 30, 30, 30), split.items.map { it.weightPercent })

            sut.sendCommand(WeightsEditorCommand.ToggleLock(1))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ToggleLock(2))
            val soleUnlocked = awaitItem()
            assertFalse(soleUnlocked.isSplitEvenlyEnabled)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun debounceAppliesValidAfter1500msAndResetsOnKeystroke() = runTest {
        val criteria = sampleGrammarSubCriteriaAsMain()
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("conjugation", 1),
                ),
            )
            awaitItem()

            // Keystroke 1 at t = 0 ms
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "6"))
            val pending6 = awaitItem()
            assertEquals("6", pending6.items[1].fieldText)
            assertEquals(50, pending6.items[1].weightPercent)

            // Advance 800 ms, then keystroke 2 ("60") -> resets 1.5 s timer to t = 2_300 ms
            advanceTimeBy(800L)
            runCurrent()
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "60"))
            val pending60 = awaitItem()
            assertEquals("60", pending60.items[1].fieldText)
            assertEquals(50, pending60.items[1].weightPercent)

            // At t = 1_500 ms (700 ms later): original timer was cancelled, must NOT apply
            advanceTimeBy(700L)
            runCurrent()
            expectNoEvents()

            // At t = 2_299 ms (1_499 ms after second keystroke): still pending
            advanceTimeBy(799L)
            runCurrent()
            expectNoEvents()

            // At exact t = 2_300 ms (1_500 ms after second keystroke): applies 60%
            advanceTimeBy(1L)
            runCurrent()
            val committed = awaitItem()
            assertEquals(60, committed.items[1].weightPercent)
            assertEquals("60", committed.items[1].fieldText)
            assertEquals(listOf(20, 60, 20), committed.items.map { it.weightPercent })

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun debounceRevertsInvalidAfter1500msAndShowsPreviousValue() = runTest {
        val criteria = sampleGrammarSubCriteriaAsMain()
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("conjugation", 1),
                ),
            )
            awaitItem()

            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            awaitItem()

            // Type "80" when Accents (25%) is locked -> max = 75
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "80"))
            val errored = awaitItem()
            assertEquals("80", errored.items[1].fieldText)
            assertEquals(
                WeightFieldFeedback.ImmediateError(WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25)),
                errored.items[1].feedback,
            )

            // At 1_499 ms still shows "80" + ImmediateError
            advanceTimeBy(1_499L)
            runCurrent()
            expectNoEvents()

            // At 1_500 ms reverts to "50" with Reverted feedback
            advanceTimeBy(1L)
            runCurrent()
            val reverted = awaitItem()
            assertEquals("50", reverted.items[1].fieldText)
            assertEquals(50, reverted.items[1].weightPercent)
            assertEquals(
                WeightFieldFeedback.Reverted(
                    previousPercent = 50,
                    reason = WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25),
                ),
                reverted.items[1].feedback,
            )

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun blurAndEnterCommitOrRevertImmediatelyAndCancelTimer() = runTest {
        val criteria = sampleGrammarSubCriteriaAsMain()
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("conjugation", 1),
                ),
            )
            awaitItem()

            // Valid immediate commit via CommitField (blur/Enter)
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "60"))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.CommitField(index = 1))
            val committed = awaitItem()
            assertEquals(60, committed.items[1].weightPercent)
            assertNull(committed.items[1].feedback)

            // Timer was cancelled -> advancing 1_500 ms emits nothing
            advanceTimeBy(1_500L)
            runCurrent()
            expectNoEvents()

            // Invalid immediate revert via CommitField (blur/Enter)
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "abc"))
            val errored = awaitItem()
            assertIs<WeightFieldFeedback.ImmediateError>(errored.items[1].feedback)

            sut.sendCommand(WeightsEditorCommand.CommitField(index = 1))
            val reverted = awaitItem()
            assertEquals("60", reverted.items[1].fieldText)
            assertEquals(
                WeightFieldFeedback.Reverted(
                    previousPercent = 60,
                    reason = WeightFieldFeedback.InvalidReason.NotWholeNumberInRange(100),
                ),
                reverted.items[1].feedback,
            )

            // Timer was cancelled -> advancing 1_500 ms produces zero duplicate emissions
            advanceTimeBy(1_500L)
            runCurrent()
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun soleUnlockedWeightInUIModelDisablesControlsAndRestoresOnUnlock() = runTest {
        val criteria = sampleGrammarSubCriteriaAsMain()
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("conjugation", 1),
                ),
            )
            awaitItem()

            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ToggleLock(2))
            val soleState = awaitItem()
            assertFalse(soleState.items[1].canChange)
            assertTrue(soleState.items[1].isSoleUnlocked)
            assertTrue(soleState.items[1].showSoleUnlockedNote)
            assertFalse(soleState.items[1].canToggleLock)
            assertFalse(soleState.isSplitEvenlyEnabled)

            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            val restored = awaitItem()
            assertTrue(restored.items[1].canChange)
            assertFalse(restored.items[1].showSoleUnlockedNote)
            assertTrue(restored.isSplitEvenlyEnabled)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun dragBoundaryFocusCriterionAndUntouchedCommandsBehaveSafely() = runTest {
        val criteria = sampleCriteriaWithDistractors()
        val sut = createSUT()

        turbineScope {
            val stateTurbine = sut.uiState.testIn(backgroundScope)
            val eventTurbine = sut.eventFlow().testIn(backgroundScope)

            stateTurbine.awaitItem()
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = criteria,
                    request = WeightEditRequest.MainCriteria("distractor-1", 0),
                ),
            )
            stateTurbine.awaitItem()

            sut.sendCommand(WeightsEditorCommand.FocusCriterion(3))
            val focused = stateTurbine.awaitItem()
            assertEquals(3, focused.focusedIndex)
            assertEquals("exec", focused.focusedItem?.id)

            // Untouched CommitField and out-of-range ChangeFieldText produce no spurious updates
            sut.sendCommand(WeightsEditorCommand.CommitField(3))
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(99, "50"))
            runCurrent()
            stateTurbine.expectNoEvents()

            // Drag boundary 1<->2 after distractor 0 updates weights and cancels active field timer
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(2, "60"))
            stateTurbine.awaitItem()
            sut.sendCommand(WeightsEditorCommand.DragBoundary(leftIndex = 1, newLeftFraction = 0.50))
            val dragged = stateTurbine.awaitItem()
            assertEquals(listOf(10, 50, 20, 20), dragged.items.map { it.weightPercent })
            advanceTimeBy(1_600L)
            runCurrent()
            stateTurbine.expectNoEvents()

            // Empty criteria session still applies cleanly without crashing
            sut.sendCommand(
                WeightsEditorCommand.Open(
                    criteria = persistentListOf(),
                    request = WeightEditRequest.MainCriteria("none", 0),
                ),
            )
            val emptyOpened = stateTurbine.awaitItem()
            assertTrue(emptyOpened.items.isEmpty())
            sut.sendCommand(WeightsEditorCommand.Apply)
            val appliedEmpty = assertIs<WeightsEditorUIEvent.ApplyCriteria>(eventTurbine.awaitItem())
            assertTrue(appliedEmpty.updatedCriteria.isEmpty())

            stateTurbine.cancelAndIgnoreRemainingEvents()
            eventTurbine.cancelAndIgnoreRemainingEvents()
        }
    }

    private fun sampleCriteriaWithDistractors(): PersistentList<Criterion> = persistentListOf(
        Criterion(id = "distractor-1", name = "Distractor 1", weight = 0.10),
        Criterion(
            id = "distractor-2",
            name = "Vocabulary",
            weight = 0.30,
            subCriteria = persistentListOf(
                Criterion(id = "sub-a", name = "Range", weight = 0.50),
                Criterion(id = "sub-b", name = "Accuracy", weight = 0.50),
            ),
        ),
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.40,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.25),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
                Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
            ),
        ),
        Criterion(id = "exec", name = "Execution", weight = 0.20),
    )

    private fun sampleGrammarSubCriteriaAsMain(): PersistentList<Criterion> = persistentListOf(
        Criterion(id = "accents", name = "Accents", weight = 0.25),
        Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
        Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
    )
}
