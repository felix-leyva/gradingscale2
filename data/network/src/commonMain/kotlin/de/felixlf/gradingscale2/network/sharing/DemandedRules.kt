package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Which version of the sharing rules the server wants accepted. */
internal object DemandedRules {
    private const val FIRST_VERSION = 1

    /**
     * Version 1 while the server names none. A demand that is not a whole number of at least 1 is met by no publish, so it
     * is as good as switched off; a version above [SharingRules.VERSION] has a text which this build cannot show.
     */
    fun versionIn(switches: JsonObject): Either<SharingError, Int> = either {
        val demand = switches["termsVersion"] ?: return@either FIRST_VERSION
        val version = ensureNotNull((demand as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull) { SharingError.Disabled }
        ensure(version >= FIRST_VERSION) { SharingError.Disabled }
        ensure(version <= SharingRules.VERSION) { SharingError.NewerApp }
        version.toInt()
    }
}
