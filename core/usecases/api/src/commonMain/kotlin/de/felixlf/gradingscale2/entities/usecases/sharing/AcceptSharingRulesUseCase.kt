package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option

fun interface AcceptSharingRulesUseCase {
    /**
     * Stores [de.felixlf.gradingscale2.entities.sharing.SharingRules.VERSION]: only the text of this build can be accepted.
     * None when it could not be stored; nothing is accepted then.
     */
    suspend operator fun invoke(): Option<Unit>
}
