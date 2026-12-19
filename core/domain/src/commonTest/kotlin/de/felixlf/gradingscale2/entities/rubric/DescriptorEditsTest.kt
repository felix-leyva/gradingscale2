package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class DescriptorEditsTest {

    @Test
    fun applyTo_appendsNewDescriptor_withRubricId() {
        val text = "  Uses accents\ncorrectly  "

        val result = DescriptorEdits.applyTo(rubric(), DescriptorEdit(criterionId = "accents", levelKey = "good", text = text))

        assertEquals(listOf(Descriptor(rubricId = "rubric-1", criterionId = "accents", levelKey = "good", text = text)), result.descriptors)
    }

    @Test
    fun applyTo_appendsAfterExistingEntries_whenCellIsNew() {
        val existing = persistentListOf(
            descriptor(criterionId = "accents", levelKey = "best", text = "A"),
            descriptor(criterionId = "range", levelKey = "good", text = "B"),
        )

        val result = DescriptorEdits.applyTo(rubric(existing), DescriptorEdit("accents", "good", "C"))

        assertEquals(existing + descriptor("accents", "good", "C"), result.descriptors)
    }

    @Test
    fun applyTo_replacesInPlace_leavingDistractorsUntouched() {
        val sameCriterionOtherLevel = descriptor(criterionId = "accents", levelKey = "best", text = "Same criterion")
        val otherCriterionSameLevel = descriptor(criterionId = "range", levelKey = "good", text = "Same level")
        val target = descriptor(criterionId = "accents", levelKey = "good", text = "Old")
        val trailing = descriptor(criterionId = "execution", levelKey = "weak", text = "Trailing")
        val rubric = rubric(persistentListOf(sameCriterionOtherLevel, otherCriterionSameLevel, target, trailing))

        val result = DescriptorEdits.applyTo(rubric, DescriptorEdit("accents", "good", "New"))

        assertEquals(
            listOf(sameCriterionOtherLevel, otherCriterionSameLevel, descriptor("accents", "good", "New"), trailing),
            result.descriptors,
        )
        assertEquals(rubric.copy(descriptors = result.descriptors), result)
    }

    @Test
    fun applyTo_replacesFirstEntry_keepingItFirst() {
        val target = descriptor(criterionId = "accents", levelKey = "good", text = "Old")
        val distractor = descriptor(criterionId = "range", levelKey = "good", text = "Distractor")

        val result = DescriptorEdits.applyTo(rubric(persistentListOf(target, distractor)), DescriptorEdit("accents", "good", "New"))

        assertEquals(listOf(descriptor("accents", "good", "New"), distractor), result.descriptors)
    }

    @Test
    fun applyTo_normalisesStaleRubricId_ofReplacedEntry() {
        val stale = Descriptor(rubricId = "old-id", criterionId = "accents", levelKey = "good", text = "Old")

        val result = DescriptorEdits.applyTo(rubric(persistentListOf(stale)), DescriptorEdit("accents", "good", "New"))

        assertEquals("rubric-1", result.descriptors.single().rubricId)
    }

    @Test
    fun applyTo_collapsesDuplicateCellEntries_toFirstPosition() {
        val distractor = descriptor(criterionId = "range", levelKey = "good", text = "Distractor")
        val blankDuplicate = descriptor(criterionId = "accents", levelKey = "good", text = "")
        val middle = descriptor(criterionId = "accents", levelKey = "best", text = "Middle")
        val writtenDuplicate = descriptor(criterionId = "accents", levelKey = "good", text = "Stale")
        val rubric = rubric(persistentListOf(distractor, blankDuplicate, middle, writtenDuplicate))

        val result = DescriptorEdits.applyTo(rubric, DescriptorEdit("accents", "good", "Fresh"))

        assertEquals(listOf(distractor, descriptor("accents", "good", "Fresh"), middle), result.descriptors)
        assertEquals("Fresh", DescriptorResolver.resolve(result.descriptors, "accents", goodLevel).text)
    }

    @Test
    fun applyTo_storesBlankText_insteadOfRemoving() {
        val levels = persistentListOf(goodLevel)
        val written = rubric(persistentListOf(descriptor("accents", "good", "Written")))
        assertEquals(1, DescriptorResolver.writtenCount(written.descriptors, "accents", levels))

        val cleared = DescriptorEdits.applyTo(written, DescriptorEdit("accents", "good", ""))
        val whitespace = DescriptorEdits.applyTo(written, DescriptorEdit("accents", "good", "   "))

        assertEquals(listOf(descriptor("accents", "good", "")), cleared.descriptors)
        assertEquals(listOf(descriptor("accents", "good", "   ")), whitespace.descriptors)
        assertEquals(0, DescriptorResolver.writtenCount(cleared.descriptors, "accents", levels))
        assertEquals(0, DescriptorResolver.writtenCount(whitespace.descriptors, "accents", levels))
    }

    @Test
    fun applyTo_rejectsNonLeafCriterion() {
        assertFailsWith<IllegalArgumentException> {
            DescriptorEdits.applyTo(rubric(), DescriptorEdit(criterionId = "grammar", levelKey = "good", text = "x"))
        }
        assertFailsWith<IllegalArgumentException> {
            DescriptorEdits.applyTo(rubric(), DescriptorEdit(criterionId = "unknown", levelKey = "good", text = "x"))
        }

        val sub = DescriptorEdits.applyTo(rubric(), DescriptorEdit(criterionId = "accents", levelKey = "good", text = "x"))
        val gradedDirectly = DescriptorEdits.applyTo(rubric(), DescriptorEdit(criterionId = "execution", levelKey = "good", text = "y"))

        assertEquals("accents", sub.descriptors.single().criterionId)
        assertEquals("execution", gradedDirectly.descriptors.single().criterionId)
        assertFalse("grammar" in rubric().leafCriterionIds)
    }

    private companion object {
        val goodLevel = RubricLevel(key = "good", name = "Good", startPercent = 0.81, endPercent = 0.91)

        fun descriptor(criterionId: String, levelKey: String, text: String) =
            Descriptor(rubricId = "rubric-1", criterionId = criterionId, levelKey = levelKey, text = text)

        fun rubric(descriptors: PersistentList<Descriptor> = persistentListOf()) = Rubric(
            id = "rubric-1",
            name = "Oral exam",
            gradeScaleId = "de",
            criteria = persistentListOf(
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
            ),
            descriptors = descriptors,
        )
    }
}
