package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.Criterion
import de.felixlf.gradingscale2.Custom_level
import de.felixlf.gradingscale2.Descriptor
import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.testfixtures.RecordingDamagedDataReporter
import de.felixlf.gradingscale2.testfixtures.dbRubric
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricDbMapperDamagedTest {

    private val reporter = RecordingDamagedDataReporter()
    private val sut = RubricDbMapper(reporter)

    private fun rubric(id: String, mode: String = RubricDbMapper.LEVEL_MODE_ONE_PER_GRADE) =
        dbRubric(id, "Secret name", "Secret subject", "gs-1", mode, 0L)

    private fun criterion(id: String, rubricId: String, weight: Double, parentId: String? = null) =
        Criterion(id, rubricId, parentId, "Secret criterion", weight, 0L)

    @Test
    fun damaged_rubrics_are_left_out_and_the_ones_around_them_load() {
        val rubrics = listOf(
            rubric("main-weights"),
            rubric("sub-weights"),
            rubric("negative-weight"),
            rubric("custom-level", RubricDbMapper.LEVEL_MODE_CUSTOM),
            rubric("level-mode", "LEGACY"),
            rubric("ok"),
        )
        val criteria = listOf(
            criterion("c-1", "main-weights", 0.5),
            criterion("c-2", "sub-weights", 1.0),
            criterion("c-3", "sub-weights", 0.4, parentId = "c-2"),
            criterion("c-4", "negative-weight", -0.5),
            criterion("c-5", "negative-weight", 1.5),
            criterion("c-ok", "ok", 1.0),
        )
        val levels = listOf(Custom_level("custom-level", "l-1", "Secret level", Double.POSITIVE_INFINITY, 0L))
        val descriptors = listOf(Descriptor("main-weights", "c-1", "l-1", "Secret descriptor"))

        val mapped = sut.toRubrics(rubrics, criteria, levels, descriptors)

        assertEquals(listOf("ok"), mapped.map { it.id })
        assertEquals(
            listOf("main-weights", "sub-weights", "negative-weight", "custom-level", "level-mode"),
            reporter.reports.map { it.id },
        )
        assertTrue(reporter.reports.all { it.kind == DamagedDataKind.RUBRIC && it.reason.isNotBlank() })
        assertFalse(reporter.reports.any { "Secret" in it.reason })
    }

    @Test
    fun weights_within_the_tolerance_of_one_are_not_damaged() {
        val criteria = listOf(criterion("c-1", "r", 0.5), criterion("c-2", "r", 0.5 + 1e-10))

        val mapped = sut.toRubrics(listOf(rubric("r")), criteria, emptyList(), emptyList())

        assertEquals(listOf("r"), mapped.map { it.id })
        assertTrue(reporter.reports.isEmpty())
    }
}
