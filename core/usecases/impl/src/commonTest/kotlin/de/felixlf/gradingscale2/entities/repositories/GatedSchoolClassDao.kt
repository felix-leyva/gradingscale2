package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * Delegates to a real fake DAO, but can hold the next write until [release] (to interleave two writes), can make class
 * reads never answer (to prove the ReadCap) and can answer them with an outdated class ([staleRead], to prove that no
 * write relies on what was read).
 */
internal class GatedSchoolClassDao(
    private val delegate: SchoolClassDao,
) : SchoolClassDao by delegate {
    private var gate: CompletableDeferred<Unit>? = null
    private var holdNext = false
    var readsHang = false
    var staleRead: SchoolClass? = null

    fun holdNextWrite() {
        holdNext = true
        gate = CompletableDeferred()
    }

    fun release() {
        gate?.complete(Unit)
    }

    override fun getClassById(id: String): Flow<SchoolClass?> = when {
        readsHang -> flow { awaitCancellation() }
        staleRead?.id == id -> flowOf(staleRead)
        else -> delegate.getClassById(id)
    }

    override suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit> {
        passGate()
        return delegate.upsertClass(schoolClass, newStudents)
    }

    override suspend fun restoreClass(schoolClass: SchoolClass): Option<Unit> {
        passGate()
        return delegate.restoreClass(schoolClass)
    }

    override suspend fun addMembers(
        classId: String,
        studentIds: Collection<String>,
        newStudents: Collection<Student>,
    ): Option<ImmutableList<String>> {
        passGate()
        return delegate.addMembers(classId, studentIds, newStudents)
    }

    override suspend fun removeMembers(classId: String, studentIds: Collection<String>): Option<ImmutableList<String>> {
        passGate()
        return delegate.removeMembers(classId, studentIds)
    }

    override suspend fun renameClass(classId: String, name: String): Option<Unit> {
        passGate()
        return delegate.renameClass(classId, name)
    }

    override suspend fun setClassArchived(classId: String, archived: Boolean): Option<Unit> {
        passGate()
        return delegate.setClassArchived(classId, archived)
    }

    private suspend fun passGate() {
        if (!holdNext) return
        holdNext = false
        gate?.await()
    }
}
