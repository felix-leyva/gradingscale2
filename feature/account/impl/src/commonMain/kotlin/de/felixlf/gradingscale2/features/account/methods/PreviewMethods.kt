package de.felixlf.gradingscale2.features.account.methods

import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsStep
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIState
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.persistentListOf

internal val previewMethods = SignInMethodsUIState(
    step = SignInMethodsStep.List,
    address = "felix@example.com",
    methods = persistentListOf(SignInMethod(AccountProvider.Google, "felix@example.com")),
    canSignInWithGoogle = true,
    canAddGoogle = true,
)

internal val previewBothMethods = previewMethods.copy(
    methods = persistentListOf(
        SignInMethod(AccountProvider.Google, "felix@example.com"),
        SignInMethod(AccountProvider.Password, "felix@example.com"),
    ),
)
