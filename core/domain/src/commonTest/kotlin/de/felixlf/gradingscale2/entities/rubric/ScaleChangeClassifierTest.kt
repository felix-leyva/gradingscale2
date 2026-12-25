package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.grundschule
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.kmk
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.levels
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.nds
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

class ScaleChangeClassifierTest {

    private val criteria = persistentListOf(
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.5,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.5),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.5),
            ),
        ),
        Criterion(id = "execution", name = "Execution", weight = 0.5),
    )

    private fun descriptor(criterionId: String, levelKey: String, text: String) =
        Descriptor(rubricId = "r1", criterionId = criterionId, levelKey = levelKey, text = text)

    private fun draft(
        descriptors: List<Descriptor>,
        levelMode: LevelMode = LevelMode.OnePerGrade,
        gradeScaleId: String = grundschule.id,
    ) = RubricDraft.fromRubric(
        Rubric(
            id = "r1",
            name = "Oral exam",
            gradeScaleId = gradeScaleId,
            levelMode = levelMode,
            criteria = criteria,
            descriptors = descriptors.toPersistentList(),
        ),
    )

    private fun outcomeOf(draft: RubricDraft, gradeScale: GradeScale, previousScale: GradeScale?): ScaleChangeOutcome =
        draft.withGradeScale(gradeScale, previousScale).outcome

    @Test
    fun classify_customLevels_levelsUnchanged() {
        val custom = draft(listOf(descriptor("accents", "id1", "Top")), levelMode = LevelMode.Custom(levels(80, 40, 0)))

        assertEquals(ScaleChangeOutcome.LevelsUnchanged, outcomeOf(custom, kmk, grundschule))
        assertEquals(ScaleChangeOutcome.LevelsUnchanged, outcomeOf(custom, kmk, previousScale = null))
    }

    @Test
    fun classify_sameKeys_levelsUnchanged() {
        val onePerGrade = draft(listOf(descriptor("accents", "grundschule-1", "Top")))

        assertEquals(ScaleChangeOutcome.LevelsUnchanged, outcomeOf(onePerGrade, grundschule, grundschule))
    }

    @Test
    fun classify_noOrOnlyBlankDescriptors_noDescriptors() {
        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOf(draft(emptyList()), kmk, grundschule))
        val blanks = draft(listOf(descriptor("accents", "grundschule-1", " "), descriptor("execution", "kmk-14 (1)", "")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOf(blanks, kmk, grundschule))
    }

    @Test
    fun classify_writtenTextOnTargetKeys_restoredOnlyIfNonBlankLeafTextExists() {
        val restored = draft(
            listOf(
                descriptor("execution", "nds-1", ""),
                descriptor("execution", "nds-2", "Restored"),
                descriptor("execution", "grundschule-1", "Original"),
            ),
        )
        assertEquals(ScaleChangeOutcome.DescriptorsRestored, outcomeOf(restored, nds, grundschule))

        val onlyBlankOnTarget = draft(listOf(descriptor("execution", "nds-2", " ")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOf(onlyBlankOnTarget, nds, grundschule))
    }

    @Test
    fun classify_restoredPlusCopied_countsAsRestored() {
        val mixed = draft(
            listOf(
                descriptor("execution", "nds-1", "Execution restored"),
                descriptor("accents", "grundschule-1", "Accents copied"),
            ),
        )

        assertEquals(ScaleChangeOutcome.DescriptorsRestored, outcomeOf(mixed, nds, grundschule))
    }

    @Test
    fun classify_nonLeafDescriptorOnTargetKey_doesNotCountAsRestored() {
        val nonLeafOnly = draft(listOf(descriptor("grammar", "nds-1", "Stale main text")))

        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOf(nonLeafOnly, nds, previousScale = null))
        // Same with a source scale: nothing to copy, and the main criterion's text on a target key is not a leaf text.
        val nonLeafOnTarget = draft(listOf(descriptor("grammar", "nds-1", "Stale main text"), descriptor("execution", "grundschule-1", "")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOf(nonLeafOnTarget, nds, grundschule))
    }

    @Test
    fun classify_noPreviousScale_onePerGrade_restoredOrGathered() {
        val withTarget = draft(listOf(descriptor("accents", "grundschule-1", "Old key"), descriptor("accents", "kmk-0 (6)", "New key")))
        assertEquals(ScaleChangeOutcome.DescriptorsRestored, outcomeOf(withTarget, kmk, previousScale = null))

        val oldKeysOnly = draft(listOf(descriptor("accents", "grundschule-1", "Old key")))
        assertEquals(ScaleChangeOutcome.DescriptorsGathered("15 (1+)"), outcomeOf(oldKeysOnly, kmk, previousScale = null))
        val oneOfEach = draft(listOf(descriptor("execution", "kmk-0 (6)", "New key"), descriptor("accents", "grundschule-1", "Old key")))
        assertEquals(ScaleChangeOutcome.DescriptorsGathered("15 (1+)"), outcomeOf(oneOfEach, kmk, previousScale = null))

        val nothingWritten =
            draft(listOf(descriptor("accents", "grundschule-1", " "), descriptor("grammar", "grundschule-1", "Not a leaf")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOf(nothingWritten, kmk, previousScale = null))
    }

    /** KMK's 15 and 14 both lie in grade 1 of Niedersachsen, 13 to 11 in grade 2. */
    @Test
    fun classify_joinedWinsOverCopiedAndCountsEveryLeaf() {
        val accents = listOf("15 (1+)", "14 (1)", "13 (1-)", "12 (2+)", "11 (2)").map { descriptor("accents", "kmk-$it", "accents $it") }
        val execution = listOf("15 (1+)", "14 (1)").map { descriptor("execution", "kmk-$it", "execution $it") }
        val restored = descriptor("conjugation", "nds-3", "Restored")
        val copied = descriptor("execution", "kmk-0 (6)", "Copied")

        assertEquals(
            ScaleChangeOutcome.DescriptorsJoined(3),
            outcomeOf(draft(accents, gradeScaleId = kmk.id), nds, kmk),
        )
        assertEquals(
            ScaleChangeOutcome.DescriptorsJoined(4),
            outcomeOf(draft(accents + execution + copied, gradeScaleId = kmk.id), nds, kmk),
        )
        assertEquals(
            ScaleChangeOutcome.DescriptorsRestored,
            outcomeOf(draft(accents + execution + restored, gradeScaleId = kmk.id), nds, kmk),
            "only there a text goes out of sight",
        )
        assertEquals(
            ScaleChangeOutcome.DescriptorsJoined(3),
            outcomeOf(draft(accents + descriptor("conjugation", "nds-3", ""), gradeScaleId = kmk.id), nds, kmk),
            "a cleared text is not back",
        )
    }

    @Test
    fun classify_identicalTexts_areCopied() {
        val same =
            draft(listOf(descriptor("accents", "kmk-15 (1+)", "Top"), descriptor("accents", "kmk-14 (1)", "Top")), gradeScaleId = kmk.id)

        assertEquals(ScaleChangeOutcome.DescriptorsCopied, outcomeOf(same, nds, kmk))
    }

    @Test
    fun classify_nonLeafTexts_doNotCount() {
        val grammar = listOf("15 (1+)", "14 (1)").map { descriptor("grammar", "kmk-$it", "grammar $it") }

        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOf(draft(grammar, gradeScaleId = kmk.id), nds, kmk))
        val withLeaf = draft(grammar + descriptor("execution", "kmk-15 (1+)", "Top"), gradeScaleId = kmk.id)
        assertEquals(ScaleChangeOutcome.DescriptorsCopied, outcomeOf(withLeaf, nds, kmk))
    }

    private fun outcomeOfLevels(old: PersistentList<CustomLevel>, new: PersistentList<CustomLevel>, vararg texts: Descriptor) =
        draft(texts.toList(), levelMode = LevelMode.Custom(old))
            .withLevels(LevelsDraft(modeChoice = LevelModeChoice.Custom, customLevels = new), grundschule)

    @Test
    fun classify_addRemoveRenameALevel_isNotSaidToBeBack() {
        val four = levels(80, 60, 40, 0)
        val texts = (1..4).map { descriptor("execution", "id$it", "text $it") }.toTypedArray()
        val renamed = four.replacingAt(0, four[0].copy(name = "Top"))
        val added = four.addingAt(1, CustomLevel("new", "New", 0.7))

        assertEquals(ScaleChangeOutcome.LevelsUnchanged, outcomeOfLevels(four, renamed, *texts).outcome)
        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOfLevels(four, added, *texts).outcome)
        assertEquals(ScaleChangeOutcome.NoDescriptors, outcomeOfLevels(four, four.removingAt(1), *texts).outcome)
    }

    @Test
    fun classify_removedLevelComesBack_isRestored() {
        val four = levels(80, 60, 40, 0)
        val texts = (1..4).map { descriptor("execution", "id$it", "text $it") }.toTypedArray()
        val without2 = outcomeOfLevels(four, four.removingAt(1), *texts).draft

        val back = without2.withLevels(without2.levels.copy(customLevels = four), grundschule)

        assertEquals(ScaleChangeOutcome.DescriptorsRestored, back.outcome)
        assertEquals(texts.toList(), back.draft.rubric.descriptors)
    }
}
