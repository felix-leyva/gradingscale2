package de.felixlf.gradingscale2.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

internal class ProbeViewModel(
    private val screenName: String,
    val savedStateHandle: SavedStateHandle,
    private val onClear: (screenName: String) -> Unit,
) : ViewModel() {
    override fun onCleared() = onClear(screenName)
}
