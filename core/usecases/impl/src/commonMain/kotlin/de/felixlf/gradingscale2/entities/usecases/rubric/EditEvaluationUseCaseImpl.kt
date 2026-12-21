package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Transitional bridge until #22: the old per-evaluation edits are mapped onto class operations, each as exactly one
 * atomic DAO write. An edit that changes nothing (or targets a student who is already gone) writes nothing. Class
 * membership writes go through SchoolClassRepository.updateClass (its lock and ReadCap); the evaluation read keeps
 * READ_TIMEOUT_MILLIS, and RemoveStudent / Rename stay unlocked single DAO transactions until #22.
 */
internal class EditEvaluationUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val studentRepository: StudentRepository,
    private val schoolClassRepository: SchoolClassRepository,
    private val idGenerator: RubricIdGenerator,
) : EditEvaluationUseCase {
    override suspend fun invoke(evaluationId: String, edit: EvaluationEdit): Option<Unit> = option {
        val stored = ensureNotNull(readCapped(evaluationRepository.getEvaluationById(evaluationId)))
        when (edit) {
            is EvaluationEdit.Rename -> rename(stored, edit).bind()
            is EvaluationEdit.AddStudents -> addStudents(stored, edit).bind()
            is EvaluationEdit.RenameStudent -> renameStudent(stored, edit).bind()
            is EvaluationEdit.RemoveStudent -> removeStudent(stored, edit).bind()
            is EvaluationEdit.RestoreStudent -> restoreStudent(stored, edit).bind()
        }
    }

    private suspend fun rename(stored: Evaluation, edit: EvaluationEdit.Rename): Option<Unit> {
        val name = edit.name.trim()
        val className = edit.groupName.trim()
        if (name == stored.name && className == stored.className) return Some(Unit)
        return evaluationRepository.updateDetails(stored.id, name, className)
    }

    /** Through updateClass, so a concurrent class write (inline rename, another add) cannot drop these members. */
    private suspend fun addStudents(stored: Evaluation, edit: EvaluationEdit.AddStudents): Option<Unit> {
        if (edit.names.isEmpty()) return Some(Unit)
        // Ids come from the generator, never from UI code: they key memberships, rosters and grades.
        val newStudents = edit.names.map { name -> Student(id = idGenerator(), name = name) }
        val newIds = newStudents.map { it.id }
        return schoolClassRepository.updateClass(stored.classId, newStudents) { schoolClass ->
            schoolClass.copy(studentIds = schoolClass.studentIds.addAll(newIds))
        }.map {}
    }

    private suspend fun renameStudent(stored: Evaluation, edit: EvaluationEdit.RenameStudent): Option<Unit> {
        val student = stored.students.firstOrNull { it.student.id == edit.studentId }?.student ?: return Some(Unit)
        val name = edit.name.trim()
        if (name == student.name) return Some(Unit)
        return studentRepository.upsertStudents(listOf(student.copy(name = name)))
    }

    private suspend fun removeStudent(stored: Evaluation, edit: EvaluationEdit.RemoveStudent): Option<Unit> {
        if (stored.students.none { it.student.id == edit.studentId }) return Some(Unit)
        return evaluationRepository.removeRosterStudent(stored.id, edit.studentId)
    }

    /** Appended to the class (and so to every evaluation of it); the old index is ignored because classes own order. */
    private suspend fun restoreStudent(stored: Evaluation, edit: EvaluationEdit.RestoreStudent): Option<Unit> =
        schoolClassRepository.updateClass(stored.classId, emptyList()) { schoolClass ->
            if (edit.student.id in schoolClass.studentIds) {
                schoolClass
            } else {
                schoolClass.copy(studentIds = schoolClass.studentIds.add(edit.student.id))
            }
        }.map {}

    /** The repositories retry transient read errors forever; the cap turns a read that never answers into None. */
    private suspend fun <T> readCapped(source: Flow<T>): T? =
        withTimeoutOrNull(EditEvaluationUseCase.READ_TIMEOUT_MILLIS) { source.first() }
}
