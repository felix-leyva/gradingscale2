package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAppVisibility(override val runsWhileHidden: Boolean, isVisible: Boolean = true) : AppVisibility {
    override val isVisible = MutableStateFlow(isVisible)
}
