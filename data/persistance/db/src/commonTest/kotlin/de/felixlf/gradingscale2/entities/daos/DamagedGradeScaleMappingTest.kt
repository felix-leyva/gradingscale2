package de.felixlf.gradingscale2.entities.daos

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.testfixtures.RecordingDamagedDataReporter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DamagedGradeScaleMappingTest {

    private val reporter = RecordingDamagedDataReporter()
    private val sut = JoinGradeScaleMapper(reporter)

    private fun row(scaleId: String, totalPoints: Double = 10.0, percentage: Double = 0.5, gradeUuid: String = "g-$scaleId") =
        JoinedGradeScaleWithGradeDao(
            gradeScaleId = scaleId,
            gradeScaleName = "Secret scale",
            totalPoints = totalPoints,
            gradeUuid = gradeUuid,
            namedGrade = "Secret grade",
            percentage = percentage,
            scaleId = scaleId,
        )

    @Test
    fun damaged_scales_are_left_out_and_the_ones_around_them_load() {
        val rows = listOf(
            row("zero-points", totalPoints = 0.0),
            row("negative-points", totalPoints = -1.0),
            row("infinite-points", totalPoints = Double.POSITIVE_INFINITY),
            // One good grade before the bad one: the whole scale goes, not only that grade.
            row("bad-grade", gradeUuid = "g-good"),
            row("bad-grade", percentage = 1.5, gradeUuid = "g-bad"),
            row("ok", percentage = 0.0, gradeUuid = "g-low"),
            row("ok", percentage = 1.0, gradeUuid = "g-high"),
        )

        val mapped = sut.mapToGradeScale(rows)

        assertEquals(listOf("ok"), mapped.map { it.id })
        assertEquals(2, mapped.single().grades.size)
        assertEquals(listOf("zero-points", "negative-points", "infinite-points", "bad-grade"), reporter.reports.map { it.id })
        assertTrue(reporter.reports.all { it.kind == DamagedDataKind.GRADE_SCALE })
        assertFalse(reporter.reports.any { "Secret" in it.reason })
    }

    @Test
    fun a_damaged_grade_is_not_built() {
        val mapper = GradeMapper(reporter)

        assertTrue(mapper.mapToGrade("Secret scale", "g-bad", "Secret grade", -0.1, "s-1").isNone())
        assertTrue(mapper.mapToGrade("Secret scale", "g-ok", "Secret grade", 0.4, "s-1").isSome())

        assertEquals(listOf("g-bad"), reporter.reports.map { it.id })
        assertEquals(DamagedDataKind.GRADE, reporter.reports.single().kind)
    }
}
