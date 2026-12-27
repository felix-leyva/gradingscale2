package de.felixlf.gradingscale2.entities.features.shared

internal data class SharedImportUIState(
    val query: String = "",
    val list: SharedListState = SharedListState.NoCountry,
    val preview: SharedPreviewState = SharedPreviewState.None,
)
