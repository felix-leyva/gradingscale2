package de.felixlf.gradingscale2.oldapp

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Reads version 2 of the old Room database, the only one since 2021. The calculations table is not read: the old app had
 * a single, unnamed calculation, to which every weighted grade belongs. Needs a synchronous driver.
 */
internal class OldAppReader(
    private val driver: SqlDriver,
) {
    fun read() = OldAppRows(
        scales = query("SELECT id, gradeScaleName, gradeScaleId FROM GradeScale ORDER BY rowid") {
            OldScale(id = it.text(0), name = it.text(1), gradesKey = it.text(2))
        },
        grades = query("SELECT id, namedGrade, percentage, nameOfScale FROM Grade ORDER BY rowid") {
            OldGrade(id = it.text(0), name = it.text(1), percentage = it.number(2), gradesKey = it.text(3))
        },
        weightedGrades = query("SELECT id, percentage, weight FROM WeightedGrade ORDER BY rowid") {
            OldWeightedGrade(id = it.text(0), percentage = it.number(1), weight = it.number(2))
        },
    )

    private fun <T> query(sql: String, row: (SqlCursor) -> T): ImmutableList<T> = driver.executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            QueryResult.Value(generateSequence { if (cursor.next().value) row(cursor) else null }.toList().toImmutableList())
        },
        parameters = 0,
    ).value

    private fun SqlCursor.text(column: Int): String = checkNotNull(getString(column))

    /** SQLite stores NaN as NULL. */
    private fun SqlCursor.number(column: Int): Double = getDouble(column) ?: Double.NaN
}
