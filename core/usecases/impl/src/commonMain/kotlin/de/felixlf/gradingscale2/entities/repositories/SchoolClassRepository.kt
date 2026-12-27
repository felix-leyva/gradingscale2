package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Classes and their membership; every membership write also syncs the rosters of the class's evaluations. A stored class
 * is changed only by single commands, never by writing back a list that was read before (#114). All writes here share one
 * in-process lock (OQ-9), so [deleteClass] returns what it deleted. StudentDao.deleteStudent / restoreStudent change
 * memberships outside it; that residual race with a concurrent class write is accepted.
 */
internal interface SchoolClassRepository {
    fun getAllClasses(): Flow<ImmutableList<SchoolClass>>

    fun getClassById(id: String): Flow<SchoolClass?>

    /** For a new class only: membership becomes exactly [schoolClass]'s studentIds. */
    suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit>

    /** See [de.felixlf.gradingscale2.entities.daos.SchoolClassDao.restoreClass]. */
    suspend fun restoreClass(schoolClass: SchoolClass): Option<Unit>

    /** See [de.felixlf.gradingscale2.entities.daos.SchoolClassDao.addMembers]. */
    suspend fun addMembers(
        classId: String,
        studentIds: Collection<String>,
        newStudents: Collection<Student>,
    ): Option<ImmutableList<String>>

    suspend fun removeMembers(classId: String, studentIds: Collection<String>): Option<ImmutableList<String>>

    suspend fun renameClass(classId: String, name: String): Option<Unit>

    suspend fun setClassArchived(classId: String, archived: Boolean): Option<Unit>

    /** Reads (ReadCap) and deletes the class under the lock; Some(the deleted class), None when missing or refused. */
    suspend fun deleteClass(classId: String): Option<SchoolClass>
}
