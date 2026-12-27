package de.felixlf.gradingscale2.sharedprefs

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import de.felixlf.gradingscale2.entities.models.account.Account
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SignedInAccountDaoImpl(
    private val preferencesStore: PreferenceStore,
) : SignedInAccountDao {
    override fun getSignedInAccount(): Flow<Account?> = preferencesStore.updates.map { it?.signedInAccount?.toAccount() }

    override suspend fun setSignedInAccount(account: Account?): Option<Unit> = Option.catch {
        val stored = account?.let { StoredSignedInAccount(it.uid, it.email, it.provider.name, it.isEmailConfirmed) }
        preferencesStore.update { (it ?: AppPreferences.default).copy(signedInAccount = stored) }
    }
}
