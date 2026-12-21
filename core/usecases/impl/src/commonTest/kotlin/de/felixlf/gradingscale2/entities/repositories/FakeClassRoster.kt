package de.felixlf.gradingscale2.entities.repositories

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** The AC-4 roster rules for the fakes: same behaviour as RosterSyncSql / RosterStoreMutations, kept deliberately small. */
internal object FakeClassRoster {
    fun join(snapshot: FakeRubricSnapshot, evaluation: Evaluation): Evaluation {
        val studentsById = snapshot.students.associateBy { it.id }
        val className = snapshot.classes.firstOrNull { it.id == evaluation.classId }?.name ?: evaluation.className
        val roster = evaluation.students.map { entry -> entry.copy(student = studentsById[entry.student.id] ?: entry.student) }
        return evaluation.copy(className = className, students = roster.toPersistentList())
    }

    fun rosterOf(snapshot: FakeRubricSnapshot, schoolClass: SchoolClass) = schoolClass.studentIds
        .map { id -> RosterStudent(snapshot.students.firstOrNull { it.id == id } ?: Student(id, "")) }
        .toPersistentList()

    fun sync(snapshot: FakeRubricSnapshot, classId: String, added: Collection<String>, removed: Collection<String>): FakeRubricSnapshot {
        val evaluations = snapshot.evaluations.map { evaluation ->
            if (evaluation.classId != classId) {
                evaluation
            } else {
                val kept = evaluation.students.mapNotNull { entry ->
                    val id = entry.student.id
                    when {
                        id in added -> entry.copy(leftClass = false)
                        id !in removed -> entry
                        snapshot.grades.any { it.evaluationId == evaluation.id && it.studentId == id } -> entry.copy(leftClass = true)
                        else -> null
                    }
                }
                val presentIds = kept.map { it.student.id }.toSet()
                val appended = added.filterNot { it in presentIds }.map { RosterStudent(Student(it, "")) }
                evaluation.copy(students = (kept + appended).toPersistentList())
            }
        }
        return snapshot.copy(evaluations = evaluations.toImmutableList())
    }
}
