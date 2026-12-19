package de.felixlf.gradingscale2.entities.rubric

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.grundschule
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.kmk
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.levels
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.scaleWithGrades
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.startHundredths
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LevelsDraftTest {

    private val labelName: (LevelPresetLabel) -> String = { "label-${it.name}" }

    private val custom = LevelsDraft(modeChoice = LevelModeChoice.Custom)

    @Test
    fun resolvedMode_defaultsToCustomAboveSevenGrades() {
        assertEquals(LevelModeChoice.OnePerGrade, LevelsDraft().resolvedMode(scaleWithGrades(7)))
        assertEquals(LevelModeChoice.Custom, LevelsDraft().resolvedMode(scaleWithGrades(8)))
        assertEquals(LevelModeChoice.Custom, LevelsDraft().resolvedMode(kmk))

        assertEquals(LevelModeChoice.Custom, custom.resolvedMode(scaleWithGrades(7)))
        assertEquals(LevelModeChoice.OnePerGrade, LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade).resolvedMode(kmk))
    }

    @Test
    fun needsSuggestion_and_withSuggestion() {
        assertTrue(custom.needsSuggestion(grundschule))
        assertTrue(LevelsDraft().needsSuggestion(kmk))
        assertFalse(LevelsDraft().needsSuggestion(grundschule))
        assertFalse(LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade).needsSuggestion(kmk))

        val suggested = LevelsDraft().withSuggestion(kmk, labelName)
        assertNull(suggested.modeChoice)
        assertEquals(listOf(80, 60, 40, 0), suggested.customLevels?.startHundredths())
        assertEquals(listOf("label-EXCELLENT", "label-GOOD", "label-BASIC", "label-NOT_YET"), suggested.customLevels?.map { it.name })
        assertEquals("kmk", suggested.suggestedForScaleId)
        assertFalse(suggested.needsSuggestion(kmk))
        assertTrue(suggested.copy(modeChoice = LevelModeChoice.Custom).needsSuggestion(grundschule))
        assertFalse(suggested.copy(modeChoice = LevelModeChoice.OnePerGrade).needsSuggestion(grundschule))

        val edited = custom.copy(customLevels = levels(70, 0))
        assertFalse(edited.needsSuggestion(kmk))
        assertFalse(edited.needsSuggestion(grundschule))
        assertFalse(LevelsDraft.StartEmpty.needsSuggestion(kmk))
        assertEquals(persistentListOf(), LevelsDraft.StartEmpty.customLevels)
        assertEquals(LevelModeChoice.Custom, LevelsDraft.StartEmpty.modeChoice)
        assertNull(LevelsDraft.StartEmpty.suggestedForScaleId)
    }

    @Test
    fun withSuggestion_replacesPreviousScaleSuggestion() {
        val forKmk = custom.withSuggestion(kmk, labelName)

        val forGrundschule = forKmk.withSuggestion(grundschule, labelName)

        assertEquals(listOf(81, 50, 23, 0), forGrundschule.customLevels?.startHundredths())
        assertEquals("grundschule", forGrundschule.suggestedForScaleId)
        assertEquals(LevelModeChoice.Custom, forGrundschule.modeChoice)
    }

    @Test
    fun canProceed_and_toLevelMode() {
        val onePerGrade = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade)
        assertTrue(onePerGrade.canProceed(kmk))
        assertEquals(Some(LevelMode.OnePerGrade), onePerGrade.toLevelMode(kmk))
        assertTrue(LevelsDraft().canProceed(grundschule))
        assertEquals(Some(LevelMode.OnePerGrade), LevelsDraft().toLevelMode(grundschule))

        assertFalse(custom.canProceed(kmk))
        assertEquals(None, custom.toLevelMode(kmk))
        val staleSuggestion = custom.withSuggestion(kmk, labelName)
        assertFalse(staleSuggestion.canProceed(grundschule))
        assertEquals(None, staleSuggestion.toLevelMode(grundschule))

        val valid = custom.copy(customLevels = levels(81, 50, 0))
        assertTrue(valid.canProceed(grundschule))
        assertEquals(Some(LevelMode.Custom(levels(81, 50, 0))), valid.toLevelMode(grundschule))
        assertTrue(staleSuggestion.canProceed(kmk))
        assertEquals(Some(LevelMode.Custom(staleSuggestion.customLevels!!)), staleSuggestion.toLevelMode(kmk))

        assertFalse(LevelsDraft.StartEmpty.canProceed(kmk))
        assertEquals(Some(LevelMode.Custom(persistentListOf())), LevelsDraft.StartEmpty.toLevelMode(kmk))
        assertFalse(custom.copy(customLevels = levels(0)).canProceed(kmk))

        val invalid = custom.copy(customLevels = levels(81, 85, 30, 0))
        assertFalse(invalid.canProceed(grundschule))
        assertEquals(Some(LevelMode.Custom(levels(81, 85, 30, 0))), invalid.toLevelMode(grundschule))

        val splitsOnly = custom.copy(customLevels = levels(70, 50, 23, 0))
        assertTrue(splitsOnly.canProceed(grundschule))
    }

    @Test
    fun isUntouched_onlyWithoutModePickAndWithoutEditedList() {
        assertTrue(LevelsDraft().isUntouched)
        assertTrue(LevelsDraft().withSuggestion(kmk, labelName).isUntouched)

        assertFalse(LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade).isUntouched)
        assertFalse(LevelsDraft(modeChoice = LevelModeChoice.Custom).isUntouched)
        assertFalse(LevelsDraft().withSuggestion(kmk, labelName).copy(modeChoice = LevelModeChoice.Custom).isUntouched)
        assertFalse(LevelsDraft(customLevels = levels(70, 0)).isUntouched)
        assertFalse(LevelsDraft(customLevels = persistentListOf()).isUntouched)
        assertFalse(LevelsDraft.StartEmpty.isUntouched)
    }
}
