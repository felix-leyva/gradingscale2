package de.felixlf.gradingscale2.features.rubric.components.weights

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WeightsEditorUIModelTest {
    private val defaultSiblings = persistentListOf(
        Criterion(id = "vocab", name = "Vocabulary", weight = 0.25),
        Criterion(id = "grammar", name = "Grammar", weight = 0.50),
        Criterion(id = "execution", name = "Execution", weight = 0.25),
    )

    @Test
    fun initialState_preservesExactThirdsAndAppliesWithoutDrift() = runTest {
        val thirds = persistentListOf(
            Criterion(id = "a", name = "A", weight = 1.0 / 3.0),
            Criterion(id = "b", name = "B", weight = 1.0 / 3.0),
            Criterion(id = "c", name = "C", weight = 1.0 / 3.0),
        )
        val sut = createSut(
            scope = WeightsEditorScope.SubCriteria(parentName = "Grammar"),
            siblings = thirds,
            initialFocusedIndex = 1,
        )

        sut.uiState.test {
            val state = awaitItem()
            assertEquals(WeightsEditorScope.SubCriteria("Grammar"), state.scope)
            assertTrue(state.items.all { item -> item.displayPercent == 33 })
            assertTrue(state.canSplitEvenly)
            assertTrue(state.canApply)

            sut.events.test {
                sut.sendCommand(WeightsEditorCommand.Apply)
                val event = awaitItem() as WeightsEditorUIEvent.Applied
                event.weights.forEach { weight ->
                    assertTrue(abs(weight - 1.0 / 3.0) <= WeightMath.EPSILON)
                }
                assertTrue(WeightMath.sumsToTotal(event.weights))
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun invalidFieldInput_showsErrorImmediatelyAndRevertsAfter1500ms() = runTest {
        val sut = createSut()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            awaitItem()

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "80"))
            val errorState = awaitItem()
            assertEquals("80", errorState.items[1].fieldText)
            assertEquals(
                WeightsEditorFieldError.MaxExceeded(maxPercent = 75, lockedPercent = 25),
                errorState.items[1].fieldError,
            )
            assertEquals(0.50, errorState.items[1].weight)
            assertTrue(errorState.canApply)

            advanceTimeBy(1_499L)
            runCurrent()
            expectNoEvents()

            advanceTimeBy(1L)
            runCurrent()
            val revertedState = awaitItem()
            assertEquals("50", revertedState.items[1].fieldText)
            assertNull(revertedState.items[1].fieldError)
            assertEquals(
                WeightsEditorRevertNotice(
                    previousPercent = 50,
                    reason = WeightsEditorFieldError.MaxExceeded(maxPercent = 75, lockedPercent = 25),
                ),
                revertedState.items[1].revertNotice,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun validFieldInput_cancelsPriorRevertAndAppliesAt1500ms() = runTest {
        val sut = createSut()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            awaitItem()

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "80"))
            awaitItem()

            advanceTimeBy(1_000L)
            runCurrent()
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "60"))
            val pendingValid = awaitItem()
            assertEquals("60", pendingValid.items[1].fieldText)
            assertNull(pendingValid.items[1].fieldError)
            assertEquals(0.50, pendingValid.items[1].weight)

            advanceTimeBy(500L)
            runCurrent()
            expectNoEvents()

            advanceTimeBy(1_000L)
            runCurrent()
            val applied = awaitItem()
            assertTrue(abs(applied.items[1].weight - 0.60) <= WeightMath.EPSILON)
            assertTrue(abs(applied.items[2].weight - 0.15) <= WeightMath.EPSILON)
            assertNull(applied.items[1].revertNotice)
            assertTrue(WeightMath.sumsToTotal(applied.items.map { item -> item.weight }))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun blurAndSubmit_applyValidOrRevertInvalidImmediately() = runTest {
        val sut = createSut()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "60"))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.SubmitField(index = 1))
            val submitted = awaitItem()
            assertTrue(abs(submitted.items[1].weight - 0.60) <= WeightMath.EPSILON)

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "40"))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.BlurField(index = 1))
            val blurredValid = awaitItem()
            assertTrue(abs(blurredValid.items[1].weight - 0.40) <= WeightMath.EPSILON)

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "abc"))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.BlurField(index = 1))
            val blurredInvalid = awaitItem()
            assertEquals("40", blurredInvalid.items[1].fieldText)
            assertNotNull(blurredInvalid.items[1].revertNotice)
            assertTrue(blurredInvalid.items[1].revertNotice?.reason is WeightsEditorFieldError.InvalidWholeNumber)

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "45"))
            val nextEdit = awaitItem()
            assertNull(nextEdit.items[1].revertNotice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun externalMutations_cancelPendingDraftAndKeepTotalOne() = runTest {
        val sut = createSut()

        sut.uiState.test {
            val initial = awaitItem()
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 0, text = "999"))
            awaitItem()

            sut.sendCommand(WeightsEditorCommand.DragHandle(initial.handles[0], targetFraction = 0.40))
            val afterDrag = awaitItem()
            assertNull(afterDrag.items[0].fieldError)
            assertTrue(WeightMath.sumsToTotal(afterDrag.items.map { item -> item.weight }))

            advanceTimeBy(2_000L)
            runCurrent()
            expectNoEvents()

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "abc"))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.SplitEvenly)
            val afterSplit = awaitItem()
            assertNull(afterSplit.items[1].fieldError)
            assertTrue(WeightMath.sumsToTotal(afterSplit.items.map { item -> item.weight }))

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 0, text = "abc"))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ChangeSlider(index = 2, weight = 0.50))
            val afterSlider = awaitItem()
            assertEquals(2, afterSlider.focusedIndex)
            assertNull(afterSlider.items[0].fieldError)
            assertTrue(abs(afterSlider.items[2].weight - 0.50) <= WeightMath.EPSILON)
            assertTrue(WeightMath.sumsToTotal(afterSlider.items.map { item -> item.weight }))

            advanceTimeBy(2_000L)
            runCurrent()
            expectNoEvents()

            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "999"))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ToggleLock(index = 0))
            val afterLock = awaitItem()
            assertTrue(afterLock.items[0].isLocked)
            assertNull(afterLock.items[1].fieldError)
            assertNull(afterLock.items[1].revertNotice)

            advanceTimeBy(2_000L)
            runCurrent()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun focusCriterion_updatesValidAndIgnoresOutOfBounds() = runTest {
        val sut = createSut(initialFocusedIndex = 0)

        sut.uiState.test {
            val initial = awaitItem()
            assertEquals(0, initial.focusedIndex)

            sut.sendCommand(WeightsEditorCommand.FocusCriterion(index = -1))
            sut.sendCommand(WeightsEditorCommand.FocusCriterion(index = defaultSiblings.size))
            expectNoEvents()

            sut.sendCommand(WeightsEditorCommand.FocusCriterion(index = 2))
            val focused = awaitItem()
            assertEquals(2, focused.focusedIndex)
            assertTrue(focused.items[2].isFocused)
            assertFalse(focused.items[0].isFocused)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun singleItemList_isReadOnlyWithNoHandlesOrSplit() = runTest {
        val sut = createSut(siblings = persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)))

        sut.uiState.test {
            val state = awaitItem()
            assertTrue(state.isOnlyOneUnlocked)
            assertFalse(state.items[0].canEdit)
            assertTrue(state.items[0].canToggleLock)
            assertFalse(state.canSplitEvenly)
            assertTrue(state.handles.isEmpty())
            assertTrue(state.canApply)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun singleUnlockedAndAllLocked_matchPrototypeToggleRules() = runTest {
        val sut = createSut()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            awaitItem()
            sut.sendCommand(WeightsEditorCommand.ToggleLock(1))
            val singleUnlocked = awaitItem()
            assertTrue(singleUnlocked.isOnlyOneUnlocked)
            assertFalse(singleUnlocked.canSplitEvenly)
            assertFalse(singleUnlocked.items[2].canEdit)
            assertTrue(singleUnlocked.items[2].canToggleLock)

            sut.sendCommand(WeightsEditorCommand.ChangeSlider(2, 0.90))
            sut.sendCommand(WeightsEditorCommand.ChangeFieldText(2, "90"))
            expectNoEvents()

            sut.sendCommand(WeightsEditorCommand.ToggleLock(2))
            val allLocked = awaitItem()
            assertFalse(allLocked.isOnlyOneUnlocked)
            assertFalse(allLocked.canSplitEvenly)
            assertTrue(allLocked.handles.isEmpty())
            assertTrue(allLocked.canApply)
            assertTrue(allLocked.items.all { item -> item.isLocked && !item.canEdit && item.canToggleLock })

            sut.sendCommand(WeightsEditorCommand.ToggleLock(0))
            val oneUnlockedAgain = awaitItem()
            assertTrue(oneUnlockedAgain.isOnlyOneUnlocked)
            assertFalse(oneUnlockedAgain.canSplitEvenly)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cancelAndApply_emitOneShotEventsAndForwardWarning() = runTest {
        val warning = "14 students graded"
        val sut = createSut(inUseWarning = warning)

        sut.uiState.test {
            val stateTurbine = this
            val initial = stateTurbine.awaitItem()
            assertEquals(warning, initial.inUseWarning)

            sut.events.test {
                sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "60"))
                stateTurbine.awaitItem()
                sut.sendCommand(WeightsEditorCommand.Apply)
                val applied = awaitItem() as WeightsEditorUIEvent.Applied
                stateTurbine.awaitItem()
                assertTrue(abs(applied.weights[1] - 0.60) <= WeightMath.EPSILON)
                assertTrue(WeightMath.sumsToTotal(applied.weights))

                sut.sendCommand(WeightsEditorCommand.ChangeFieldText(index = 1, text = "999"))
                stateTurbine.awaitItem()
                sut.sendCommand(WeightsEditorCommand.Apply)
                val appliedAfterInvalid = awaitItem() as WeightsEditorUIEvent.Applied
                stateTurbine.awaitItem()
                assertTrue(abs(appliedAfterInvalid.weights[1] - 0.60) <= WeightMath.EPSILON)

                sut.sendCommand(WeightsEditorCommand.Cancel)
                assertEquals(WeightsEditorUIEvent.Dismissed, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun TestScope.createSut(
        scope: WeightsEditorScope = WeightsEditorScope.MainCriteria,
        siblings: ImmutableList<Criterion> = defaultSiblings,
        initialFocusedIndex: Int = 0,
        inUseWarning: String? = null,
    ): WeightsEditorUIModelImpl = WeightsEditorUIModelImpl(
        scope = backgroundScope,
        editorScope = scope,
        siblings = siblings,
        initialFocusedIndex = initialFocusedIndex,
        inUseWarning = inUseWarning,
    )
}
