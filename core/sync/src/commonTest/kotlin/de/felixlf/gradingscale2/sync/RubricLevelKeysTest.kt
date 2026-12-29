package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlin.test.Test
import kotlin.test.assertEquals

class RubricLevelKeysTest {
    private val scale = GradeScale(
        id = "g1",
        gradeScaleName = "Scale",
        totalPoints = 10.0,
        grades = persistentListOf(grade("low", 0.0), grade("high", 0.8)),
    )
    private val copy = persistentListOf(CustomLevel("old-high", "1", 0.5), CustomLevel("old-low", "2", 0.0))
    private val onePerGrade = Rubric(id = "r1", name = "Essay", gradeScaleId = "g1", criteria = persistentListOf(Criterion("c", "C", 1.0)))
    private val custom = onePerGrade.copy(
        levelMode = LevelMode.Custom(persistentListOf(CustomLevel("l1", "Good", 0.5), CustomLevel("l2", "Basic", 0.0))),
    )

    private fun grade(id: String, percentage: Double) = Grade(id, percentage, "g1", "Scale", id)

    @Test
    fun custom_levels_are_the_keys_with_and_without_the_scale() {
        assertEquals(persistentSetOf("l1", "l2"), RubricLevelKeys.of(custom, scale))
        assertEquals(persistentSetOf("l1", "l2"), RubricLevelKeys.of(custom, scale = null))
    }

    @Test
    fun one_per_grade_takes_the_keys_of_grading() {
        val expected = Levels.forRubric(onePerGrade, scale).map { it.key }.toImmutableSet()
        assertEquals(expected, RubricLevelKeys.of(onePerGrade, scale))
        assertEquals(persistentSetOf("high", "low"), expected)
    }

    @Test
    fun without_the_scale_the_copy_counts_and_nothing_without_a_copy() {
        val withCopy = onePerGrade.copy(deletedScaleLevels = copy)
        assertEquals(persistentSetOf("old-high", "old-low"), RubricLevelKeys.of(withCopy, scale = null))
        assertEquals(persistentSetOf(), RubricLevelKeys.of(onePerGrade, scale = null))
    }

    @Test
    fun a_stored_scale_wins_over_the_copy() {
        assertEquals(persistentSetOf("high", "low"), RubricLevelKeys.of(onePerGrade.copy(deletedScaleLevels = copy), scale))
    }
}
