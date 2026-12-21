package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Delegates to a real fake DAO, but can hold the next upsertClass until [release] (to interleave two writes) and can
 * make class reads never answer (to prove the ReadCap).
 */
internal class GatedSchoolClassDao(
    private val delegate: SchoolClassDao,
) : SchoolClassDao by delegate {
    private var gate: CompletableDeferred<Unit>? = null
    private var holdNext = false
    var readsHang = false

    fun holdNextWrite() {
        holdNext = true
        gate = CompletableDeferred()
    }

    fun release() {
        gate?.complete(Unit)
    }

    override fun getClassById(id: String): Flow<SchoolClass?> = if (readsHang) flow { awaitCancellation() } else delegate.getClassById(id)

    override suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit> {
        if (holdNext) {
            holdNext = false
            gate?.await()
        }
        return delegate.upsertClass(schoolClass, newStudents)
    }
}
