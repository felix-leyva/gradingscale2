package de.felixlf.gradingscale2.entities.features.classes.common

import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.ClassEvaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/**
 * The canvas data in miniature: 9b (Jonas, Mia; used by one evaluation), Spanish club (Mia, Sofia), archived 8b (Mia)
 * and Lena in no class. Ids equal the short names so assertions stay readable.
 */
internal object ClassesTestFixtures {
    val jonas = Student("jonas", "Jonas Weber")
    val mia = Student("mia", "Mia Koch")
    val sofia = Student("sofia", "Sofia Wolf")
    val lena = Student("lena", "Lena Hoffmann")

    val archived8b = SchoolClass("8b", "8b", archived = true, studentIds = persistentListOf("mia"))
    val nineB = SchoolClass("9b", "9b", studentIds = persistentListOf("jonas", "mia"))
    val club = SchoolClass("club", "Spanish club", studentIds = persistentListOf("mia", "sofia"))

    val classes: List<SchoolClass> = listOf(archived8b, nineB, club)

    fun withClasses(student: Student, classes: List<SchoolClass> = ClassesTestFixtures.classes): StudentWithClasses =
        StudentWithClasses(
            student = student,
            classes = classes.filter { student.id in it.studentIds }.map { ClassRef(it.id, it.name, it.archived) }.toImmutableList(),
        )

    /** All students A–Z, as GetStudentsUseCase returns them. */
    fun students(vararg extra: Student, classes: List<SchoolClass> = ClassesTestFixtures.classes): ImmutableList<StudentWithClasses> =
        (listOf(jonas, lena, mia, sofia) + extra).sortedBy { it.name }.map { withClasses(it, classes) }.toImmutableList()

    val oralExam = ClassEvaluation(
        evaluation = Evaluation(id = "e1", rubricId = "r1", name = "Spanish oral exam", classId = "9b"),
        rubricName = "Oral exam, year 9",
        completedCount = 4,
    )

    fun details(
        schoolClass: SchoolClass = nineB,
        evaluations: List<ClassEvaluation> = listOf(oralExam),
        classes: List<SchoolClass> = ClassesTestFixtures.classes,
    ): ClassDetails = ClassDetails(
        schoolClass = schoolClass,
        members = listOf(
            jonas,
            mia,
            sofia,
            lena,
        ).filter { it.id in schoolClass.studentIds }.map { withClasses(it, classes) }.toImmutableList(),
        evaluations = evaluations.toImmutableList(),
    )

    fun summary(schoolClass: SchoolClass, evaluationCount: Int = 0): ClassSummary = ClassSummary(
        schoolClass = schoolClass,
        students = listOf(jonas, mia, sofia, lena).filter { it.id in schoolClass.studentIds }.sortedBy { it.name }.toImmutableList(),
        evaluationCount = evaluationCount,
    )

    /** GetClassesUseCase order: A–Z by name, archived mixed in (the builders split them). */
    fun summaries(classes: List<SchoolClass> = ClassesTestFixtures.classes): ImmutableList<ClassSummary> =
        classes.sortedBy { it.name }.map { summary(it, evaluationCount = if (it.id == "9b") 1 else 0) }.toImmutableList()

    fun SchoolClass.withMembers(vararg ids: String): SchoolClass = copy(studentIds = ids.toList().toPersistentList())

    // Add students (#47): the board-63 world. 9b (Jonas, Mia) is the open class; 9a (Clara, Sofia, David); Spanish club
    // (Clara, Sofia, Tim, Mia); archived "8b · 2025/26" (Emre, Mia); Lena in no class.
    val clara = Student("clara", "Clara Neumann")
    val david = Student("david", "David Fischer")
    val emre = Student("emre", "Emre Yilmaz")
    val tim = Student("tim", "Tim Krüger")
    val nineA = SchoolClass("9a", "9a", studentIds = persistentListOf("clara", "sofia", "david"))
    val addClub = SchoolClass("club", "Spanish club", studentIds = persistentListOf("clara", "sofia", "tim", "mia"))
    val add8b = SchoolClass("8b", "8b · 2025/26", archived = true, studentIds = persistentListOf("emre", "mia"))
    val addWorldClasses: List<SchoolClass> = listOf(add8b, nineA, nineB, addClub)

    /** GetStudentsUseCase order (A–Z): Clara, David, Emre, Jonas, Lena, Mia, Sofia, Tim. */
    fun addWorldStudents(
        vararg extra: Student,
        classes: List<SchoolClass> = addWorldClasses,
    ): ImmutableList<StudentWithClasses> =
        (listOf(clara, david, emre, jonas, lena, mia, sofia, tim) + extra).sortedBy { it.name }.map {
            withClasses(
                it,
                classes,
            )
        }.toImmutableList()

    /** GetClassesUseCase order (A–Z): the archived "8b · 2025/26" comes first, so "archived last" is the builder's work. */
    fun addWorldSummaries(classes: List<SchoolClass> = addWorldClasses): ImmutableList<ClassSummary> =
        classes.sortedBy { it.name }.map { summary(it) }.toImmutableList()

    /** The canvas paste of boards 54 / 62 / 68. */
    const val BOARD_PASTE = "Nina Hartmann\nOle Peters\nSofia Wolf\nJonas Weber"
}
