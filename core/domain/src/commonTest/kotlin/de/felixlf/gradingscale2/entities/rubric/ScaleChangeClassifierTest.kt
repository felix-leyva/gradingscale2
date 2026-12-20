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

    @Test
    fun classify_customLevels_levelsUnchanged() {
        val custom = draft(listOf(descriptor("accents", "id1", "Top")), levelMode = LevelMode.Custom(levels(80, 40, 0)))

        assertEquals(ScaleChangeOutcome.LevelsUnchanged, ScaleChangeClassifier.classify(custom, kmk, grundschule))
        assertEquals(ScaleChangeOutcome.LevelsUnchanged, ScaleChangeClassifier.classify(custom, kmk, previousScale = null))
    }

    @Test
    fun classify_sameKeys_levelsUnchanged() {
        val onePerGrade = draft(listOf(descriptor("accents", "grundschule-1", "Top")))

        assertEquals(ScaleChangeOutcome.LevelsUnchanged, ScaleChangeClassifier.classify(onePerGrade, grundschule, grundschule))
    }

    @Test
    fun classify_noOrOnlyBlankDescriptors_noDescriptors() {
        assertEquals(ScaleChangeOutcome.NoDescriptors, ScaleChangeClassifier.classify(draft(emptyList()), kmk, grundschule))
        val blanks = draft(listOf(descriptor("accents", "grundschule-1", " "), descriptor("execution", "kmk-14 (1)", "")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, ScaleChangeClassifier.classify(blanks, kmk, grundschule))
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
        assertEquals(ScaleChangeOutcome.DescriptorsRestored, ScaleChangeClassifier.classify(restored, nds, grundschule))

        val onlyBlankOnTarget = draft(listOf(descriptor("execution", "nds-2", " ")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, ScaleChangeClassifier.classify(onlyBlankOnTarget, nds, grundschule))
    }

    @Test
    fun classify_restoredPlusCopied_countsAsCopied() {
        val mixed = draft(
            listOf(
                descriptor("execution", "nds-1", "Execution restored"),
                descriptor("accents", "grundschule-1", "Accents copied"),
            ),
        )

        assertEquals(ScaleChangeOutcome.DescriptorsCopied, ScaleChangeClassifier.classify(mixed, nds, grundschule))
    }

    @Test
    fun classify_nonLeafDescriptorOnTargetKey_doesNotCountAsRestored() {
        val nonLeafOnly = draft(listOf(descriptor("grammar", "nds-1", "Stale main text")))

        assertEquals(ScaleChangeOutcome.NoDescriptors, ScaleChangeClassifier.classify(nonLeafOnly, nds, previousScale = null))
        // Same with a source scale: nothing to copy, and the main criterion's text on a target key is not a leaf text.
        val nonLeafOnTarget = draft(listOf(descriptor("grammar", "nds-1", "Stale main text"), descriptor("execution", "grundschule-1", "")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, ScaleChangeClassifier.classify(nonLeafOnTarget, nds, grundschule))
    }

    @Test
    fun classify_noPreviousScale_onePerGrade_restoredOrNone() {
        val withTarget = draft(listOf(descriptor("accents", "grundschule-1", "Old key"), descriptor("accents", "kmk-0 (6)", "New key")))
        assertEquals(ScaleChangeOutcome.DescriptorsRestored, ScaleChangeClassifier.classify(withTarget, kmk, previousScale = null))

        val oldKeysOnly = draft(listOf(descriptor("accents", "grundschule-1", "Old key")))
        assertEquals(ScaleChangeOutcome.NoDescriptors, ScaleChangeClassifier.classify(oldKeysOnly, kmk, previousScale = null))
    }
}
