package de.felixlf.gradingscale2.features.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.rubric.ScaleChange
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.entities.util.ResourceGradeScaleGenerator
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsDraftReducer
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsStepCommand
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every change between the scales that the app really ships (#76), one criterion with a text in every level. Here and not
 * in :core:domain, because the file with the scales belongs to :core:ui.
 */
class ShippedScalesDescriptorsTest {
    private val scales: List<GradeScale> = runBlocking { ResourceGradeScaleGenerator(TestDispatchers).getGradeScales() }
    private val pairs = scales.flatMap { from -> scales.filter { it.id != from.id }.map { to -> ScalePair(from, to) } }
    private val onePerGrade = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade)

    private class ScalePair(val from: GradeScale, val to: GradeScale) {
        val name = "${from.gradeScaleName} to ${to.gradeScaleName}"
    }

    /** One text per active level, named by its place from the better to the weaker one. */
    private fun written(scale: GradeScale, levels: LevelsDraft): RubricDraft {
        val draft = RubricDraft.Empty.withCriteria(persistentListOf(Criterion(CRITERION, "Execution", 1.0))).copy(levels = levels)
        val texts = draft.activeLevels(scale).mapIndexed { index, level -> Descriptor("", CRITERION, level.key, textOf(index)) }
        return draft.copy(rubric = draft.rubric.copy(gradeScaleId = scale.id, descriptors = texts.toPersistentList()))
    }

    private fun textOf(index: Int) = "Text ${index + 1}."

    /** What the wizard does by itself: scales with more than 7 grades get 4 suggested levels. */
    private fun suggestedFor(scale: GradeScale, levels: LevelsDraft): LevelsDraft =
        if (levels.needsSuggestion(scale)) levels.withSuggestion(scale) { it.name } else levels

    private fun RubricDraft.changeInWizard(from: GradeScale, to: GradeScale): ScaleChange {
        val picked = withGradeScale(to, from)
        val levels = picked.draft.levels
        return if (levels.needsSuggestion(to)) picked.draft.withLevels(suggestedFor(to, levels), to, previousScale = from) else picked
    }

    /** The active texts of all cells one after the other, each split into the texts that were joined there. */
    private fun RubricDraft.cells(scale: GradeScale): List<List<String>> {
        val textByKey = rubric.descriptors.associate { it.levelKey to it.text }
        return activeLevels(scale).map { textByKey[it.key].orEmpty().split("\n\n").filter(String::isNotEmpty) }
    }

    /** Every text is somewhere, and the cells still go from the better to the weaker texts. */
    private fun assertNothingLost(textCount: Int, changed: RubricDraft, scale: GradeScale, message: String) {
        val texts = changed.cells(scale).flatten()
        assertEquals((0 until textCount).map(::textOf), texts.distinct(), message)
        assertTrue(changed.cells(scale).none { it.isEmpty() }, message)
    }

    private fun joinedCount(change: ScaleChange): Int = (change.outcome as? ScaleChangeOutcome.DescriptorsJoined)?.joinedCount ?: 0

    @Test
    fun theAppShips10Scales() {
        assertEquals(10, scales.size)
        assertEquals(90, pairs.size)
    }

    @Test
    fun suggestedLevels_noTextIsLost_andGoingBackGivesTheOriginals() {
        val joined = pairs.map { pair ->
            val start = written(pair.from, suggestedFor(pair.from, LevelsDraft()))
            val change = start.changeInWizard(pair.from, pair.to)
            assertNothingLost(start.rubric.descriptors.size, change.draft, pair.to, pair.name)

            val back = change.draft.changeInWizard(pair.to, pair.from).draft
            assertEquals(start.cells(pair.from), back.cells(pair.from), "${pair.name} and back")
            joinedCount(change)
        }
        assertEquals(51, joined.sum())
        assertEquals(30, joined.count { it > 0 })
    }

    @Test
    fun onePerGrade_noTextIsLost_andGoingBackGivesTheOriginals() {
        val joined = pairs.map { pair ->
            val start = written(pair.from, onePerGrade)
            val change = start.withGradeScale(pair.to, pair.from)
            assertNothingLost(start.rubric.descriptors.size, change.draft, pair.to, pair.name)

            val back = change.draft.withGradeScale(pair.from, pair.to).draft
            assertEquals(start.rubric.descriptors, back.rubric.descriptors, "${pair.name} and back")
            joinedCount(change)
        }
        assertEquals(675, joined.sum())
        assertEquals(61, joined.count { it > 0 })
    }

    /** The copy holds whole percents only, and that must not change where a text goes. */
    @Test
    fun onePerGrade_theKeptLevelsOfADeletedScale_giveTheSame() {
        pairs.forEach { pair ->
            val live = written(pair.from, onePerGrade)
            val deleted = live.copy(rubric = live.rubric.copy(deletedScaleLevels = Levels.copyOf(pair.from)))

            assertEquals(live.withGradeScale(pair.to, pair.from), deleted.withGradeScale(pair.to, previousScale = null), pair.name)
        }
    }

    @Test
    fun onePerGrade_twoChangesInARow_loseAndRepeatNoText() {
        pairs.forEach { first ->
            val start = written(first.from, onePerGrade)
            val between = start.withGradeScale(first.to, first.from).draft
            scales.filter { it.id != first.from.id && it.id != first.to.id }.forEach { last ->
                val end = between.withGradeScale(last, first.to).draft
                val message = "${first.name} to ${last.gradeScaleName}"
                assertNothingLost(start.rubric.descriptors.size, end, last, message)
                assertTrue(end.cells(last).all { it.distinct() == it }, message)
            }
        }
    }

    /** The switch of wizard step 3, which brings the suggested levels along. */
    private fun RubricDraft.choose(mode: LevelModeChoice, scale: GradeScale): ScaleChange {
        val command = LevelsStepCommand.SelectMode(mode)
        val chosen = LevelsDraftReducer.reduce(levels, command, scale, LevelsTestFixtures.names) { error("no level is added") }
        return withLevels(chosen, scale)
    }

    @Test
    fun onePerGradeToCustomLevels_noTextIsLost_andGoingBackGivesTheOriginals() {
        val joined = scales.map { scale ->
            val start = written(scale, onePerGrade)
            val change = start.choose(LevelModeChoice.Custom, scale)
            assertNothingLost(start.rubric.descriptors.size, change.draft, scale, scale.gradeScaleName)

            val back = change.draft.choose(LevelModeChoice.OnePerGrade, scale)
            assertEquals(start.rubric.descriptors, back.draft.rubric.descriptors, "${scale.gradeScaleName} and back")
            assertEquals(ScaleChangeOutcome.DescriptorsRestored, back.outcome)
            joinedCount(change)
        }
        assertEquals(listOf(2, 12, 47, 2, 20, 12, 1, 9, 7, 6), joined)
    }

    /** The edited text stays on its level, and the originals stay on the grades. */
    @Test
    fun onePerGradeToCustomLevels_editedThereAndLeft_bothSetsStay() = scales.forEach { scale ->
        val start = written(scale, onePerGrade)
        val custom = start.choose(LevelModeChoice.Custom, scale).draft
        val lowest = custom.activeLevels(scale).last().key
        val edited = custom.withDescriptorEdit(DescriptorEdit(CRITERION, lowest, "Edited"))

        val back = edited.choose(LevelModeChoice.OnePerGrade, scale).draft
        assertEquals(start.cells(scale), back.cells(scale), scale.gradeScaleName)
        val again = back.choose(LevelModeChoice.Custom, scale).draft
        assertEquals(custom.cells(scale).dropLast(1) + listOf(listOf("Edited")), again.cells(scale), scale.gradeScaleName)
    }

    private object TestDispatchers : DispatcherProvider {
        override val main = Dispatchers.Unconfined
        override val immediate = Dispatchers.Unconfined
        override val io = Dispatchers.IO
    }

    private companion object {
        const val CRITERION = "execution"
    }
}
