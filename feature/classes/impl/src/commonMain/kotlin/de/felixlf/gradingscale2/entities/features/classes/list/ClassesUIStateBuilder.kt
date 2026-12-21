package de.felixlf.gradingscale2.entities.features.classes.list

import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOptions
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.toImmutableList

/** Pure mapping of the stored classes and students to the list state, including the desktop selection fallback. */
internal object ClassesUIStateBuilder {
    private const val NAME_SEPARATOR = ", "

    fun of(
        classes: List<ClassSummary>,
        students: List<StudentWithClasses>,
        local: ClassesLocalState,
    ): ClassesUIState {
        val (archived, active) = classes.partition { it.schoolClass.archived }
        return ClassesUIState(
            isLoading = false,
            activeClasses = active.map(::cardOf).toImmutableList(),
            archivedClasses = archived.map(::cardOf).toImmutableList(),
            studentCount = students.size,
            selection = resolveSelection(local.requestedSelection, classes),
            copySources = CopySourceOptions.of(classes),
            isCreating = local.isCreating,
        )
    }

    /** A requested class that still exists stays (archived too); a deleted one falls back like no request at all. */
    fun resolveSelection(requested: ClassesSelection?, classes: List<ClassSummary>): ClassesSelection = when {
        requested == ClassesSelection.AllStudents -> requested
        requested is ClassesSelection.Class && classes.any { it.schoolClass.id == requested.classId } -> requested
        else -> firstActiveOrAll(classes, excludingClassId = null)
    }

    /** The canvas rule after archiving / deleting the open class: the first other active class, else All students. */
    fun nextActive(excludingClassId: String, classes: List<ClassSummary>): ClassesSelection =
        firstActiveOrAll(classes, excludingClassId)

    private fun firstActiveOrAll(classes: List<ClassSummary>, excludingClassId: String?): ClassesSelection =
        classes.firstOrNull { !it.schoolClass.archived && it.schoolClass.id != excludingClassId }
            ?.let { ClassesSelection.Class(it.schoolClass.id) }
            ?: ClassesSelection.AllStudents

    private fun cardOf(summary: ClassSummary): ClassCardItem = ClassCardItem(
        classId = summary.schoolClass.id,
        name = summary.schoolClass.name,
        studentCount = summary.studentCount,
        evaluationCount = summary.evaluationCount,
        namesPreview = summary.students.joinToString(NAME_SEPARATOR) { it.name },
        isArchived = summary.schoolClass.archived,
    )
}
