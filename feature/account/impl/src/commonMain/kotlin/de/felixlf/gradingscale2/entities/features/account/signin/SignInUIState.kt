package de.felixlf.gradingscale2.entities.features.account.signin

internal data class SignInUIState(
    val step: SignInStep = SignInStep.Loading,
    val email: String = "",
    val isBusy: Boolean = false,
    val error: SignInError? = null,
    val notice: SignInNotice? = null,
    val canUseGoogle: Boolean = false,
    /** Not null while a sign-in waits for the browser (desktop); the window then shows only that. */
    val browserCode: String? = null,
)
