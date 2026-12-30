package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.None
import arrow.core.Option
import arrow.core.some
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.usecases.sharing.AcceptSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** The stored version of the sharing rules; accepted already unless a test says otherwise. */
internal class FakeAcceptedRules {
    val version = MutableStateFlow<Int?>(SharingRules.VERSION)
    var isStoreBroken = false
    var writes = 0

    /** Holds a write until it completes. */
    var gate: CompletableDeferred<Unit>? = null

    val get = GetAcceptedSharingRulesUseCase { version }
    val accept = AcceptSharingRulesUseCase {
        writes++
        gate?.await()
        if (isStoreBroken) {
            None as Option<Unit>
        } else {
            version.value = SharingRules.VERSION
            Unit.some()
        }
    }
}
