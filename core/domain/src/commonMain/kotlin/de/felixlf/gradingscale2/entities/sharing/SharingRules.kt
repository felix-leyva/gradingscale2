package de.felixlf.gradingscale2.entities.sharing

/** The sharing rules this build shows. Once sharing is released, raise [VERSION] together with the text. */
object SharingRules {
    const val VERSION: Int = 1

    /** A version above [VERSION] counts too: it was accepted with a newer build of this app. */
    fun isAccepted(version: Int?): Boolean = version != null && version >= VERSION

    /** Something was accepted before, but not this text: the step then says that the rules changed. */
    fun hasChangedSince(version: Int?): Boolean = version != null && version < VERSION
}
