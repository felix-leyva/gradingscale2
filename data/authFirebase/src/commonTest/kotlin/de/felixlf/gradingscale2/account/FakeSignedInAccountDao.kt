package de.felixlf.gradingscale2.account

import arrow.core.None
import arrow.core.Option
import arrow.core.some
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import de.felixlf.gradingscale2.entities.models.account.Account
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeSignedInAccountDao : SignedInAccountDao {
    private val stored = MutableStateFlow<Account?>(null)
    var failsToWrite = false

    /** Runs before each write, to change something while the writer waits. */
    var onWrite: () -> Unit = {}
    var writes = 0
        private set

    val account: Account? get() = stored.value

    override fun getSignedInAccount(): Flow<Account?> = stored

    override suspend fun setSignedInAccount(account: Account?): Option<Unit> {
        onWrite()
        if (failsToWrite) return None
        writes++
        stored.value = account
        return Unit.some()
    }
}
