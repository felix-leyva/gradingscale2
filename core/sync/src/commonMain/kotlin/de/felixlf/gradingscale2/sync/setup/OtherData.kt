package de.felixlf.gradingscale2.sync.setup

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.sync.OwnStore
import de.felixlf.gradingscale2.sync.UnchangedRows

/** The data of another account on this device. No request: the question comes before anything about the new one. */
internal class OtherData(private val store: SyncStore) {
    /** Null if the database cannot be read, or the data is not another account's. */
    suspend fun question(account: Account): SyncSetupQuestion.DataOfOtherAccount? {
        dropUnchangedRows()
        return store.transaction {
            val owner = state.read()
            owner.uid?.takeIf { it != account.uid }
                ?.let { SetupQuestions.otherData(it, owner.accountEmail, account, localData.unsentChanges()) }
        }.getOrNull()
    }

    /**
     * So that only real changes are counted as unsent. Needs no server, and if it fails the count is only too high.
     */
    suspend fun dropUnchangedRows() {
        val owner = store.transaction { state.read() }.getOrElse { return }
        val uid = owner.uid ?: return
        val deviceId = owner.deviceId ?: return
        UnchangedRows(OwnStore(uid, deviceId, store)).drop()
    }
}
