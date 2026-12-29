package de.felixlf.gradingscale2.entities.sharing

import kotlinx.collections.immutable.ImmutableSet

/**
 * What the own list of an account holds. [leftovers] are lines whose item an admin removed: nobody sees them, so they are not
 * counted, but they go with the rest.
 */
data class SharedByAccount(val items: ImmutableSet<ShareId>, val leftovers: ImmutableSet<ShareId>)
