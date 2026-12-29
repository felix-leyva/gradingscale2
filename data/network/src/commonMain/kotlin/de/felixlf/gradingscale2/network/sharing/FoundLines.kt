package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.serialization.json.JsonObject

/** [movable]: the lines of items which exist and are the session's own. [hasHeld]: there is an item it may not give now. */
internal class FoundLines(val movable: Map<ShareId, JsonObject>, val hasHeld: Boolean)
