package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.usecases.sharing.AcceptSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import kotlinx.coroutines.flow.first

/**
 * The step before the share form: nobody publishes without having accepted the sharing rules (#298). The form is inside
 * the step until then, so that there is nothing to send from.
 */
internal class ShareRulesGate(
    private val getAcceptedRules: GetAcceptedSharingRulesUseCase,
    private val acceptRules: AcceptSharingRulesUseCase,
) {
    suspend fun before(form: ShareUIState.Form): ShareUIState {
        val accepted = getAcceptedRules().first()
        if (SharingRules.isAccepted(accepted)) return form
        return ShareUIState.Rules(hasChanged = SharingRules.hasChangedSince(accepted), form = form)
    }

    /** The form once the acceptance is stored, else the step again, which says so. */
    suspend fun accept(step: ShareUIState.Rules): ShareUIState = acceptRules().fold(
        ifEmpty = { step.copy(isAccepting = false, hasFailed = true) },
        ifSome = { step.form },
    )
}
