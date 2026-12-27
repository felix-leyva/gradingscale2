package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import org.koin.dsl.module

/** Fails the test as soon as anything of accounts is asked for. */
internal val accountTripwires = module {
    single<AccountService> { error("AccountService was created") }
    single<SignInWindowEntry> { error("SignInWindowEntry was asked for") }
    single<AccountButtonEntry> { error("AccountButtonEntry was asked for") }
    single<AccountRailItemEntry> { error("AccountRailItemEntry was asked for") }
    single<SignInExpiredNoticeEntry> { error("SignInExpiredNoticeEntry was asked for") }
}
