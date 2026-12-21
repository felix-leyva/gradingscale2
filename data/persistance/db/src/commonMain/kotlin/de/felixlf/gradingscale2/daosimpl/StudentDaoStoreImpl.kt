package de.felixlf.gradingscale2.daosimpl

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStore
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Each write is one RubricStore.update: atomic by construction, and the single new snapshot re-emits every flow. */
internal class StudentDaoStoreImpl(
    private val rubricStore: RubricStore,
) : StudentDao {
    override fun getAllStudents(): Flow<ImmutableList<Student>> =
        rubricStore.data
            .map { it.students }
            .distinctUntilChanged()

    override fun getStudentById(id: String): Flow<Student?> =
        rubricStore.data
            .map { data -> data.students.firstOrNull { it.id == id } }
            .distinctUntilChanged()

    override suspend fun upsertStudents(students: Collection<Student>): Option<Unit> =
        rubricStore.update { current -> StudentStoreMutations.upsertStudents(current, students) }

    /** updateWithResult: the snapshot comes from the same locked read as the delete, so Undo restores exactly that. */
    override suspend fun deleteStudent(studentId: String): Option<DeletedStudent> =
        rubricStore.updateWithResult { current -> StudentStoreMutations.deleteStudent(current, studentId) }

    override suspend fun restoreStudent(deleted: DeletedStudent): Option<Unit> =
        rubricStore.update { current -> StudentRestoreStoreMutations.restoreStudent(current, deleted) }
}
