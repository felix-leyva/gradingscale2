package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Classes and their membership; every membership write also syncs the rosters of the class's evaluations. All writes
 * here share one in-process lock (OQ-9). StudentDao.deleteStudent / restoreStudent change memberships outside it; that
 * residual race with a concurrent class write is accepted.
 */
internal interface SchoolClassRepository {
    fun getAllClasses(): Flow<ImmutableList<SchoolClass>>

    fun getClassById(id: String): Flow<SchoolClass?>

    /** Writes [schoolClass] as given (membership becomes exactly its studentIds), under the same lock as [updateClass]. */
    suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit>

    /**
     * Read-modify-write under one lock: upsertClass syncs the membership to exactly studentIds, so an inline rename (one
     * write per keystroke) racing an add would otherwise drop the new member and its roster rows. Reads the stored class
     * with ReadCap, applies [transform], writes only if the result differs. Some(before/after) for undo payloads; None
     * for an unknown class, a timed-out read or a refused write.
     */
    suspend fun updateClass(
        classId: String,
        newStudents: Collection<Student>,
        transform: (SchoolClass) -> SchoolClass,
    ): Option<ClassUpdate>

    /** Reads (ReadCap) and deletes the class under the lock; Some(the deleted class), None when missing or refused. */
    suspend fun deleteClass(classId: String): Option<SchoolClass>
}
