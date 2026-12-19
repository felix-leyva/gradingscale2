package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.grundschule
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.kmk
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.names
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.sevenGrades
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LevelsStepModelBuilderTest {

    private val custom = LevelsDraft(modeChoice = LevelModeChoice.Custom)

    private fun build(scale: GradeScale, draft: LevelsDraft) = LevelsStepModelBuilder.build(scale, draft, names)

    @Test
    fun build_orchestrates_modeStatusAndProceed() {
        val grundschuleModel = build(grundschule, LevelsDraft())
        assertEquals(LevelModeChoice.OnePerGrade, grundschuleModel.mode)
        assertTrue(grundschuleModel.canProceed)
        assertFalse(grundschuleModel.showsManyGradesHint)
        assertEquals("Scale grundschule", grundschuleModel.scaleName)
        assertEquals(6, grundschuleModel.gradeCount)
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), grundschuleModel.gradeRows.map { it.name })
        assertTrue(grundschuleModel.gradePreview.all { it.isOwnLevel })
        assertFalse(grundschuleModel.hasCustomLevels)

        val kmkGrade = build(kmk, LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade))
        assertTrue(kmkGrade.showsManyGradesHint)
        assertEquals(16, kmkGrade.gradeCount)
        assertFalse(build(sevenGrades, LevelsDraft()).showsManyGradesHint)
        assertEquals(LevelModeChoice.OnePerGrade, build(sevenGrades, LevelsDraft()).mode)
        assertFalse(build(kmk, custom).showsManyGradesHint)
    }

    @Test
    fun build_untouchedCustomDraft_showsSuggestionButCannotProceed() {
        val untouched = build(kmk, LevelsDraft())

        assertEquals(LevelModeChoice.Custom, untouched.mode)
        assertEquals(listOf("Excellent", "Good", "Basic", "Not yet"), untouched.customRows.map { it.name })
        assertEquals(CustomLevelsStatus.Ready, untouched.status)
        assertFalse(untouched.canProceed)
        assertEquals(listOf(40, 20, 20, 21), untouched.barSegments.map { it.widthPercent })
        assertTrue(untouched.canAddLevel)

        val materialised = build(kmk, LevelsDraft().withSuggestion(kmk, names::presetLabel))
        assertTrue(materialised.canProceed)
        assertEquals(untouched.customRows, materialised.customRows)

        val staleForOtherScale = build(grundschule, custom.withSuggestion(kmk, names::presetLabel))
        assertEquals(listOf(81, 50, 23, 0), staleForOtherScale.customRows.map { it.startInput })
        assertFalse(staleForOtherScale.canProceed)
    }

    @Test
    fun build_statusPerLevelList() {
        assertEquals(CustomLevelsStatus.NoLevels, build(kmk, LevelsDraft.StartEmpty).status)
        assertFalse(build(kmk, LevelsDraft.StartEmpty).hasCustomLevels)
        assertFalse(build(kmk, LevelsDraft.StartEmpty).canProceed)
        assertEquals(CustomLevelsStatus.OneLevel, build(kmk, custom.copy(customLevels = levels(0))).status)
        assertFalse(build(kmk, custom.copy(customLevels = levels(0))).canProceed)

        val invalid = build(grundschule, custom.copy(customLevels = levels(81, 85, 30, 0)))
        assertEquals(CustomLevelsStatus.HasErrors, invalid.status)
        assertFalse(invalid.canProceed)

        val split = build(grundschule, custom.copy(customLevels = levels(70, 50, 23, 0)))
        assertEquals(CustomLevelsStatus.Ready, split.status)
        assertTrue(split.canProceed)
        assertTrue(split.hasCustomLevels)
        assertEquals(listOf(listOf("Excellent", "Good")), split.gradePreview.filter { it.isSplit }.map { it.levelNames })
    }

    @Test
    fun build_oneLevelPerPoint_disablesAddLevel() {
        val full = custom.copy(customLevels = levels(*(100 downTo 0).toList().toIntArray()))

        assertFalse(build(kmk, full).canAddLevel)
    }
}
