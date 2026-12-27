package de.felixlf.gradingscale2.entities.sync.device

import kotlinx.coroutines.flow.StateFlow

interface AppVisibility {
    val isVisible: StateFlow<Boolean>

    /** False on phones, where the system stops a hidden app sooner or later. */
    val runsWhileHidden: Boolean
}
