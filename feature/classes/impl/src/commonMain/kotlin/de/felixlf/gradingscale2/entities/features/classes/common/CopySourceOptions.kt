package de.felixlf.gradingscale2.entities.features.classes.common

import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Spec §5.2: any class can be copied, archived ones too, but they come after the active ones (each part A–Z). */
internal object CopySourceOptions {
    fun of(classes: List<ClassSummary>): ImmutableList<CopySourceOption> {
        val (archived, active) = classes.partition { it.schoolClass.archived }
        return (active + archived).map(::optionOf).toImmutableList()
    }

    private fun optionOf(summary: ClassSummary): CopySourceOption = CopySourceOption(
        classId = summary.schoolClass.id,
        name = summary.schoolClass.name,
        studentCount = summary.studentCount,
        isArchived = summary.schoolClass.archived,
    )
}
