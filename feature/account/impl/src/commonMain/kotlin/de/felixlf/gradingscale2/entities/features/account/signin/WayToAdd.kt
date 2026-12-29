package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsEntry
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.network.AccountService

/**
 * What the teacher still has to add after signing in the existing [way] from [SignInStep.AlreadyHasAccount]. Null if
 * there is nothing: an account which has a password already, or a device that cannot add Google.
 */
internal suspend fun AccountService.wayToAdd(way: ExistingWay): SignInMethodsEntry? = when (way) {
    // Signed in with Google. An unreadable list adds nothing: "Ways to sign in" offers it later.
    ExistingWay.GoogleOrPassword -> SignInMethodsEntry.AddPassword.takeIf {
        signInMethods().getOrNull()?.none { it.provider == AccountProvider.Password } == true
    }
    ExistingWay.Password -> SignInMethodsEntry.AddGoogle.takeIf { canAddGoogle }
}
