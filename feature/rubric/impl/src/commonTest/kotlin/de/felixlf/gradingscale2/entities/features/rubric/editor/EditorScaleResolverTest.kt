package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.customLevels
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.nds
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withNewGradeIds
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EditorScaleResolverTest {
    private val recreated = grundschule.withNewGradeIds()

    private fun resolve(rubric: Rubric, vararg scales: GradeScale) =
        EditorScaleResolver.resolve(scales.toList(), RubricDraft.fromRubric(rubric))

    private fun rubricWith(vararg descriptors: Descriptor): Rubric =
        storedRubric().copy(descriptors = descriptors.toList().toPersistentList())

    private fun entry(levelKey: String, text: String, criterionId: String = "exec") = Descriptor("r1", criterionId, levelKey, text)

    @Test
    fun resolve_byIdOnly() {
        assertEquals(grundschule, resolve(storedRubric(), kmk, nds, grundschule))
        assertNull(resolve(storedRubric(), kmk, nds))
        assertNull(resolve(storedRubric()))
        assertNull(resolve(storedRubric(gradeScaleId = "deleted"), grundschule))
    }

    @Test
    fun resolve_sameIdWithOtherGrades_isADeletedScale() {
        assertNull(resolve(storedRubric(), kmk, recreated))
        assertEquals(recreated, resolve(storedRubric(levelMode = LevelMode.Custom(customLevels)), kmk, recreated))
    }

    @Test
    fun resolve_oneTextOnAGradeOfIt_orNothingWritten_isTheScale() {
        val newGrade = recreated.grades[2].uuid
        assertEquals(recreated, resolve(rubricWith(entry("grundschule-1", "Old"), entry(newGrade, "New")), recreated))
        assertEquals(recreated, resolve(rubricWith(entry("grundschule-1", " ")), recreated))
        assertEquals(recreated, resolve(rubricWith(), recreated))
        assertEquals(recreated, resolve(rubricWith(entry("grundschule-1", "Main criterion", criterionId = "vocab")), recreated))
    }

    /** Then every written text is still on the scale before, which the editor keeps for Undo. */
    @Test
    fun resolve_scaleChangedAndEveryCopyCleared_isTheScale() {
        val onNds = RubricDraft.fromRubric(rubricWith(entry("grundschule-1", "Top"))).withGradeScale(nds, grundschule).draft

        val cleared = onNds.withDescriptorEdit(DescriptorEdit("exec", "nds-1", ""))

        assertEquals(nds, EditorScaleResolver.resolve(persistentListOf(grundschule, nds), cleared))
    }
}
