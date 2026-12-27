package de.felixlf.gradingscale2.uicomponents.export

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Opens "Export my data". Why a local: the link sits deep in the account window, whose entry and steps would only pass it
 * on. Null = the app offers no export here, so no link is drawn.
 */
val LocalExportDataAction: ProvidableCompositionLocal<(() -> Unit)?> = staticCompositionLocalOf { null }
