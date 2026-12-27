package de.felixlf.gradingscale2.oldapp

import app.cash.sqldelight.db.SqlDriver
import arrow.core.Either
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.db.hasTable
import io.github.aakira.napier.Napier

internal class OldAppImportImpl(
    private val source: OldAppDatabaseSource,
    private val driver: SqlDriver,
    private val database: Database,
) : OldAppImport {
    override suspend fun run(): OldAppImportResult {
        if (!source.exists()) return OldAppImportResult.NoOldData
        return Either.catch { importOnce() }.fold(
            ifLeft = {
                // Only the type: an SQL message can quote scale names.
                Napier.e { "The data of the previous app could not be imported: ${it::class.simpleName}" }
                OldAppImportResult.Failed
            },
            ifRight = { it },
        )
    }

    private suspend fun importOnce(): OldAppImportResult {
        if (driver.hasTable(MARKER_TABLE)) return OldAppImportResult.AlreadyDone
        val plan = OldAppImportPlanner.plan(source.withCopy { OldAppReader(it).read() })
        // Rows and marker commit together: the marker exists exactly when everything was copied.
        database.transaction {
            write(plan)
            driver.execute(null, "CREATE TABLE $MARKER_TABLE (id INTEGER PRIMARY KEY NOT NULL)", 0).await()
        }
        return OldAppImportResult.Imported(plan.scales.size, plan.weightedGrades.size, plan.repairedValues)
    }

    /** With the DAOs' own queries, so that the screens notice and the new scales are listed after the stored ones. */
    private suspend fun write(plan: OldAppImportPlan) {
        plan.scales.forEach { scale ->
            database.gradeScaleQueries.insertGradeScale(id = scale.id, grade_scale_name = scale.name, total_points = TOTAL_POINTS)
            scale.grades.forEach {
                database.gradeScaleQueries.insertGrade(
                    uuid = it.id,
                    named_grade = it.name,
                    percentage = it.percentage,
                    scale_id = scale.id,
                )
            }
        }
        plan.weightedGrades.forEach {
            database.weightedGradeQueries.insertWeightedGrade(id = it.id, percentage = it.percentage, weight = it.weight)
        }
    }

    private companion object {
        /** Outside the SQLDelight schema, as the web copy's marker: only upgraded Android installs have it. */
        const val MARKER_TABLE = "old_app_import"

        /** The old app did not store total points; new scales start with these. */
        const val TOTAL_POINTS = 10.0
    }
}
