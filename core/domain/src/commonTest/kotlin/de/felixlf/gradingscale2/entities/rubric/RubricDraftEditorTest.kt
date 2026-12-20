package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.grundschule
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.kmk
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.levels
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The editor's additions to RubricDraft (#20): fromRubric round trip and scale switches with an outcome. */
class RubricDraftEditorTest {

    private val criteria = persistentListOf(
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.6,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.5),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.5),
            ),
        ),
        Criterion(id = "execution", name = "Execution", weight = 0.4),
    )

    private fun grundschuleKey(grade: Int) = "grundschule-$grade"

    private fun descriptor(criterionId: String, levelKey: String, text: String) =
        Descriptor(rubricId = "r1", criterionId = criterionId, levelKey = levelKey, text = text)

    /** Every Grundschule grade written for "accents" as "A<grade>"; "execution" only for grade 1. */
    private val grundschuleDescriptors = (1..6).map { descriptor("accents", grundschuleKey(it), "A$it") } +
        descriptor("execution", grundschuleKey(1), "E1")

    private fun storedRubric(
        levelMode: LevelMode = LevelMode.OnePerGrade,
        descriptors: List<Descriptor> = grundschuleDescriptors,
        gradeScaleId: String = grundschule.id,
        isDraft: Boolean = false,
    ) = Rubric(
        id = "r1",
        name = "Oral exam",
        subject = "Spanish",
        gradeScaleId = gradeScaleId,
        levelMode = levelMode,
        criteria = criteria,
        descriptors = descriptors.toPersistentList(),
        isDraft = isDraft,
    )

    // region fromRubric

    @Test
    fun fromRubric_onePerGrade_roundTripsThroughToRubricForSave() {
        val kmkDescriptors = listOf(descriptor("accents", "kmk-15 (1+)", "Top"), descriptor("execution", "kmk-0 (6)", "Low"))
        val rubric = storedRubric(descriptors = kmkDescriptors, gradeScaleId = kmk.id, isDraft = true)

        val draft = RubricDraft.fromRubric(rubric)

        assertEquals(LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade), draft.levels)
        assertEquals(16, draft.activeLevels(kmk).size)
        assertEquals(rubric, draft.toRubricForSave(kmk, isDraft = rubric.isDraft))
    }

    @Test
    fun fromRubric_custom_roundTripsAndKeepsLevelsExplicit() {
        val customLevels = levels(80, 60, 40, 0)
        val rubric = storedRubric(
            levelMode = LevelMode.Custom(customLevels),
            descriptors = listOf(descriptor("accents", "id2", "Good"), descriptor("execution", "id4", "Weak")),
        )

        val draft = RubricDraft.fromRubric(rubric)

        assertEquals(LevelModeChoice.Custom, draft.levels.modeChoice)
        assertEquals(customLevels, draft.levels.customLevels)
        assertNull(draft.levels.suggestedForScaleId)
        assertEquals(listOf("id1", "id2", "id3", "id4"), draft.activeLevels(kmk).map { it.key })
        assertEquals(rubric, draft.toRubricForSave(grundschule, isDraft = false))
    }

    @Test
    fun fromRubric_customEmptyList_staysCustomWithoutSuggestion() {
        val rubric = storedRubric(levelMode = LevelMode.Custom(persistentListOf()), descriptors = emptyList())

        val draft = RubricDraft.fromRubric(rubric)

        assertEquals(LevelsDraft(modeChoice = LevelModeChoice.Custom, customLevels = persistentListOf()), draft.levels)
        assertTrue(draft.activeLevels(kmk).isEmpty())
        assertEquals(rubric, draft.toRubricForSave(grundschule, isDraft = false))
    }

    // endregion

    // region withGradeScaleChange

    @Test
    fun withGradeScaleChange_grundschuleToKmk_copiesByMidpoint() {
        val draft = RubricDraft.fromRubric(storedRubric())

        val change = draft.withGradeScaleChange(kmk, grundschule)

        assertEquals(ScaleChangeOutcome.DescriptorsCopied, change.outcome)
        assertEquals(draft.withGradeScale(kmk, grundschule), change.draft)
        assertEquals(kmk.id, change.draft.rubric.gradeScaleId)
        val accentsByKmkKey = change.draft.toRubricForSave(kmk, isDraft = false).descriptors
            .filter { it.criterionId == "accents" }
            .associate { it.levelKey to it.text }
        val expected = mapOf(
            // 14 (1): midpoint 0.92 equals grade 1's start exactly (exact-boundary case).
            "15 (1+)" to "A1", "14 (1)" to "A1",
            "13 (1-)" to "A2", "12 (2+)" to "A2",
            // 9 (3+): midpoint 0.67 equals grade 3's start exactly (exact-boundary case).
            "11 (2)" to "A3", "10 (2-)" to "A3", "9 (3+)" to "A3",
            "8 (3)" to "A4", "7 (3-)" to "A4", "6 (4+)" to "A4",
            // 1 (5-): midpoint 0.23 equals grade 5's start exactly (exact-boundary case).
            "5 (4)" to "A5", "4 (4-)" to "A5", "3 (5+)" to "A5", "2 (5)" to "A5", "1 (5-)" to "A5",
            "0 (6)" to "A6",
        ).mapKeys { (name, _) -> "kmk-$name" }
        assertEquals(expected, accentsByKmkKey)
    }

    @Test
    fun withGradeScaleChange_back_restoresOriginalTexts() {
        val original = RubricDraft.fromRubric(storedRubric())
        val onKmk = original.withGradeScaleChange(kmk, grundschule).draft

        val back = onKmk.withGradeScaleChange(grundschule, kmk)

        assertEquals(ScaleChangeOutcome.DescriptorsRestored, back.outcome)
        assertEquals(onKmk.withGradeScale(grundschule, kmk), back.draft)
        assertEquals(
            original.toRubricForSave(grundschule, isDraft = false),
            back.draft.toRubricForSave(grundschule, isDraft = false),
        )
    }

    @Test
    fun withGradeScaleChange_noPreviousScale_mapsNothingAndReportsTargetTexts() {
        val withNewKeyText = RubricDraft.fromRubric(
            storedRubric(
                descriptors = listOf(descriptor("accents", grundschuleKey(2), "Old"), descriptor("execution", "kmk-9 (3+)", "Kept")),
                gradeScaleId = "deleted-scale",
            ),
        )
        val change = withNewKeyText.withGradeScaleChange(kmk, previousScale = null)
        assertEquals(ScaleChangeOutcome.DescriptorsRestored, change.outcome)
        assertEquals(withNewKeyText.withGradeScale(kmk, null), change.draft)
        assertEquals(kmk.id, change.draft.rubric.gradeScaleId)
        assertEquals(withNewKeyText.rubric.descriptors, change.draft.rubric.descriptors)

        val onlyOldKeys = RubricDraft.fromRubric(storedRubric(gradeScaleId = "deleted-scale"))
        assertEquals(ScaleChangeOutcome.NoDescriptors, onlyOldKeys.withGradeScaleChange(kmk, previousScale = null).outcome)

        val custom = RubricDraft.fromRubric(storedRubric(levelMode = LevelMode.Custom(levels(80, 0)), gradeScaleId = "deleted-scale"))
        assertEquals(ScaleChangeOutcome.LevelsUnchanged, custom.withGradeScaleChange(kmk, previousScale = null).outcome)
    }

    // endregion
}
