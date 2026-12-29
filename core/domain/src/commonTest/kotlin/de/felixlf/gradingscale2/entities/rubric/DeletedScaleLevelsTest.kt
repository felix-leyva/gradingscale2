package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeletedScaleLevelsTest {
    private fun grade(uuid: String, name: String, percentage: Double) =
        Grade(namedGrade = name, percentage = percentage, idOfGradeScale = "g1", nameOfScale = "Scale", uuid = uuid)

    private val scale = GradeScale(
        id = "g1",
        gradeScaleName = "Scale",
        totalPoints = 10.0,
        grades = persistentListOf(grade("b", "B", 0.0), grade("a", "A", 0.505)),
    )
    private val levels = persistentListOf(CustomLevel("a", "A", 0.505), CustomLevel("b", "B", 0.0))
    private val rubric = Rubric(
        id = "r1",
        name = "Essay",
        gradeScaleId = "g1",
        levelMode = LevelMode.OnePerGrade,
        criteria = persistentListOf(Criterion("c1", "Content", 1.0)),
        descriptors = persistentListOf(Descriptor("r1", "c1", "a", "Great")),
    )

    @Test
    fun `a rubric with one level per grade gets them best first`() =
        assertEquals(rubric.copy(deletedScaleLevels = levels), DeletedScaleLevels.keepIn(rubric, scale))

    @Test
    fun `a rubric without texts gets them too`() {
        val withoutTexts = rubric.copy(descriptors = persistentListOf())
        assertEquals(withoutTexts.copy(deletedScaleLevels = levels), DeletedScaleLevels.keepIn(withoutTexts, scale))
    }

    /** The app does so. The sync engine does not ask for a rubric that has a copy. */
    @Test
    fun `an older copy is replaced`() {
        val copied = rubric.copy(deletedScaleLevels = persistentListOf(CustomLevel("old", "Old", 0.0)))
        assertEquals(rubric.copy(deletedScaleLevels = levels), DeletedScaleLevels.keepIn(copied, scale))
    }

    @Test
    fun `own levels need no copy`() {
        val custom = rubric.copy(levelMode = LevelMode.Custom(persistentListOf(CustomLevel("a", "All", 0.0))))
        assertNull(DeletedScaleLevels.keepIn(custom, scale))
    }

    @Test
    fun `a rubric of another scale is left alone`() = assertNull(DeletedScaleLevels.keepIn(rubric.copy(gradeScaleId = "g2"), scale))

    @Test
    fun `texts of an older scale with the same id are left alone`() {
        val older = rubric.copy(descriptors = persistentListOf(Descriptor("r1", "c1", "old", "Great")))
        assertNull(DeletedScaleLevels.keepIn(older, scale))
    }

    @Test
    fun `a scale without grades has no levels to copy`() =
        assertEquals(rubric, DeletedScaleLevels.keepIn(rubric, scale.copy(grades = persistentListOf())))
}
