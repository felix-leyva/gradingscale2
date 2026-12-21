package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class SchoolClassRepositoryImpl(
    private val schoolClassDao: SchoolClassDao,
) : SchoolClassRepository {
    override fun getAllClasses(): Flow<ImmutableList<SchoolClass>> =
        schoolClassDao.getAllClasses()
            .retryTransientErrors("all classes")
            .distinctUntilChanged()

    override fun getClassById(id: String): Flow<SchoolClass?> =
        schoolClassDao.getClassById(id)
            .retryTransientErrors("class $id")
            .distinctUntilChanged()

    override suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit> =
        schoolClassDao.upsertClass(schoolClass, newStudents)

    override suspend fun deleteClass(classId: String): Option<Unit> = schoolClassDao.deleteClass(classId)
}
