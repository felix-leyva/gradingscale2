package de.felixlf.gradingscale2.oldapp

import kotlinx.collections.immutable.toImmutableList
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Turns the old rows into what the new database holds. Grades that no scale shows are left out: nobody could see them. */
internal object OldAppImportPlanner {
    @OptIn(ExperimentalUuidApi::class)
    fun plan(rows: OldAppRows, newId: () -> String = { Uuid.random().toString() }): OldAppImportPlan {
        val gradesByKey = rows.grades.groupBy { it.gradesKey }
        // This app ships these with the same values: importing them too would list them twice. One that it does not ship any
        // more is imported, or the teacher would lose it.
        val kept = rows.scales.filterNot { OldDefaultScales.isUntouched(it.name, gradesByKey[it.gradesKey].orEmpty()) }
        // Two scales with the same first name showed the same grades. A grade belongs to one scale now, so the later ones
        // get copies.
        val owners = kept.distinctBy { it.gradesKey }.map { it.id }.toSet()
        val scales = kept.map { scale ->
            // A shipped scale that arrives, edited or not, is this teacher's own: with the shipped ids, two devices of one
            // account would later overwrite each other's version.
            val shipped = OldDefaultScales.isShippedId(scale.id)
            val grades = gradesByKey[scale.gradesKey].orEmpty()
            val own = if (!shipped && scale.id in owners) grades else grades.map { it.copy(id = newId()) }
            ImportedScale(
                id = if (shipped) newId() else scale.id,
                name = scale.name,
                grades = own.map { it.copy(percentage = it.percentage.asPercentage()) }.toImmutableList(),
            )
        }
        val weighted = rows.weightedGrades.map {
            it.copy(percentage = it.percentage.asPercentage(), weight = it.weight.asWeight())
        }
        val repairedGrades = kept.distinctBy { it.gradesKey }
            .flatMap { gradesByKey[it.gradesKey].orEmpty() }
            .count { it.percentage != it.percentage.asPercentage() }
        val repairedWeighted = rows.weightedGrades.zip(weighted).count { (old, new) -> old != new }
        return OldAppImportPlan(scales.toImmutableList(), weighted.toImmutableList(), repairedGrades + repairedWeighted)
    }

    private fun Double.asPercentage(): Double = if (isNaN()) 0.0 else coerceIn(0.0, 1.0)

    private fun Double.asWeight(): Double = if (isFinite() && this >= 0.0) this else 0.0
}
