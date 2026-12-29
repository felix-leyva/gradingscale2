package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.features.account.common.CallState
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.usecases.account.DeletionOverview
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import kotlinx.collections.immutable.persistentSetOf

internal data class DeleteAccountUIState(
    val step: DeleteAccountStep = DeleteAccountStep.Loading,
    /** Null if the data on this device cannot be read. */
    val overview: DeletionOverview? = null,
    val removesLocalData: Boolean = false,
    /** Set while the question is about the data that an earlier account left. */
    val otherSession: OtherSession? = null,
    val proof: SignInProofKind = SignInProofKind.Password,
    val message: DeletionMessage? = null,
    /** The box about shared items; null where there is nothing to ask. */
    val shares: SharesOffer? = null,
    /** Set once the online part is done, when the choice about shared items cannot change any more. */
    val settledShares: SharesChoice? = null,
    override val isBusy: Boolean = false,
    override val browserCode: String? = null,
) : CallState {
    /** Nothing is removed that the teacher was not told of. */
    val canRemove: Boolean = overview != null && overview.belongsTo != LocalDataOwner.OtherAccount

    /** Without a box nothing was shown, so items are asked about: never "keep" without the teacher's word. */
    val sharesChoice: SharesChoice = settledShares ?: shares?.choice ?: SharesChoice.Stop(persistentSetOf())
}
