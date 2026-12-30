package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.SharingError

internal sealed interface ShareUIState {
    data object Loading : ShareUIState

    data class Blocked(val blocker: ShareBlocker) : ShareUIState

    /** The sharing rules have to be accepted before [form] shows. */
    data class Rules(
        val hasChanged: Boolean,
        val form: Form,
        val isAccepting: Boolean = false,
        /** The acceptance could not be stored. */
        val hasFailed: Boolean = false,
    ) : ShareUIState

    data class Form(
        /** The local name, for the title. */
        val itemName: String,
        val isRubric: Boolean,
        val details: ShareDetails,
        val notice: ShareNotice = ShareNotice.None,
        val error: SharingError? = null,
        val isSending: Boolean = false,
        /** Rubrics only: the name of the grade scale which goes public with it. */
        val scaleName: String? = null,
        /** Whether there are descriptor texts which could be shared. */
        val hasDescriptors: Boolean = false,
    ) : ShareUIState {
        val canSubmit: Boolean = !isSending && details.name.isNotBlank() && details.country != null
    }

    data class Done(
        val name: String,
        val country: String,
        val isRubric: Boolean,
        val waitsForReview: Boolean,
    ) : ShareUIState
}
