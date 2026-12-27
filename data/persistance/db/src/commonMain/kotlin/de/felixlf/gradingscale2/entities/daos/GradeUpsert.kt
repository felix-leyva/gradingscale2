package de.felixlf.gradingscale2.entities.daos

import de.felixlf.gradingscale2.GradeScaleQueries

/**
 * Updates the grade, else inserts it: INSERT OR REPLACE would write a new row, with a new place in the list. Returns the
 * number of written rows. Call it in a transaction.
 */
internal suspend fun GradeScaleQueries.updateOrInsertGrade(
    uuid: String,
    namedGrade: String,
    percentage: Double,
    scaleId: String,
): Long {
    val updatedRows = updateGrade(named_grade = namedGrade, percentage = percentage, scale_id = scaleId, uuid = uuid)
    if (updatedRows > 0L) return updatedRows
    return insertGrade(uuid = uuid, named_grade = namedGrade, percentage = percentage, scale_id = scaleId)
}
