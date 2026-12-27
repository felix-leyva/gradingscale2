package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.left
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.usecases.BuiltInGradeScaleSeederImpl
import de.felixlf.gradingscale2.entities.usecases.FakePreferencesRepository
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import de.felixlf.gradingscale2.sync.fake.FakeAccountDeletionServer
import de.felixlf.gradingscale2.sync.fake.FakeNetwork

/** What a device keeps when the app stops; [start] is a new process on it. */
internal class DeletionDevice(val online: OnlineWorld, uid: String? = TEACHER) {
    val signIn = FakeTeacherAccount.Storage(uid)
    val recordDao = FakeAccountDeletionDao()
    val localData = FakeLocalDataDao()
    val scales = FakeGradeScaleRepository().apply { builtInScalesCreated = true }
    val preferences = FakePreferencesRepository().apply { flow.value = "last-scale" }
    val network = FakeNetwork()

    /** Every request and every stage that was stored, in order. */
    val calls = mutableListOf<String>()

    /** What happens to the session while the online data is deleted. */
    var whileDeletingData: () -> Unit = {}

    init {
        localData.syncedUid = uid
        localData.onRemoved = {
            scales.reset()
            scales.builtInScalesCreated = false
        }
    }

    var record: PendingAccountDeletion?
        get() = recordDao.stored.value
        set(value) {
            recordDao.stored.value = value
        }

    fun has(stage: AccountDeletionStage, removes: Boolean = false, uid: String = TEACHER) = apply {
        record = PendingAccountDeletion(uid, removes, stage)
    }

    fun start(interruption: Interruption = Interruption.none, isConfigured: Boolean = true): App {
        val accounts = FakeTeacherAccount(signIn, online.logins, interruption, calls)
        val fakeServer = FakeAccountDeletionServer(online.server, accounts, network, isConfigured)
        return App(accounts, InterruptedServer(fakeServer, interruption), interruption)
    }

    inner class App(val accounts: FakeTeacherAccount, server: AccountDeletionServer, interruption: Interruption) {
        private val localDao = InterruptedLocalData(localData, interruption)
        val deletions = DeletionRecord(InterruptedRecord(interruption))
        private val local = LocalDeletionSteps(
            localDao,
            deletions,
            BuiltInGradeScaleSeederImpl(scales, MockGradeScalesGenerator(size = 2)),
            preferences,
            scales,
        )
        val delete = DeleteAccountUseCaseImpl(
            server,
            accounts,
            deletions,
            AccountDeletionSteps(server, accounts, deletions),
            localDao,
        )
        val finish = FinishLocalDeletionUseCaseImpl(deletions, local)
        val resume = ResumeDeletionUseCaseImpl(accounts, deletions, local)
        val unfinished = GetUnfinishedDeletionUseCaseImpl(server, accounts, deletions, localDao)
        val cancel = CancelDeletionUseCaseImpl(server, deletions)
        val confirmGone = ConfirmAccountGoneUseCaseImpl(accounts, deletions)
        val signOut = SignOutUseCaseImpl(accounts, deletions)
    }

    private inner class InterruptedRecord(private val interruption: Interruption) : AccountDeletionDao by recordDao {
        override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> {
            calls += "store ${pending?.stage}"
            return interruption.step(None) { recordDao.setPendingDeletion(pending) }
        }
    }

    private class InterruptedLocalData(
        private val delegate: LocalDataDao,
        private val interruption: Interruption,
    ) : LocalDataDao by delegate {
        override suspend fun leaveAccount(uid: String): Option<LocalDataResult> = interruption.step(None) { delegate.leaveAccount(uid) }

        override suspend fun removeAll(uid: String): Option<LocalDataResult> = interruption.step(None) { delegate.removeAll(uid) }

        override suspend fun forgetRemoval(): Option<Unit> = interruption.step(None) { delegate.forgetRemoval() }
    }

    private inner class InterruptedServer(
        private val delegate: AccountDeletionServer,
        private val interruption: Interruption,
    ) : AccountDeletionServer by delegate {
        override suspend fun isMarked(uid: String): Either<TransportError, Boolean> {
            calls += "isMarked"
            return delegate.isMarked(uid)
        }

        override suspend fun mark(uid: String): Either<TransportError, Unit> {
            calls += "mark"
            return interruption.step(TransportError.Unreachable.left()) { delegate.mark(uid) }
        }

        override suspend fun deleteData(uid: String): Either<TransportError, Unit> {
            calls += "deleteData"
            return interruption.step(TransportError.Unreachable.left()) { delegate.deleteData(uid) }.also { whileDeletingData() }
        }
    }

    companion object {
        const val TEACHER = "teacher-a"
        const val OTHER = "teacher-b"
    }
}
