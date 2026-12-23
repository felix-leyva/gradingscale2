package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.grundschule
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.kmk
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.levels
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.nds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RubricDraftTest {

    private val labelName: (LevelPresetLabel) -> String = { it.name }

    private val oralExam = persistentListOf(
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
        Criterion(id = "execution", name = "Execution", weight = 0.3),
    )

    private val gradeKeys = (1..6).map { "grundschule-$it" }
    private val ndsKeys = (1..6).map { "nds-$it" }

    private fun descriptor(criterionId: String, levelKey: String, text: String) = Descriptor(
        rubricId = "",
        criterionId = criterionId,
        levelKey = levelKey,
        text = text,
    )

    private fun draftWith(
        descriptors: List<Descriptor> = emptyList(),
        levels: LevelsDraft = LevelsDraft(),
        criteria: List<Criterion> = oralExam,
    ) = RubricDraft(
        rubric = RubricDraft.Empty.rubric.copy(
            gradeScaleId = grundschule.id,
            criteria = criteria.toPersistentList(),
            descriptors = descriptors.toPersistentList(),
        ),
        levels = levels,
    )

    private val presetFour = LevelsDraft(modeChoice = LevelModeChoice.Custom).withSuggestion(grundschule, labelName)

    // region activeLevels

    @Test
    fun activeLevels_onePerGrade_areGradeUuidsBestFirst() {
        assertEquals(gradeKeys, draftWith().activeLevels(grundschule).map { it.key })
    }

    @Test
    fun activeLevels_materialisedCustom_areCustomIds() {
        assertEquals(listOf("L1", "L2", "L3", "L4"), draftWith(levels = presetFour).activeLevels(grundschule).map { it.key })
    }

    @Test
    fun activeLevels_unmaterialisedOrForeignSuggestion_isEmpty() {
        assertTrue(draftWith(levels = LevelsDraft(modeChoice = LevelModeChoice.Custom)).activeLevels(grundschule).isEmpty())
        val forKmk = LevelsDraft(modeChoice = LevelModeChoice.Custom).withSuggestion(kmk, labelName)
        assertTrue(draftWith(levels = forKmk).activeLevels(grundschule).isEmpty())
        assertEquals(4, draftWith(levels = forKmk).activeLevels(kmk).size)
    }

    // endregion

    // region withLevels

    @Test
    fun withLevels_gradeToPresetFour_mapsByMidpoint() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "grade ${index + 1}") }
        val stale = descriptor("execution", "stale-key", "stale")
        val draft = draftWith(descriptors = listOf(stale) + texts)

        val mapped = draft.withLevels(presetFour, grundschule)

        assertEquals(presetFour, mapped.levels)
        val customTexts = mapped.rubric.descriptors.filter { it.levelKey.startsWith("L") }.map { it.levelKey to it.text }
        assertEquals(listOf("L1" to "grade 2", "L2" to "grade 4", "L3" to "grade 5", "L4" to "grade 6"), customTexts)
        // The originals (and the unmapped distractor) stay so switching back restores them.
        assertEquals(listOf(stale) + texts, mapped.rubric.descriptors.take(7))
        assertEquals(11, mapped.rubric.descriptors.size)
    }

    @Test
    fun withLevels_switchBackToOnePerGrade_restoresOriginalTextsExactly() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, if (index == 2) "" else "g$index") }
        val draft = draftWith(descriptors = texts)

        val roundTrip = draft
            .withLevels(presetFour, grundschule)
            .withLevels(presetFour.copy(modeChoice = LevelModeChoice.OnePerGrade), grundschule)

        val resolved = roundTrip.activeLevels(grundschule).map { level ->
            roundTrip.rubric.descriptors.first { it.criterionId == "execution" && it.levelKey == level.key }.text
        }
        assertEquals(texts.map { it.text }, resolved)
    }

    @Test
    fun withLevels_sameKeys_keepsDescriptorsUnchanged() {
        val draft = draftWith(levels = presetFour, descriptors = listOf(descriptor("execution", "L1", "top")))
        val renamed = presetFour.copy(
            customLevels = presetFour.customLevels!!.set(0, presetFour.customLevels!![0].copy(name = "Top", startPercent = 0.85)),
            suggestedForScaleId = null,
        )

        val updated = draft.withLevels(renamed, grundschule)

        assertSame(draft.rubric.descriptors, updated.rubric.descriptors)
        assertEquals(renamed, updated.levels)
    }

    @Test
    fun withLevels_fromUnmaterialisedLevels_mapsNothing() {
        val unmaterialised = LevelsDraft(modeChoice = LevelModeChoice.Custom)
        val draft = draftWith(levels = unmaterialised, descriptors = listOf(descriptor("execution", "grundschule-2", "two")))

        val updated = draft.withLevels(presetFour, grundschule)

        assertEquals(draft.rubric.descriptors, updated.rubric.descriptors)
    }

    /** The scale was switched while the new one had no levels, so the texts still sit on the previous scale's grades. */
    @Test
    fun withLevels_previousScale_mapsFromItsLevels() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "grade ${index + 1}") }
        val suggested = presetFour.copy(suggestedForScaleId = nds.id)
        val switched = draftWith(descriptors = texts).withGradeScale(nds, previousScale = null)

        val mapped = switched.withLevels(suggested, nds, previousScale = grundschule)

        val customTexts = mapped.rubric.descriptors.filter { it.levelKey.startsWith("L") }.map { it.levelKey to it.text }
        assertEquals(listOf("L1" to "grade 2", "L2" to "grade 4", "L3" to "grade 5", "L4" to "grade 6"), customTexts)
        assertEquals(texts, switched.withLevels(suggested, nds).rubric.descriptors)
    }

    // endregion

    // region withGradeScale

    @Test
    fun withGradeScale_grundschuleToNds_mapsGradeNToGradeN() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "text ${index + 1}") }
        val draft = draftWith(descriptors = texts)

        val switched = draft.withGradeScale(nds, previousScale = grundschule)

        assertEquals(nds.id, switched.rubric.gradeScaleId)
        val ndsTexts = ndsKeys.map { key -> switched.rubric.descriptors.first { it.levelKey == key }.text }
        assertEquals((1..6).map { "text $it" }, ndsTexts)
    }

    @Test
    fun withGradeScale_withoutPreviousScale_onlySetsTheId() {
        val draft = draftWith(descriptors = listOf(descriptor("execution", "grundschule-1", "one")))

        val switched = draft.withGradeScale(nds, previousScale = null)

        assertEquals("nds", switched.rubric.gradeScaleId)
        assertEquals(draft.rubric.descriptors, switched.rubric.descriptors)
        assertEquals(draft.levels, switched.levels)
    }

    @Test
    fun withGradeScale_customMode_keepsKeysAndDescriptors() {
        val edited = presetFour.copy(suggestedForScaleId = null)
        val draft = draftWith(levels = edited, descriptors = listOf(descriptor("execution", "L1", "top")))

        val switched = draft.withGradeScale(nds, previousScale = grundschule)

        assertSame(draft.rubric.descriptors, switched.rubric.descriptors)
        assertEquals("nds", switched.rubric.gradeScaleId)
    }

    @Test
    fun withGradeScale_switchBack_restoresOriginalsIncludingBlankEntries() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, if (index == 4) "" else "t$index") }
        val draft = draftWith(descriptors = texts)

        val back = draft.withGradeScale(nds, grundschule).withGradeScale(grundschule, nds)

        val grundschuleTexts = gradeKeys.map { key -> back.rubric.descriptors.first { it.levelKey == key }.text }
        assertEquals(texts.map { it.text }, grundschuleTexts)
        assertEquals(texts, back.rubric.descriptors.filter { it.levelKey in gradeKeys })
    }

    // endregion

    // region withDescriptorEdit / withBasics / withCriteria

    @Test
    fun withDescriptorEdit_collapsesDuplicateCellsAtFirstIndex() {
        val draft = draftWith(
            descriptors = listOf(
                descriptor("range", "grundschule-1", "first"),
                descriptor("execution", "grundschule-1", "other"),
                descriptor("range", "grundschule-1", "duplicate"),
            ),
        )

        val edited = draft.withDescriptorEdit(DescriptorEdit("range", "grundschule-1", "new"))

        assertEquals(
            listOf(descriptor("range", "grundschule-1", "new"), descriptor("execution", "grundschule-1", "other")),
            edited.rubric.descriptors,
        )
    }

    @Test
    fun withDescriptorEdit_nonLeaf_isAProgrammerError() {
        assertFailsWith<IllegalArgumentException> {
            draftWith().withDescriptorEdit(DescriptorEdit("grammar", "grundschule-1", "x"))
        }
    }

    @Test
    fun withBasics_blankSubjectIsNull_nameVerbatim() {
        val draft = draftWith()
        assertNull(draft.withBasics(name = "Oral exam", subject = "").rubric.subject)
        assertNull(draft.withBasics(name = "Oral exam", subject = "   ").rubric.subject)
        assertEquals("Spanish", draft.withBasics(name = "Oral exam", subject = "Spanish").rubric.subject)
        assertEquals("  ", draft.withBasics(name = "  ", subject = "").rubric.name)
        assertEquals("", draft.withBasics(name = "", subject = "").rubric.name)
    }

    @Test
    fun withCriteria_replacesTheTree() {
        val single = persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0))
        assertEquals(single, draftWith().withCriteria(single).rubric.criteria)
    }

    // endregion

    // region emptyDescriptorCells

    @Test
    fun emptyDescriptorCells_oralExamWith34Of36_returnsStructureGradeFiveAndSix() {
        val leaves = listOf("range", "word-choice", "accents", "conjugation", "structure", "execution")
        val written = leaves.flatMap { leaf ->
            gradeKeys.filterNot { leaf == "structure" && (it == "grundschule-5" || it == "grundschule-6") }
                .map { key -> descriptor(leaf, key, "$leaf $key") }
        }
        val whitespace = descriptor("structure", "grundschule-6", "   ")

        val cells = draftWith(descriptors = written.shuffled(kotlin.random.Random(7)) + whitespace).emptyDescriptorCells(grundschule)

        assertEquals(
            listOf(DescriptorCell("structure", "grundschule-5"), DescriptorCell("structure", "grundschule-6")),
            cells,
        )
        assertEquals(listOf("structure", "structure"), cells.map { it.criterionId })
        assertEquals(listOf("grundschule-5", "grundschule-6"), cells.map { it.levelKey })
    }

    @Test
    fun emptyDescriptorCells_ignoresNonLeafAndStaleKeys_keepsRubricOrder() {
        val distractors = listOf(descriptor("grammar", "grundschule-1", "main"), descriptor("execution", "stale", "stale"))
        val criteria = persistentListOf(
            Criterion(id = "grammar", name = "Grammar", weight = 0.5, subCriteria = persistentListOf(Criterion("accents", "A", 1.0))),
            Criterion(id = "execution", name = "Execution", weight = 0.5),
        )
        val written = gradeKeys.drop(1).map { descriptor("accents", it, "x") } + gradeKeys.map { descriptor("execution", it, "y") }

        val cells = draftWith(criteria = criteria, descriptors = distractors + written).emptyDescriptorCells(grundschule)

        assertEquals(listOf(DescriptorCell("accents", "grundschule-1")), cells)
    }

    @Test
    fun emptyDescriptorCells_allEmpty_isCriterionMajor() {
        val criteria = persistentListOf(Criterion("a", "A", 0.5), Criterion("b", "B", 0.5))

        val cells = draftWith(criteria = criteria, levels = presetFour).emptyDescriptorCells(grundschule)

        assertEquals(
            listOf("a", "b").flatMap { id -> listOf("L1", "L2", "L3", "L4").map { DescriptorCell(id, it) } },
            cells,
        )
    }

    @Test
    fun emptyDescriptorCells_noCriteriaOrUnmaterialised_isEmpty() {
        assertTrue(draftWith(criteria = emptyList()).emptyDescriptorCells(grundschule).isEmpty())
        val unmaterialised = draftWith(levels = LevelsDraft(modeChoice = LevelModeChoice.Custom))
        assertTrue(unmaterialised.emptyDescriptorCells(grundschule).isEmpty())
    }

    // endregion

    // region isUntouched

    @Test
    fun isUntouched_emptyAndUntouchedSuggestion_areTrue() {
        assertTrue(RubricDraft.Empty.isUntouched)
        val withKmkSuggestion = RubricDraft.Empty.copy(levels = LevelsDraft().withSuggestion(kmk, labelName))
        assertTrue(withKmkSuggestion.isUntouched)
        assertTrue(RubricDraft.Empty.withBasics(name = "", subject = "").isUntouched)
    }

    @Test
    fun isUntouched_anySingleEntry_isFalse() {
        val empty = RubricDraft.Empty
        val rubric = empty.rubric
        listOf(
            empty.copy(rubric = rubric.copy(name = "x")),
            empty.copy(rubric = rubric.copy(name = " ")),
            empty.copy(rubric = rubric.copy(subject = "s")),
            empty.copy(rubric = rubric.copy(gradeScaleId = "g")),
            empty.copy(rubric = rubric.copy(criteria = persistentListOf(Criterion("c", "", 1.0)))),
            empty.copy(rubric = rubric.copy(descriptors = persistentListOf(descriptor("c", "k", "")))),
            empty.copy(levels = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade)),
            empty.copy(levels = LevelsDraft(modeChoice = LevelModeChoice.Custom)),
            empty.copy(levels = LevelsDraft(customLevels = levels(70, 0))),
        ).forEachIndexed { index, draft -> assertFalse(draft.isUntouched, "case $index") }
    }

    // endregion

    // region toRubricForSave

    @Test
    fun toRubricForSave_preservesEveryOtherField() {
        val kept = listOf(descriptor("execution", "grundschule-1", "a"), descriptor("range", "grundschule-6", ""))
        val draft = draftWith(descriptors = kept)
            .withBasics(name = "Oral exam", subject = "Spanish")
            .copy(levels = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade))
        val withOtherScaleId = draft.copy(rubric = draft.rubric.copy(gradeScaleId = "old", isDraft = true))

        val saved = withOtherScaleId.toRubricForSave(grundschule, isDraft = false)

        assertEquals(
            Rubric(
                id = "",
                name = "Oral exam",
                subject = "Spanish",
                gradeScaleId = "grundschule",
                levelMode = LevelMode.OnePerGrade,
                criteria = oralExam,
                descriptors = kept.toPersistentList(),
                isDraft = false,
            ),
            saved,
        )
    }

    @Test
    fun toRubricForSave_prunesStaleAndNonLeafDistractors() {
        val kept = listOf(descriptor("execution", "grundschule-1", "a"), descriptor("range", "grundschule-6", ""))
        val draft =
            draftWith(descriptors = listOf(descriptor("grammar", "grundschule-1", "main"), descriptor("execution", "L1", "x")) + kept)

        val saved = draft.toRubricForSave(grundschule, isDraft = true)

        assertEquals(kept, saved.descriptors)
        assertTrue(saved.isDraft)
        assertEquals(LevelMode.OnePerGrade, saved.levelMode)
        assertEquals("grundschule", saved.gradeScaleId)
    }

    @Test
    fun toRubricForSave_materialisedCustom_storesCustomLevels() {
        val draft =
            draftWith(
                levels = presetFour,
                descriptors = listOf(descriptor("execution", "grundschule-1", "g"), descriptor("execution", "L2", "l")),
            )

        val saved = draft.toRubricForSave(grundschule, isDraft = false)

        assertEquals(LevelMode.Custom(presetFour.customLevels!!), saved.levelMode)
        assertEquals(listOf(descriptor("execution", "L2", "l")), saved.descriptors)
        assertFalse(saved.isDraft)
    }

    @Test
    fun toRubricForSave_unmaterialisedCustom_keepsCurrentMode() {
        val custom = LevelMode.Custom(levels(60, 0))
        val draft = draftWith(levels = LevelsDraft(modeChoice = LevelModeChoice.Custom)).let {
            it.copy(rubric = it.rubric.copy(levelMode = custom, descriptors = persistentListOf(descriptor("execution", "id1", "x"))))
        }

        val saved = draft.toRubricForSave(grundschule, isDraft = true)

        assertEquals(custom, saved.levelMode)
        assertEquals(listOf(descriptor("execution", "id1", "x")), saved.descriptors)
    }

    // endregion
}
