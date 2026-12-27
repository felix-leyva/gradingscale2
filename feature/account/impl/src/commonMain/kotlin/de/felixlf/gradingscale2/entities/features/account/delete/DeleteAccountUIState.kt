package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.features.account.common.CallState
import de.felixlf.gradingscale2.entities.usecases.account.DeletionOverview
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner

internal data class DeleteAccountUIState(
    val step: DeleteAccountStep = DeleteAccountStep.Loading,
    /** Null if the data on this device cannot be read. */
    val overview: DeletionOverview? = null,
    val removesLocalData: Boolean = false,
    /** Set while the question is about the data that an earlier account left. */
    val otherSession: OtherSession? = null,
    val proof: SignInProofKind = SignInProofKind.Password,
    val message: DeletionMessage? = null,
    override val isBusy: Boolean = false,
    override val browserCode: String? = null,
) : CallState {
    /** Nothing is removed that the teacher was not told of. */
    val canRemove: Boolean = overview != null && overview.belongsTo != LocalDataOwner.OtherAccount
}
