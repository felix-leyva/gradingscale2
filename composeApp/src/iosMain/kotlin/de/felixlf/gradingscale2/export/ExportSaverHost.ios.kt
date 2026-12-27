package de.felixlf.gradingscale2.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import org.koin.compose.koinInject

/** Clears copies which an earlier process left behind; [ExportFolder] does it once, however often this appears. */
@Composable
internal actual fun ExportSaverHost() {
    val folder = koinInject<ExportFolder>()
    LaunchedEffect(folder) { folder.deleteLeftoversOfEarlierProcess() }
}
