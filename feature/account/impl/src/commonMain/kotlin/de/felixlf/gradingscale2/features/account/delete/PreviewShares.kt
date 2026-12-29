package de.felixlf.gradingscale2.features.account.delete

import de.felixlf.gradingscale2.entities.features.account.delete.SharesOffer
import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.toImmutableSet

/** For previews: the two items of v2 09. */
internal val previewShares = SharesOffer(
    shown = listOf("previewShare0000000001", "previewShare0000000002").mapNotNull(ShareId::parseOrNull).toImmutableSet(),
)
