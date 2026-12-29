package de.felixlf.gradingscale2.export

import androidx.compose.runtime.Composable

/**
 * What the saver of the platform needs from the composition. Always part of the app, also while no export runs: Android
 * hands a chosen document over after a restart, and iOS clears copies which an ended process left.
 */
@Composable
internal expect fun ExportSaverHost()
