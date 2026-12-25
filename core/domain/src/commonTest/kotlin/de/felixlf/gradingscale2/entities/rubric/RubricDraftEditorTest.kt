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

    /** Before #76 a scale with 3 grades gave these ids. The editor never makes a preset, so they stay what they are. */
    @Test
    fun fromRubric_storedWithTheOlderIdsOfASmallScale_keepsLevelsAndTexts() {
        val small = ShippedScaleFixtures.scaleWithGrades(3)
        val olderLevels = levels(67, 33, 0).mapIndexed { index, level -> level.copy(id = "L${index + 1}") }.toPersistentList()
        val texts = (1..3).map { descriptor("accents", "L$it", "text $it") }
        val rubric = storedRubric(levelMode = LevelMode.Custom(olderLevels), descriptors = texts, gradeScaleId = small.id)

        val draft = RubricDraft.fromRubric(rubric)
        assertEquals(rubric, draft.toRubricForSave(small, isDraft = false))
        val change = draft.withGradeScale(kmk, small)

        assertEquals(ScaleChangeOutcome.LevelsUnchanged, change.outcome)
        assertEquals(rubric.copy(gradeScaleId = kmk.id), change.draft.toRubricForSave(kmk, isDraft = false))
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

    // region withGradeScale

    @Test
    fun withGradeScale_grundschuleToKmk_copiesByMidpoint() {
        val draft = RubricDraft.fromRubric(storedRubric())

        val change = draft.withGradeScale(kmk, grundschule)

        assertEquals(ScaleChangeOutcome.DescriptorsCopied, change.outcome)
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
    fun withGradeScale_back_restoresOriginalTexts() {
        val original = RubricDraft.fromRubric(storedRubric())
        val onKmk = original.withGradeScale(kmk, grundschule).draft

        val back = onKmk.withGradeScale(grundschule, kmk)

        assertEquals(ScaleChangeOutcome.DescriptorsRestored, back.outcome)
        assertEquals(
            original.toRubricForSave(grundschule, isDraft = false),
            back.draft.toRubricForSave(grundschule, isDraft = false),
        )
    }

    /** Deleted before the levels were kept: the texts have no order, so they are gathered in the best grade. */
    @Test
    fun withGradeScale_oldLevelsUnknown_gathersInTheBestLevel() {
        val stored = RubricDraft.fromRubric(
            storedRubric(
                descriptors = listOf(
                    descriptor("execution", "kmk-9 (3+)", "Kept"),
                    descriptor("accents", "kmk-15 (1+)", " "),
                    descriptor("accents", "old-b", "B"),
                    descriptor("accents", "old-c", ""),
                    descriptor("accents", "old-a", "A"),
                    descriptor("execution", "old-a", "Of an older scale"),
                ),
                gradeScaleId = "deleted-scale",
            ),
        )

        val change = stored.withGradeScale(kmk, previousScale = null)

        assertEquals(ScaleChangeOutcome.DescriptorsGathered("15 (1+)"), change.outcome)
        assertEquals(kmk.id, change.draft.rubric.gradeScaleId)
        assertEquals(
            listOf(descriptor("execution", "kmk-9 (3+)", "Kept"), descriptor("accents", "kmk-15 (1+)", "B\n\nA")),
            change.draft.toRubricForSave(kmk, isDraft = false).descriptors,
        )
    }

    @Test
    fun withGradeScale_oldLevelsUnknown_nothingToGather() {
        val empty = RubricDraft.fromRubric(storedRubric(descriptors = emptyList(), gradeScaleId = "deleted-scale"))
        assertEquals(ScaleChangeOutcome.NoDescriptors, empty.withGradeScale(kmk, previousScale = null).outcome)

        val onNewLevels = RubricDraft.fromRubric(
            storedRubric(descriptors = listOf(descriptor("accents", "old-a", "A"), descriptor("accents", "kmk-9 (3+)", "Kept"))),
        )
        val restored = onNewLevels.withGradeScale(kmk, previousScale = null)
        assertEquals(ScaleChangeOutcome.DescriptorsRestored, restored.outcome)
        assertEquals(onNewLevels.rubric.descriptors, restored.draft.rubric.descriptors)

        val custom = RubricDraft.fromRubric(storedRubric(levelMode = LevelMode.Custom(levels(80, 0)), gradeScaleId = "deleted-scale"))
        val customChange = custom.withGradeScale(kmk, previousScale = null)
        assertEquals(ScaleChangeOutcome.LevelsUnchanged, customChange.outcome)
        assertEquals(custom.rubric.descriptors, customChange.draft.rubric.descriptors)
    }

    @Test
    fun withGradeScale_scaleWithoutGrades_gathersNothing() {
        val stored = RubricDraft.fromRubric(storedRubric(gradeScaleId = "deleted-scale"))

        val change = stored.withGradeScale(kmk.copy(grades = persistentListOf()), previousScale = null)

        assertEquals(ScaleChangeOutcome.NoDescriptors, change.outcome)
        assertEquals(stored.rubric.descriptors, change.draft.rubric.descriptors)
    }

    /** The copy that the deletion left behind stands for the scale, and is gone as soon as another one is chosen. */
    @Test
    fun withGradeScale_keptLevelsOfTheDeletedScale_giveTheSameAsTheScale() {
        val live = RubricDraft.fromRubric(storedRubric())
        val deleted = RubricDraft.fromRubric(storedRubric().copy(deletedScaleLevels = Levels.copyOf(grundschule)))

        val change = deleted.withGradeScale(kmk, previousScale = null)

        assertEquals(live.withGradeScale(kmk, grundschule), change)
        assertTrue(change.draft.rubric.deletedScaleLevels.isEmpty())
    }

    // endregion
}
