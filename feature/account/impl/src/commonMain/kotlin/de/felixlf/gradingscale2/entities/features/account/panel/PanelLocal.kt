package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What the model has found out or the teacher has tapped, beside what the app streams. */
internal data class PanelLocal(
    /** It is clear that the panel is the right window. */
    val isShown: Boolean = false,
    /** The server knows of an unfinished deletion of this account. */
    val isDeletionFound: Boolean = false,
    val sharedCount: Int? = null,
    val signInMethods: ImmutableList<AccountProvider> = persistentListOf(),
    val isSyncing: Boolean = false,
    val signOut: PanelSignOut? = null,
)
