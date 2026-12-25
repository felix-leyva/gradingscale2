package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelPreset
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.grundschule
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.kmk
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.names
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.starts
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame

class LevelsDraftReducerTest {

    private var idCalls = 0

    private fun reduce(draft: LevelsDraft, command: LevelsStepCommand, scale: GradeScale = kmk) =
        LevelsDraftReducer.reduce(draft, command, scale, names) {
            idCalls += 1
            "new$idCalls"
        }

    private val custom = LevelsDraft(modeChoice = LevelModeChoice.Custom)

    @Test
    fun reduce_firstEditMaterialisesSuggestion_andModeSwitchKeepsLevels() {
        val renamed = reduce(LevelsDraft(), LevelsStepCommand.Rename(levelId = "L2", name = "Solid"))

        assertEquals(listOf("Excellent", "Solid", "Basic", "Not yet"), renamed.customLevels?.map { it.name })
        assertEquals(listOf(80, 60, 40, 0), renamed.customLevels?.starts())
        assertEquals(listOf("L1", "L2", "L3", "L4"), renamed.customLevels?.map { it.id })
        assertNull(renamed.suggestedForScaleId)
        assertNull(renamed.modeChoice)

        val onePerGrade = reduce(renamed, LevelsStepCommand.SelectMode(LevelModeChoice.OnePerGrade))
        assertEquals(LevelModeChoice.OnePerGrade, onePerGrade.modeChoice)
        assertSame(renamed.customLevels, onePerGrade.customLevels)

        val backToCustom = reduce(onePerGrade, LevelsStepCommand.SelectMode(LevelModeChoice.Custom))
        assertEquals(renamed.copy(modeChoice = LevelModeChoice.Custom), backToCustom)
    }

    @Test
    fun reduce_selectCustom_bringsTheSuggestionInTheSameStep() {
        val selectCustom = LevelsStepCommand.SelectMode(LevelModeChoice.Custom)

        val first = reduce(LevelsDraft(), selectCustom, scale = grundschule)
        assertEquals(custom.withSuggestion(grundschule, names::presetLabel), first)
        assertFalse(first.needsSuggestion(grundschule))

        val ofAnotherScale = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade).withSuggestion(kmk, names::presetLabel)
        assertEquals(first, reduce(ofAnotherScale, selectCustom, scale = grundschule), "an untouched suggestion follows the scale")

        val emptied = LevelsDraft.StartEmpty.copy(modeChoice = LevelModeChoice.OnePerGrade)
        assertEquals(LevelsDraft.StartEmpty, reduce(emptied, selectCustom), "an empty list is the teacher's own")
        assertEquals(0, idCalls)
    }

    @Test
    fun reduce_selectOnePerGrade_makesNoLevels() {
        val selected = reduce(LevelsDraft(), LevelsStepCommand.SelectMode(LevelModeChoice.OnePerGrade))

        assertEquals(LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade), selected)
    }

    @Test
    fun reduce_staleSuggestionForOtherScale_isReplacedBeforeEditing() {
        val suggestedForKmk = custom.withSuggestion(kmk, names::presetLabel)

        val edited = reduce(suggestedForKmk, LevelsStepCommand.SetStart(levelId = "L1", percent = 85), scale = grundschule)

        assertEquals(listOf(85, 50, 23, 0), edited.customLevels?.starts())
        assertNull(edited.suggestedForScaleId)
    }

    @Test
    fun reduce_editOnMaterialisedList_keepsItsLevels() {
        val draft = custom.copy(customLevels = levels(81, 50, 0))

        val renamed = reduce(draft, LevelsStepCommand.Rename(levelId = "g", name = "Fine"))

        assertEquals(listOf("Excellent", "Fine", "Basic"), renamed.customLevels?.map { it.name })
        assertEquals(listOf(81, 50, 0), renamed.customLevels?.starts())
    }

    @Test
    fun reduce_addLevel_namesIds_andNoIdOnNone() {
        val fromEmpty = reduce(LevelsDraft.StartEmpty, LevelsStepCommand.AddLevel)
        assertEquals<List<CustomLevel>?>(listOf(CustomLevel(id = "new1", name = "Level 1", startPercent = 0.0)), fromEmpty.customLevels)
        assertEquals(1, idCalls)

        val second = reduce(fromEmpty, LevelsStepCommand.AddLevel)
        assertEquals(listOf("New level", "Level 1"), second.customLevels?.map { it.name })
        assertEquals(listOf("new2", "new1"), second.customLevels?.map { it.id })
        assertEquals(listOf(50, 0), second.customLevels?.starts())
        assertEquals(2, idCalls)

        val fromSuggestion = reduce(custom.withSuggestion(kmk, names::presetLabel), LevelsStepCommand.AddLevel)
        assertEquals(listOf(80, 60, 40, 20, 0), fromSuggestion.customLevels?.starts())
        assertNull(fromSuggestion.suggestedForScaleId)
        assertEquals(3, idCalls)

        val full = custom.copy(customLevels = (100 downTo 0).map { CustomLevel("p$it", "P$it", it / 100.0) }.toPersistentList())
        assertSame(full, reduce(full, LevelsStepCommand.AddLevel))
        assertEquals(3, idCalls)
    }

    @Test
    fun reduce_setStart_nullStoresZero_staleIgnored() {
        val draft = custom.copy(customLevels = levels(80, 60, 40, 0))

        assertEquals(0.7, reduce(draft, LevelsStepCommand.SetStart("e", 70)).customLevels?.get(0)?.startPercent)
        assertEquals(listOf(80, 0, 40, 0), reduce(draft, LevelsStepCommand.SetStart("g", null)).customLevels?.starts())

        val removed = reduce(draft, LevelsStepCommand.RemoveLevel("n"))
        assertEquals(listOf(80, 60, 0), removed.customLevels?.starts())
        assertEquals(removed, reduce(removed, LevelsStepCommand.SetStart("n", 30)))
        assertEquals(removed, reduce(removed, LevelsStepCommand.SetStart("b", 30)))
    }

    @Test
    fun reduce_removeLevel_onUntouchedSuggestion_materialisesFirst() {
        val removed = reduce(LevelsDraft(), LevelsStepCommand.RemoveLevel("L4"))

        assertEquals(listOf(80, 60, 0), removed.customLevels?.starts())
        assertEquals(listOf("Excellent", "Good", "Basic"), removed.customLevels?.map { it.name })
    }

    @Test
    fun reduce_applyPreset_replacesList() {
        val emptied = LevelsDraft.StartEmpty

        val three = reduce(emptied, LevelsStepCommand.ApplyPreset(LevelPreset.THREE))
        assertEquals(listOf(70, 45, 0), three.customLevels?.starts())
        assertEquals(listOf("Very good", "Sufficient", "Not yet"), three.customLevels?.map { it.name })
        assertNull(three.suggestedForScaleId)

        val five = reduce(custom.copy(customLevels = levels(50, 0)), LevelsStepCommand.ApplyPreset(LevelPreset.FIVE))
        assertEquals(listOf(80, 65, 50, 33, 0), five.customLevels?.starts())

        val grundschuleFour = reduce(emptied, LevelsStepCommand.ApplyPreset(LevelPreset.FOUR), scale = grundschule)
        assertEquals(listOf(81, 50, 23, 0), grundschuleFour.customLevels?.starts())
        assertEquals(persistentListOf("L1", "L2", "L3", "L4"), grundschuleFour.customLevels?.map { it.id })
    }
}
