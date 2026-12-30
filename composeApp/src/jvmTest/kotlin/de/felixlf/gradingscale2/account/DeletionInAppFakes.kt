package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedByAccount
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.usecases.account.AskWhetherAccountIsGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ConfirmAccountGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeletionOverview
import de.felixlf.gradingscale2.entities.usecases.account.FinishLocalDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import de.felixlf.gradingscale2.entities.usecases.account.WatchAccountDeletedElsewhereUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.koin.dsl.module

/** A deletion that always works, around one stored [record]. */
internal class DeletionInAppFakes(private val accounts: AccountService) {
    val record = MutableStateFlow<PendingAccountDeletion?>(null)

    /** The answers given to "keep or remove". */
    val finished = mutableListOf<Boolean>()

    /** What the app looks like in the moment in which the data goes. */
    var onFinishLocal: () -> Unit = {}

    private val server = object : AccountDeletionServer {
        override val isConfigured = true
        override suspend fun isMarked(uid: String): Either<TransportError, Boolean> = error("not used")
        override suspend fun mark(uid: String): Either<TransportError, Unit> = error("not used")
        override suspend fun deleteData(uid: String): Either<TransportError, Unit> = error("not used")
    }

    private val shares = object : AccountShares {
        override val isConfigured = false
        override suspend fun list(uid: String): Either<SharingError, SharedByAccount> = error("not used")
        override suspend fun stop(uid: String, id: ShareId): Either<SharingError, Unit> = error("not used")
        override suspend fun retireSharer(uid: String): Either<SharingError, Unit> = error("not used")
    }

    private val dao = object : AccountDeletionDao {
        override fun getPendingDeletion() = record
        override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> = Some(Unit).also { record.value = pending }
    }

    private suspend fun finishLocal(removes: Boolean): LocalDeletionResult {
        onFinishLocal()
        finished += removes
        record.value = null
        return LocalDeletionResult.Done
    }

    val module = module {
        single<AccountDeletionServer> { server }
        single<AccountShares> { shares }
        single<AccountDeletionDao> { dao }
        single<LocalDataDao> { RemovalMarkFake() }
        single { ResumeDeletionUseCase {} }
        single { HandOverSharesUseCase {} }
        single { WatchAccountDeletedElsewhereUseCase { emptyFlow() } }
        single { AskWhetherAccountIsGoneUseCase { LoginState.Unclear } }
        single {
            GetUnfinishedDeletionUseCase {
                record.value?.takeIf { it.stage == AccountDeletionStage.Local }?.let { UnfinishedDeletion.LocalData(it.uid) }
            }
        }
        single {
            GetDeletionOverviewUseCase {
                Some(DeletionOverview(LocalDataOverview(1, 1, 0, 0, syncedUid = null), ownScales = 0, LocalDataOwner.NoAccount))
            }
        }
        single {
            DeleteAccountUseCase { removes, _, _ ->
                val account = (accounts.session.value as AccountSession.SignedIn).account
                record.value = PendingAccountDeletion(account.uid, removes, AccountDeletionStage.Local)
                accounts.signOut()
                Unit.right()
            }
        }
        single { FinishLocalDeletionUseCase(::finishLocal) }
        single { CancelDeletionUseCase { CancelDeletionResult.Unknown } }
        single { ConfirmAccountGoneUseCase { Some(Unit) } }
        single { SignOutUseCase { accounts.signOut() } }
        single { SignOutOfDeviceUseCase { accounts.signOut().map { SignOutResult.Done }.mapLeft(SignOutProblem::NotSignedOut) } }
    }
}
