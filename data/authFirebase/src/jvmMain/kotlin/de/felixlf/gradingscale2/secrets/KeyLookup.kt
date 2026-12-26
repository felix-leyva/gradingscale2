package de.felixlf.gradingscale2.secrets

internal sealed interface KeyLookup {
    /** Not a data class: the key must not show up in toString(). */
    class Found(val key: ByteArray) : KeyLookup

    data object Missing : KeyLookup

    data object Unavailable : KeyLookup
}

internal fun KeyLookup.holds(key: ByteArray): Boolean = this is KeyLookup.Found && this.key.contentEquals(key)
