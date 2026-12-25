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

        val (mapped, outcome) = draft.withLevels(presetFour, grundschule)

        assertEquals(presetFour, mapped.levels)
        val customTexts = mapped.rubric.descriptors.filter { it.levelKey.startsWith("L") }.map { it.levelKey to it.text }
        assertEquals(
            listOf("L1" to "grade 1\n\ngrade 2", "L2" to "grade 3\n\ngrade 4", "L3" to "grade 5", "L4" to "grade 6"),
            customTexts,
        )
        assertEquals(ScaleChangeOutcome.DescriptorsJoined(2), outcome)
        // The originals (and the unmapped distractor) stay so switching back restores them.
        assertEquals(listOf(stale) + texts, mapped.rubric.descriptors.take(7))
        assertEquals(11, mapped.rubric.descriptors.size)
    }

    @Test
    fun withLevels_switchBackToOnePerGrade_restoresOriginalTextsExactly() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, if (index == 2) "" else "g$index") }
        val draft = draftWith(descriptors = texts)

        val roundTrip = draft
            .withLevels(presetFour, grundschule).draft
            .withLevels(presetFour.copy(modeChoice = LevelModeChoice.OnePerGrade), grundschule).draft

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

        val updated = draft.withLevels(renamed, grundschule).draft

        assertSame(draft.rubric.descriptors, updated.rubric.descriptors)
        assertEquals(renamed, updated.levels)
    }

    @Test
    fun withLevels_fromUnmaterialisedLevels_mapsNothing() {
        val unmaterialised = LevelsDraft(modeChoice = LevelModeChoice.Custom)
        val draft = draftWith(levels = unmaterialised, descriptors = listOf(descriptor("execution", "grundschule-2", "two")))

        val updated = draft.withLevels(presetFour, grundschule).draft

        assertEquals(draft.rubric.descriptors, updated.rubric.descriptors)
    }

    /** The scale was switched while the new one had no levels, so the texts still sit on the previous scale's grades. */
    @Test
    fun withLevels_previousScale_mapsFromItsLevels() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "grade ${index + 1}") }
        val suggested = LevelsDraft().withSuggestion(kmk, labelName)
        val switched = draftWith(descriptors = texts).withGradeScale(kmk, previousScale = grundschule)
        assertEquals(ScaleChangeOutcome.NoDescriptors, switched.outcome, "nothing happened to them yet")

        val (mapped, outcome) = switched.draft.withLevels(suggested, kmk, previousScale = grundschule)

        val customTexts = mapped.rubric.descriptors.filter { it.levelKey.startsWith("L") }.map { it.levelKey to it.text }
        assertEquals(
            listOf("L1" to "grade 1\n\ngrade 2", "L2" to "grade 3", "L3" to "grade 4\n\ngrade 5", "L4" to "grade 6"),
            customTexts,
        )
        assertEquals(ScaleChangeOutcome.DescriptorsJoined(2), outcome)
        assertEquals(texts, switched.draft.withLevels(suggested, kmk).draft.rubric.descriptors)
    }

    /** All custom levels removed, one per grade written, custom levels chosen again (still none), then a preset. */
    @Test
    fun withLevels_presetAfterAnEmptyList_mapsFromTheGrades() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "grade ${index + 1}") }
        val onGrades = draftWith(descriptors = texts, levels = LevelsDraft.StartEmpty.copy(modeChoice = LevelModeChoice.OnePerGrade))

        val empty = onGrades.withLevels(LevelsDraft.StartEmpty, grundschule)
        assertEquals(ScaleChangeOutcome.NoDescriptors, empty.outcome)
        assertEquals(texts, empty.draft.rubric.descriptors)

        val preset = empty.draft.withLevels(presetFour, grundschule)
        assertEquals(onGrades.withLevels(presetFour, grundschule), preset, "as if there had been no empty list")
        assertEquals(ScaleChangeOutcome.DescriptorsJoined(2), preset.outcome)

        val back = empty.draft.withLevels(onGrades.levels, grundschule)
        assertEquals(ScaleChangeOutcome.DescriptorsRestored, back.outcome, "without a preset the texts of the grades are back")
        assertEquals(onGrades, back.draft)
    }

    // endregion

    // region withGradeScale

    @Test
    fun withGradeScale_grundschuleToNds_mapsGradeNToGradeN() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "text ${index + 1}") }
        val draft = draftWith(descriptors = texts)

        val switched = draft.withGradeScale(nds, previousScale = grundschule).draft

        assertEquals(nds.id, switched.rubric.gradeScaleId)
        val ndsTexts = ndsKeys.map { key -> switched.rubric.descriptors.first { it.levelKey == key }.text }
        assertEquals((1..6).map { "text $it" }, ndsTexts)
    }

    @Test
    fun withGradeScale_firstPick_onlySetsTheId() {
        listOf(nds, kmk).forEach { scale ->
            val draft = draftWith()

            val (switched, outcome) = draft.withGradeScale(scale, previousScale = null)

            assertEquals(draft.copy(rubric = draft.rubric.copy(gradeScaleId = scale.id)), switched)
            val expected = if (scale == nds) ScaleChangeOutcome.NoDescriptors else ScaleChangeOutcome.LevelsUnchanged
            assertEquals(expected, outcome)
        }
    }

    /** The wizard could not keep its scale, and it was deleted: the order of the old grades is unknown. */
    @Test
    fun withGradeScale_withoutPreviousScale_gathersTheTexts() {
        val texts = listOf(descriptor("execution", "grundschule-1", "one"), descriptor("execution", "grundschule-4", "four"))
        val draft = draftWith(descriptors = texts)

        val (switched, outcome) = draft.withGradeScale(nds, previousScale = null)

        assertEquals("nds", switched.rubric.gradeScaleId)
        assertEquals(texts + descriptor("execution", "nds-1", "one\n\nfour"), switched.rubric.descriptors)
        assertEquals(draft.levels, switched.levels)
        assertEquals(ScaleChangeOutcome.DescriptorsGathered("1"), outcome)
    }

    @Test
    fun withGradeScale_customMode_keepsKeysAndDescriptors() {
        val edited = presetFour.copy(suggestedForScaleId = null)
        val draft = draftWith(levels = edited, descriptors = listOf(descriptor("execution", "L1", "top")))

        val switched = draft.withGradeScale(nds, previousScale = grundschule).draft

        assertSame(draft.rubric.descriptors, switched.rubric.descriptors)
        assertEquals("nds", switched.rubric.gradeScaleId)
    }

    @Test
    fun withGradeScale_switchBack_restoresOriginalsIncludingBlankEntries() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, if (index == 4) "" else "t$index") }
        val draft = draftWith(descriptors = texts)

        val back = draft.withGradeScale(nds, grundschule).draft.withGradeScale(grundschule, nds).draft

        val grundschuleTexts = gradeKeys.map { key -> back.rubric.descriptors.first { it.levelKey == key }.text }
        assertEquals(texts.map { it.text }, grundschuleTexts)
        assertEquals(texts, back.rubric.descriptors.filter { it.levelKey in gradeKeys })
    }

    /** Look at another scale, go back, write more, look again: the new text must be there. */
    @Test
    fun withGradeScale_untouchedCopies_followTheCurrentTexts() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "t${index + 1}") }
        val back = draftWith(descriptors = texts).withGradeScale(nds, grundschule).draft.withGradeScale(grundschule, nds).draft
        assertEquals(texts, back.rubric.descriptors)

        val again = back.withDescriptorEdit(DescriptorEdit("execution", "grundschule-2", "new")).withGradeScale(nds, grundschule).draft

        assertEquals("new", again.rubric.descriptors.single { it.levelKey == "nds-2" }.text)
    }

    @Test
    fun withGradeScale_editedCopies_areKept() {
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "t${index + 1}") } +
            descriptor("range", "grundschule-1", "range")
        listOf("edited", "").forEach { edit ->
            val onNds = draftWith(descriptors = texts).withGradeScale(nds, grundschule).draft
                .withDescriptorEdit(DescriptorEdit("execution", "nds-3", edit))
            val again = onNds.withGradeScale(grundschule, nds).draft
                .withDescriptorEdit(DescriptorEdit("execution", "grundschule-2", "new"))
                .withDescriptorEdit(DescriptorEdit("range", "grundschule-1", "new range"))
                .withGradeScale(nds, grundschule).draft

            val byCell = again.rubric.descriptors.associate { DescriptorCell(it.criterionId, it.levelKey) to it.text }
            assertEquals(listOf("t1", "t2", edit, "t4", "t5", "t6"), ndsKeys.map { byCell[DescriptorCell("execution", it)] })
            assertEquals("new range", byCell[DescriptorCell("range", "nds-1")], "another criterion that nobody edited")
        }
    }

    /** Typed and deleted on A, written on B, back to A: the criterion must not be empty there. */
    @Test
    fun withGradeScale_cellTypedAndCleared_getsTheTextsOfTheOtherScale() {
        val cleared = draftWith()
            .withDescriptorEdit(DescriptorEdit("execution", "grundschule-1", "typed"))
            .withDescriptorEdit(DescriptorEdit("execution", "grundschule-1", ""))
        val onNds = cleared.withGradeScale(nds, grundschule).draft.withDescriptorEdit(DescriptorEdit("execution", "nds-1", "Top"))

        val back = onNds.withGradeScale(grundschule, nds)

        assertEquals(ScaleChangeOutcome.DescriptorsCopied, back.outcome)
        val saved = back.draft.toRubricForSave(grundschule, isDraft = false)
        assertEquals(listOf(descriptor("execution", "grundschule-1", "Top")), saved.descriptors)
    }

    /** From 4 levels to the 1, 2 or 3 that a small scale allows, and back. */
    @Test
    fun withLevels_suggestionOfAScaleWithFewGrades_losesNothing() {
        val custom = LevelsDraft(modeChoice = LevelModeChoice.Custom)
        val texts = (1..4).map { descriptor("execution", "L$it", "text $it") }
        val start = draftWith(levels = custom.withSuggestion(kmk, labelName), descriptors = texts)
        listOf(1, 2, 3).forEach { gradeCount ->
            val small = ShippedScaleFixtures.scaleWithGrades(gradeCount)
            val picked = start.withGradeScale(small, previousScale = kmk).draft

            val change = picked.withLevels(picked.levels.withSuggestion(small, labelName), small, previousScale = kmk)

            assertEquals(ScaleChangeOutcome.DescriptorsJoined(4 - gradeCount), change.outcome, "$gradeCount grades")
            val saved = change.draft.toRubricForSave(small, isDraft = false).descriptors
            assertEquals(gradeCount, saved.size)
            assertEquals(texts.map { it.text }, saved.flatMap { it.text.split("\n\n") }, "$gradeCount grades")

            val pickedBack = change.draft.withGradeScale(kmk, previousScale = small).draft
            val back = pickedBack.withLevels(pickedBack.levels.withSuggestion(kmk, labelName), kmk, previousScale = small)
            assertEquals(ScaleChangeOutcome.DescriptorsRestored, back.outcome)
            assertEquals(texts, back.draft.toRubricForSave(kmk, isDraft = false).descriptors)
        }
    }

    /** Known limit: the copies on Niedersachsen were left for KMK, where nothing compared them. */
    @Test
    fun withGradeScale_untouchedCopiesLeftForAThirdScale_areNotRenewed() {
        val onePerGrade = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade)
        val texts = gradeKeys.mapIndexed { index, key -> descriptor("execution", key, "t${index + 1}") }
        val again = draftWith(descriptors = texts, levels = onePerGrade)
            .withGradeScale(nds, grundschule).draft
            .withGradeScale(kmk, nds).draft
            .withGradeScale(grundschule, kmk).draft
            .withDescriptorEdit(DescriptorEdit("execution", "grundschule-2", "new"))
            .withGradeScale(nds, grundschule).draft

        assertEquals("t2", again.rubric.descriptors.single { it.levelKey == "nds-2" }.text)
    }

    /** Most levels stay, so their entries are the texts on the screen and no copies. */
    @Test
    fun withLevels_addedOrRemovedLevel_removesNothing() {
        val edited = presetFour.copy(suggestedForScaleId = null)
        val texts = (1..4).map { descriptor("execution", "L$it", "text $it") }
        val levels = edited.customLevels!!
        val added = levels.addingAt(1, levels[0].copy(id = "new", startPercent = 0.85))
        listOf(added, levels.removingAt(2)).forEach { changed ->
            val updated = draftWith(levels = edited, descriptors = texts).withLevels(edited.copy(customLevels = changed), grundschule)

            assertEquals(texts, updated.draft.rubric.descriptors)
        }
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
    fun toRubricForSave_scaleExists_dropsTheCopyOfADeletedOne() {
        val draft = draftWith().let { it.copy(rubric = it.rubric.copy(deletedScaleLevels = Levels.copyOf(nds))) }

        assertTrue(draft.toRubricForSave(grundschule, isDraft = false).deletedScaleLevels.isEmpty())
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
