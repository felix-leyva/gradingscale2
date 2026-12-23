package de.felixlf.gradingscale2.navigation

/** What one [ProbeScreens] screen shows right now. */
internal class ProbeScreen(
    val name: String,
    val viewModel: ProbeViewModel,
    /** Kept with rememberSaveable, as the open sections and scroll positions of the real screens. */
    val savedText: String,
    val saveText: (String) -> Unit,
)
