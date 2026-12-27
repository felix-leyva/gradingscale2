package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult

/** The database of a device as far as a deletion sees it: how many classes, whose, and the mark of a removal. */
internal class FakeLocalDataDao : LocalDataDao {
    var classes = 3
    var syncedUid: String? = null
    var removedFor: String? = null
    var fails = false

    /** What the removal also takes: the built-in scales and their flag. */
    var onRemoved: () -> Unit = {}

    override suspend fun getOverview(): Option<LocalDataOverview> =
        written { LocalDataOverview(rubrics = 1, classes = classes, students = 25, evaluations = 6, syncedUid = syncedUid) }

    override suspend fun leaveAccount(uid: String): Option<LocalDataResult> = written {
        if (syncedUid != null && syncedUid != uid) return@written LocalDataResult.OtherAccount
        syncedUid = null
        LocalDataResult.Done
    }

    override suspend fun removeAll(uid: String): Option<LocalDataResult> = written {
        if (removedFor == uid) return@written LocalDataResult.Done
        if (syncedUid != null && syncedUid != uid) return@written LocalDataResult.OtherAccount
        classes = 0
        syncedUid = null
        removedFor = uid
        onRemoved()
        LocalDataResult.Done
    }

    override suspend fun endRemoval(uid: String): Option<Boolean> = written { removedFor == uid }

    override suspend fun forgetRemoval(): Option<Unit> = written { removedFor = null }

    private fun <T> written(block: () -> T): Option<T> = if (fails) None else Some(block())
}
