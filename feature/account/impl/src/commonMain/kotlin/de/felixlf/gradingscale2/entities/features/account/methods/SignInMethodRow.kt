package de.felixlf.gradingscale2.entities.features.account.methods

import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** One provider as the list shows it. [email] is the address of an added way, if the provider tells it. */
internal data class SignInMethodRow(
    val provider: AccountProvider,
    val email: String?,
    val isAdded: Boolean,
    val canAdd: Boolean,
    val canRemove: Boolean,
)

/**
 * Google is listed where it can be used or is already added, Apple only if added, as it cannot be added yet. A way is
 * removable only if one that works on this device stays, so nobody locks themselves out of it here.
 */
internal fun signInMethodRows(
    methods: ImmutableList<SignInMethod>,
    canSignInWithGoogle: Boolean,
    canAddGoogle: Boolean,
): ImmutableList<SignInMethodRow> {
    val added = methods.associateBy { it.provider }
    val listed = listOfNotNull(
        AccountProvider.Google.takeIf { canSignInWithGoogle || it in added },
        AccountProvider.Apple.takeIf { it in added },
        AccountProvider.Password,
    )
    return listed.map { provider ->
        val isAdded = provider in added
        val othersUsableHere = added.keys.any {
            it != provider && (it == AccountProvider.Password || (it == AccountProvider.Google && canSignInWithGoogle))
        }
        SignInMethodRow(
            provider = provider,
            email = added[provider]?.email,
            isAdded = isAdded,
            canAdd = !isAdded && (provider == AccountProvider.Password || canAddGoogle),
            canRemove = isAdded && othersUsableHere,
        )
    }.toImmutableList()
}
