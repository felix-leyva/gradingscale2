package de.felixlf.gradingscale2.oldapp

import arrow.core.Either
import arrow.core.getOrElse
import de.felixlf.gradingscale2.Database
import io.github.aakira.napier.Napier

internal class OldAppImportImpl(
    private val source: OldAppDatabaseSource,
    private val database: Database,
    private val marker: OldAppImportMarker,
) : OldAppImport {
    override suspend fun run(): OldAppImportResult {
        if (!source.exists()) return OldAppImportResult.NoOldData
        return Either.catch { importOnce() }.fold(
            ifLeft = {
                // The teacher removed all data while this was reading: nothing is missing.
                if (wasMarkedMeanwhile()) return OldAppImportResult.AlreadyDone
                // Only the type: an SQL message can quote scale names.
                Napier.e { "The data of the previous app could not be imported: ${it::class.simpleName}" }
                OldAppImportResult.Failed
            },
            ifRight = { it },
        )
    }

    private suspend fun wasMarkedMeanwhile(): Boolean = Either.catch { marker.isSet() }.getOrElse { false }

    private suspend fun importOnce(): OldAppImportResult {
        if (marker.isSet()) return OldAppImportResult.AlreadyDone
        val plan = OldAppImportPlanner.plan(source.withCopy { OldAppReader(it).read() })
        // Rows and marker commit together: the marker exists exactly when everything was copied.
        database.transaction {
            write(plan)
            marker.setByImport()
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
        /** The old app did not store total points; new scales start with these. */
        const val TOTAL_POINTS = 10.0
    }
}
