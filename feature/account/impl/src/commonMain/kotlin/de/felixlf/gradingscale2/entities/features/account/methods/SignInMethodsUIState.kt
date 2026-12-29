package de.felixlf.gradingscale2.entities.features.account.methods

import de.felixlf.gradingscale2.entities.features.account.common.CallState
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** [address] is the account's, which a new password belongs to. */
internal data class SignInMethodsUIState(
    val step: SignInMethodsStep = SignInMethodsStep.Loading,
    val address: String = "",
    val methods: ImmutableList<SignInMethod> = persistentListOf(),
    val canSignInWithGoogle: Boolean = false,
    val canAddGoogle: Boolean = false,
    override val isBusy: Boolean = false,
    val error: SignInMethodsError? = null,
    val notice: SignInMethodsNotice? = null,
    override val browserCode: String? = null,
) : CallState {
    val rows: ImmutableList<SignInMethodRow> = signInMethodRows(methods, canSignInWithGoogle, canAddGoogle)
}
