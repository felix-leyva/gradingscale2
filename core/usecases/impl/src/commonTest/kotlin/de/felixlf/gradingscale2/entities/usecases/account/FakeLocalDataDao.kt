package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** The data of a device as far as a deletion sees it: how many classes, whose, the mark of a removal, and old copies outside. */
internal class FakeLocalDataDao : LocalDataDao {
    var classes = 3
    var syncedUid: String? = null
    private val mark = MutableStateFlow<String?>(null)
    var removedFor: String? by mark::value
    var fails = false
    var hasOldCopies = true
    var oldCopiesFail = false

    val unsent = MutableStateFlow(0)
    var unsentFails = false
    var isOldDataUnimported = false
    var oldDataFails = false

    /** Set by a removal at a sign-out, until [endSignOutRemoval] has removed the old copies. */
    var hasSignOutCopiesLeft = false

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

    override fun observeRemoval(uid: String): Flow<Option<Boolean>> = mark.map { written { it == uid } }

    override suspend fun endRemoval(uid: String): Option<Boolean> = when {
        fails -> None
        removedFor != uid -> Some(false)
        oldCopiesFail -> None
        else -> Some(true).also { hasOldCopies = false }
    }

    override suspend fun forgetRemoval(): Option<Unit> = written { removedFor = null }

    override fun observeUnsentChanges(): Flow<Int> = unsent.map {
        check(!unsentFails)
        if (syncedUid == null) 0 else it
    }

    override suspend fun hasUnimportedOldData(): Option<Boolean> = if (oldDataFails) None else written { isOldDataUnimported }

    override suspend fun removeAfterSignOut(
        uid: String,
        confirmedUnsent: Int,
        losesOldData: Boolean,
    ): Option<SignedOutRemoval> = written {
        if (syncedUid != uid || unsent.value > confirmedUnsent) return@written SignedOutRemoval.Refused
        if (isOldDataUnimported && !losesOldData) return@written SignedOutRemoval.Refused
        classes = 0
        syncedUid = null
        unsent.value = 0
        hasSignOutCopiesLeft = true
        onRemoved()
        SignedOutRemoval.Removed
    }

    override suspend fun endSignOutRemoval(): Option<Unit> = when {
        fails -> None
        !hasSignOutCopiesLeft -> Some(Unit)
        oldCopiesFail -> None
        else -> Some(Unit).also {
            hasSignOutCopiesLeft = false
            hasOldCopies = false
        }
    }

    private fun <T> written(block: () -> T): Option<T> = if (fails) None else Some(block())
}
