package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.common.CallState

internal data class SignInUIState(
    val step: SignInStep = SignInStep.Loading,
    val email: String = "",
    override val isBusy: Boolean = false,
    val error: SignInError? = null,
    val notice: SignInNotice? = null,
    val canUseGoogle: Boolean = false,
    val canAddGoogle: Boolean = false,
    val canDeleteAccount: Boolean = false,
    /** "What sync changed" has lines. The signed-in step then leads there, until the account panel (#121) does. */
    val hasSyncChanges: Boolean = false,
    override val browserCode: String? = null,
) : CallState
