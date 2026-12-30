package de.felixlf.gradingscale2.entities.daos

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import de.felixlf.gradingscale2.GradeScaleQueries
import de.felixlf.gradingscale2.entities.models.GradeScale

internal suspend fun GradeScaleQueries.areBuiltInScalesCreated(): Boolean = countBuiltInScalesCreated().awaitAsOne() > 0L

/** Once per database, so that scales the teacher deleted stay deleted. Call it in a transaction. */
internal suspend fun GradeScaleQueries.createBuiltInGradeScalesOnce(scales: List<GradeScale>) {
    if (areBuiltInScalesCreated()) return
    insertBuiltInGradeScales(scales)
    markBuiltInScalesCreated()
}

/**
 * Plain inserts: a stored id fails the call. The fixed keys start at 1, so they are used only where there is no scale yet;
 * next to stored scales the built-in ones are appended like any new scale. Call it in a transaction.
 */
private suspend fun GradeScaleQueries.insertBuiltInGradeScales(scales: List<GradeScale>) {
    if (getAllGradeScaleIds().awaitAsList().isEmpty()) insertWithFixedKeys(scales) else append(scales)
}

/**
 * 1, 2, 3, ... per table, the grades counted across all scales: the same on every new install of one version. 7.sqm counts an
 * untouched older install in the same way, but that one holds the scales of its own version.
 */
private suspend fun GradeScaleQueries.insertWithFixedKeys(scales: List<GradeScale>) {
    scales.forEachIndexed { index, scale ->
        insertBuiltInGradeScale(
            id = scale.id,
            grade_scale_name = scale.gradeScaleName,
            total_points = scale.totalPoints,
            sort_key = index + 1L,
        )
    }
    scales.flatMap { scale -> scale.sortedGrades.map { it.copy(idOfGradeScale = scale.id) } }.forEachIndexed { index, grade ->
        insertBuiltInGrade(
            uuid = grade.uuid,
            named_grade = grade.namedGrade,
            percentage = grade.percentage,
            scale_id = grade.idOfGradeScale,
            sort_key = index + 1L,
        )
    }
}

private suspend fun GradeScaleQueries.append(scales: List<GradeScale>) = scales.forEach { scale ->
    insertGradeScale(id = scale.id, grade_scale_name = scale.gradeScaleName, total_points = scale.totalPoints)
    scale.sortedGrades.forEach { grade ->
        insertGrade(uuid = grade.uuid, named_grade = grade.namedGrade, percentage = grade.percentage, scale_id = scale.id)
    }
}
