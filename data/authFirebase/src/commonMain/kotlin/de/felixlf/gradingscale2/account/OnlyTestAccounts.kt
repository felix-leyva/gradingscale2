package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.BuildResources
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.collections.immutable.toImmutableSet

/** The service itself in production. All four `provideAccountService` functions end with it. */
internal fun AccountService.onlyTestAccounts(
    isDevelopment: Boolean = BuildConfigs.IS_DEVELOPMENT,
    testAccounts: String = BuildResources.TEST_ACCOUNTS,
): AccountService = if (isDevelopment) TestAccountsOnly(this, testAccountsIn(testAccounts)) else this

/** Read as `firebase/review/environment.mjs` reads the same line, so that an app and a script agree on every account. */
private fun testAccountsIn(list: String) =
    list.split(',').map(::testAccountName).filter(String::isNotEmpty).toImmutableSet()

/** Only an address is the same in capitals; a uid is not. */
internal fun testAccountName(entry: String): String = entry.trim().let { if ('@' in it) it.lowercase() else it }
