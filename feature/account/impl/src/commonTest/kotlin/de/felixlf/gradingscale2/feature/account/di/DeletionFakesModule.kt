package de.felixlf.gradingscale2.feature.account.di

import arrow.core.right
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountDeletionDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.usecases.account.AskWhetherAccountIsGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ConfirmAccountGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountUseCase
import de.felixlf.gradingscale2.entities.usecases.account.FinishLocalDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import org.koin.dsl.module

internal fun deletionFakesModule(fakes: DeletionFakes) = module {
    single<AccountDeletionServer> { fakes.server(isConfigured = true) }
    single<AccountShares> { fakes.accountShares }
    single<AccountDeletionDao> { FakeAccountDeletionDao() }
    single<LocalDataDao> { FakeLocalDataDao() }
    single<ResumeDeletionUseCase> { fakes.resume }
    single<GetUnfinishedDeletionUseCase> { fakes.getUnfinished }
    single<GetDeletionOverviewUseCase> { fakes.getOverview }
    single<DeleteAccountUseCase> { fakes.delete }
    single<FinishLocalDeletionUseCase> { fakes.finishLocal }
    single<CancelDeletionUseCase> { fakes.cancel }
    single<ConfirmAccountGoneUseCase> { fakes.confirmGone }
    single<SignOutUseCase> { fakes.signOut }
    single<AskWhetherAccountIsGoneUseCase> { AskWhetherAccountIsGoneUseCase { LoginState.Unclear } }
    single<SignOutOfDeviceUseCase> { SignOutOfDeviceUseCase { SignOutResult.Done.right() } }
}
