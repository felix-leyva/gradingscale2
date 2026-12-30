package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss

internal sealed interface SignOutStep {
    /** Without [canRemove] a removal would end with the data still here, so there is nothing to choose. */
    data class Choice(val canRemove: Boolean, val removes: Boolean = false) : SignOutStep

    /** Nothing has happened yet. Removing goes on only after the teacher has agreed to exactly this [loss]. */
    data class MayLose(val loss: SignOutLoss) : SignOutStep

    /** Still signed in. The data can only be kept, because it may be the only copy. */
    data class OnlyKeep(val reason: OnlyKeepReason) : SignOutStep

    /** Signed out, but the data which should have gone is still here. */
    data object DataKept : SignOutStep
}
