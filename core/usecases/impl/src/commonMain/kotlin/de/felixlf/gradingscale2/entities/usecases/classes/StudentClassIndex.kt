package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.rubric.NameOrder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Joins students with the classes they are in. Every list the class use cases return is sorted here with NameOrder
 * (stable, so exact namesakes stay oldest first when the input is in storage order, as in every evaluation), so "A–Z"
 * is defined once (OQ-3).
 */
internal object StudentClassIndex {
    private val studentsByName: Comparator<Student> = compareBy(NameOrder) { it.name }
    private val classesByName: Comparator<SchoolClass> = compareBy(NameOrder) { it.name }

    fun studentsWithClasses(students: ImmutableList<Student>, classes: ImmutableList<SchoolClass>): ImmutableList<StudentWithClasses> {
        val sortedClasses = sortedClasses(classes)
        return sortedStudents(students)
            .map { student -> StudentWithClasses(student, refsOf(student.id, sortedClasses)) }
            .toImmutableList()
    }

    fun classRefsOf(studentId: String, classes: ImmutableList<SchoolClass>): ImmutableList<ClassRef> = refsOf(
        studentId,
        sortedClasses(classes),
    )

    fun sortedStudents(students: ImmutableList<Student>): ImmutableList<Student> = students.sortedWith(studentsByName).toImmutableList()

    fun sortedClasses(classes: ImmutableList<SchoolClass>): ImmutableList<SchoolClass> = classes.sortedWith(classesByName).toImmutableList()

    private fun refsOf(studentId: String, sortedClasses: ImmutableList<SchoolClass>): ImmutableList<ClassRef> =
        sortedClasses
            .filter { studentId in it.studentIds }
            .map { ClassRef(id = it.id, name = it.name, archived = it.archived) }
            .toImmutableList()
}
