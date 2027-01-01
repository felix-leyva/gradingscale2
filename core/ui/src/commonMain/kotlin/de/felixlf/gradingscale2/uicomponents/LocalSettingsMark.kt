package de.felixlf.gradingscale2.uicomponents

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What the app draws on every gear; null in a build without accounts. Draws nothing where nothing waits for the teacher.
 * Not a parameter of the screens: the features would only pass it on.
 */
val LocalSettingsMark: ProvidableCompositionLocal<(@Composable () -> Unit)?> = staticCompositionLocalOf { null }
