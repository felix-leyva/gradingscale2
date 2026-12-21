package de.felixlf.gradingscale2.daosimpl

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStore
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Membership and roster sync happen in one RubricStore.update, so no snapshot shows them disagreeing. */
internal class SchoolClassDaoStoreImpl(
    private val rubricStore: RubricStore,
) : SchoolClassDao {
    override fun getAllClasses(): Flow<ImmutableList<SchoolClass>> =
        rubricStore.data
            .map { it.classes }
            .distinctUntilChanged()

    override fun getClassById(id: String): Flow<SchoolClass?> =
        rubricStore.data
            .map { data -> data.classes.firstOrNull { it.id == id } }
            .distinctUntilChanged()

    override suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit> =
        rubricStore.update { current -> SchoolClassStoreMutations.upsertClass(current, schoolClass, newStudents) }

    override suspend fun deleteClass(classId: String): Option<Unit> =
        rubricStore.update { current -> SchoolClassStoreMutations.deleteClass(current, classId) }
}
