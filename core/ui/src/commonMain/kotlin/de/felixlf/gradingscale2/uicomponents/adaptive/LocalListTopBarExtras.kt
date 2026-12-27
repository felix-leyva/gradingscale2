package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/** Set by the navigation of the app; without it a [ListTopBar] is only a title. */
val LocalListTopBarExtras: ProvidableCompositionLocal<ListTopBarExtras> = compositionLocalOf { ListTopBarExtras() }
