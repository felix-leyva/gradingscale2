package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion

/** What [TakeOverRule] says about a [TakeOverChoice]. */
internal sealed interface TakeOverVerdict {
    /** [removesLocal]: the data of this device goes. [keepsCalculator]: its weighted grades stay even then. */
    data class Proceed(val removesLocal: Boolean, val keepsCalculator: Boolean = true) : TakeOverVerdict

    /** There is more to lose or to mix than was shown. */
    data class AskAgain(val question: SyncSetupQuestion) : TakeOverVerdict

    /** The data has another owner than the choice was made for: nothing to ask here. */
    data object Stale : TakeOverVerdict
}
