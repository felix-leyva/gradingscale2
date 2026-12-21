package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Pure. The pool is every stored student who is not in the open class, students in no class included (OQ-8 A). The
 * class filter and the search narrow what is shown, never what is picked (OQ-5 A); counts ignore the search (canvas).
 * ClassAddStudents uses [of] for "Select all" too, so the command and the screen pick the same students.
 */
internal object OtherClassesPickerBuilder {
    fun of(
        schoolClass: SchoolClass,
        students: ImmutableList<StudentWithClasses>,
        classes: ImmutableList<ClassSummary>,
        draft: AddStudentsDraft,
    ): OtherClassesPicker {
        val pool = pool(schoolClass, students)
        val chosen = chosenClass(schoolClass, classes, draft.filterClassId)
        val candidates = visible(pool, chosen, draft.query).map { student ->
            CandidateItem(
                studentId = student.student.id,
                name = student.student.name,
                classes = StudentClassesLineBuilder.of(student, schoolClass.id),
                isSelected = student.student.id in draft.pickedIds,
            )
        }.toImmutableList()
        return OtherClassesPicker(
            query = draft.query,
            filters = filters(schoolClass, classes, pool, chosen),
            candidates = candidates,
            selectedCount = pool.count { it.student.id in draft.pickedIds },
            selectAll = chosen?.takeIf { candidates.size > 1 }?.let { selectAllOf(it, candidates) },
            hiddenMemberCount = schoolClass.studentIds.size,
            empty = emptyOf(candidates, draft.query),
        )
    }

    /** Picks still addable, in stored A–Z order: what Confirm sends (deleted students and new members dropped). */
    fun addableIds(schoolClass: SchoolClass, students: ImmutableList<StudentWithClasses>, draft: AddStudentsDraft): ImmutableList<String> =
        pool(schoolClass, students).map { it.student.id }.filter { it in draft.pickedIds }.toImmutableList()

    /** A student TogglePick may pick: stored and not in the open class. */
    fun isInPool(schoolClass: SchoolClass, students: ImmutableList<StudentWithClasses>, studentId: String): Boolean =
        studentId !in schoolClass.studentIds && students.any { it.student.id == studentId }

    private fun pool(schoolClass: SchoolClass, students: List<StudentWithClasses>): List<StudentWithClasses> {
        val memberIds = schoolClass.studentIds.toSet()
        return students.filterNot { it.student.id in memberIds }
    }

    /** A filter id that no longer exists (or is the open class) means All classes. */
    private fun chosenClass(schoolClass: SchoolClass, classes: List<ClassSummary>, filterClassId: String?): ClassSummary? =
        filterClassId?.let { id -> classes.firstOrNull { it.schoolClass.id == id && id != schoolClass.id } }

    private fun visible(pool: List<StudentWithClasses>, chosen: ClassSummary?, query: String): List<StudentWithClasses> {
        val inClass = chosen?.let { inClass(pool, it) } ?: pool
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) inClass else inClass.filter { it.student.name.contains(trimmed, ignoreCase = true) }
    }

    private fun inClass(pool: List<StudentWithClasses>, summary: ClassSummary): List<StudentWithClasses> {
        val memberIds = summary.schoolClass.studentIds.toSet()
        return pool.filter { it.student.id in memberIds }
    }

    private fun filters(
        schoolClass: SchoolClass,
        classes: List<ClassSummary>,
        pool: List<StudentWithClasses>,
        chosen: ClassSummary?,
    ): ImmutableList<ClassFilterItem> {
        val others = classes.filter { it.schoolClass.id != schoolClass.id }
        val ordered = others.filterNot { it.schoolClass.archived } + others.filter { it.schoolClass.archived }
        val allClasses = ClassFilterItem(classId = null, name = "", isArchived = false, count = pool.size, isSelected = chosen == null)
        return (
            persistentListOf(allClasses) + ordered.map { summary ->
                ClassFilterItem(
                    classId = summary.schoolClass.id,
                    name = summary.schoolClass.name,
                    isArchived = summary.schoolClass.archived,
                    count = inClass(pool, summary).size,
                    isSelected = summary.schoolClass.id == chosen?.schoolClass?.id,
                )
            }
            ).toImmutableList()
    }

    private fun selectAllOf(chosen: ClassSummary, candidates: List<CandidateItem>): SelectAllItem = SelectAllItem(
        className = chosen.schoolClass.name,
        count = candidates.size,
        isChecked = candidates.all { it.isSelected },
    )

    private fun emptyOf(candidates: List<CandidateItem>, query: String): OtherClassesEmpty? = when {
        candidates.isNotEmpty() -> null
        query.isNotBlank() -> OtherClassesEmpty.NoMatch(query.trim())
        else -> OtherClassesEmpty.EveryoneAlreadyIn
    }
}
