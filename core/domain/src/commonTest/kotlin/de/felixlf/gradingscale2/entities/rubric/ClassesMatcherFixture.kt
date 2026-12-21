package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Plan §6 matcher fixture. Input order puts distractors before targets: o5 "Anna Becker" (free) is listed before the
 * member m2 with the same name. Class C has members m1 and m2. Expected rows were computed with a mirror of the canvas
 * reference logic (pasteRows) plus the NameOrder keys.
 */
object ClassesMatcherFixture {
    val archivedClass = ClassRef("class-old", "8b", archived = true)
    val spanishClub = ClassRef("class-club", "Spanish club", archived = false)
    val classA = ClassRef("class-9a", "9a", archived = false)
    val classC = ClassRef("class-c", "9b", archived = false)

    val o5 = StudentWithClasses(Student("o5", "Anna Becker"), persistentListOf(classA))
    val m1 = StudentWithClasses(Student("m1", "Jonas Weber"), persistentListOf(classC))
    val o1 = StudentWithClasses(Student("o1", "Sofia Wolf"), persistentListOf(archivedClass, classA, spanishClub))
    val o2 = StudentWithClasses(Student("o2", "Tim Krüger"), persistentListOf())
    val m2 = StudentWithClasses(Student("m2", "Anna Becker"), persistentListOf(classC))
    val o3 = StudentWithClasses(Student("o3", "Tim Krüger"), persistentListOf(classA))
    val o4 = StudentWithClasses(Student("o4", "Lena"), persistentListOf())

    val students = persistentListOf(o5, m1, o1, o2, m2, o3, o4)

    val schoolClass = SchoolClass(classC.id, classC.name, studentIds = persistentListOf("m1", "m2"))

    const val PASTE = "  sofia wolf \n\nJONAS WEBER\nTim Krüger\nTim Krüger\nTim Krüger\nNina\nNina\nBecker, Anna\nanna becker\r\nlena"

    fun student(id: String, name: String) = StudentWithClasses(Student(id, name), persistentListOf())

    fun studentsNamed(vararg names: String) = names.mapIndexed { index, name -> student("s$index", name) }.toImmutableList()
}
