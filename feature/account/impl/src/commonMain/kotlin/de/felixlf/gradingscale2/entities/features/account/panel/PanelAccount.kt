package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.models.account.AccountProvider

/** Who the panel is about. An expired sign-in can have lost the stored account: then only [isExpired] says something. */
internal data class PanelAccount(
    val initial: String?,
    val email: String?,
    val provider: AccountProvider?,
    val isExpired: Boolean,
    /** The token could not be stored safely. */
    val forgetsSignIn: Boolean = false,
) {
    override fun toString(): String = "PanelAccount(provider=$provider, isExpired=$isExpired)"
}
