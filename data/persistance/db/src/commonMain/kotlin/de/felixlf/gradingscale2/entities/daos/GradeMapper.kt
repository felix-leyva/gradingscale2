package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.damaged.DamagedDataReporter
import de.felixlf.gradingscale2.damaged.buildOrReport
import de.felixlf.gradingscale2.entities.models.Grade

internal class GradeMapper(
    private val reporter: DamagedDataReporter,
) {
    fun mapToGrade(
        gradeScaleName: String,
        uuid: String,
        namedGrade: String,
        percentage: Double,
        scaleId: String,
    ): Option<Grade> =
        reporter.buildOrReport(DamagedDataKind.GRADE, uuid) {
            Grade(
                namedGrade = namedGrade,
                percentage = percentage,
                idOfGradeScale = scaleId,
                nameOfScale = gradeScaleName,
                uuid = uuid,
            )
        }
}
