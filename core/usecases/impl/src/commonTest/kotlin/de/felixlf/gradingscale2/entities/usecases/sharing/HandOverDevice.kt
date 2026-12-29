package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.store.FirstSyncMarks
import de.felixlf.gradingscale2.entities.sync.store.SetupCount
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import de.felixlf.gradingscale2.entities.usecases.account.DeletionRecord
import de.felixlf.gradingscale2.entities.usecases.account.FakeAccountDeletionDao
import de.felixlf.gradingscale2.entities.usecases.account.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.usecases.account.OnlineWorld
import de.felixlf.gradingscale2.sync.fake.FakeAccountDeletionServer
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.FakeNetwork
import de.felixlf.gradingscale2.sync.fake.unsignedIdToken
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

/** A device of [TEACHER], whose data is not yet anybody's and who is signed out. */
internal class HandOverDevice(isAvailable: Boolean = true) {
    val online = OnlineWorld()
    val session = MutableStateFlow<AccountSession>(AccountSession.SignedOut)
    val owner = MutableStateFlow(SyncOwner(uid = null, deviceId = null))
    val recordDao = FakeAccountDeletionDao()
    val localData = FakeLocalDataDao()
    val network = FakeNetwork()
    val shares = FakeAnonymousShares()
    val networkReturns = MutableSharedFlow<Unit>()
    val isVisible = MutableStateFlow(true)

    /** How often the owner cannot be read at first. */
    var ownerFailures = 0

    private val accounts = object : AccountService by FakeAccountService.signedIn("unused") {
        override val session = this@HandOverDevice.session

        override suspend fun idToken(forceRefresh: Boolean) = (session.value as AccountSession.SignedIn).account.uid.let {
            AccountIdToken(it, unsignedIdToken(it, "password", emailVerified = true)).right()
        }
    }
    private val feed = object : SyncFeed {
        override fun owner(): Flow<SyncOwner> = flow {
            check(ownerFailures-- <= 0) { "disk" }
            owner.collect { emit(it) }
        }

        override fun queue(): Flow<SyncQueue> = emptyFlow()

        override fun sendWrites(): Flow<Unit> = emptyFlow()

        override fun firstSync(): Flow<FirstSyncMarks> = emptyFlow()

        override fun setupCounts(): Flow<ImmutableList<SetupCount>> = emptyFlow()
    }
    private val visibility = object : AppVisibility {
        override val isVisible = this@HandOverDevice.isVisible
        override val runsWhileHidden = false
    }
    val record = DeletionRecord(recordDao)

    val step = HandOverStep(record, localData, accounts, feed, FakeAccountDeletionServer(online.server, accounts, network), shares)

    val sut = HandOverSharesUseCaseImpl(
        SharingAvailability(isAvailable),
        accounts,
        feed,
        { networkReturns },
        visibility,
        step,
    )

    fun signIn(uid: String = TEACHER, isConfirmed: Boolean = true, provider: AccountProvider = AccountProvider.Password) {
        val account = Account(uid, "$uid@school.org", provider, isConfirmed)
        session.value = AccountSession.SignedIn(account, survivesRestart = true)
    }

    fun dataBelongsTo(uid: String?) {
        owner.value = SyncOwner(uid, deviceId = uid?.let { "device" })
    }

    companion object {
        const val TEACHER = "teacher-a"
        const val OTHER = "teacher-b"
    }
}
