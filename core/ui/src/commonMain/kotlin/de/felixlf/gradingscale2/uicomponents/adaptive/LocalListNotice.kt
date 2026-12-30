package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/** Set by the navigation of the app; null where it has nothing to say, and then a list draws only its body. */
val LocalListNotice: ProvidableCompositionLocal<ListNotice?> = compositionLocalOf { null }
