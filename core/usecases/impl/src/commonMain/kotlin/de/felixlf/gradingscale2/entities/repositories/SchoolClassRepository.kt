package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** Classes and their membership; every membership write also syncs the rosters of the class's evaluations. */
internal interface SchoolClassRepository {
    fun getAllClasses(): Flow<ImmutableList<SchoolClass>>

    fun getClassById(id: String): Flow<SchoolClass?>

    suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit>

    suspend fun deleteClass(classId: String): Option<Unit>
}
