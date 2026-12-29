package de.felixlf.gradingscale2.uicomponents.screenreader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/** Tests set it, because no screen reader runs there. Null asks the platform. */
val LocalIsScreenReaderOn: ProvidableCompositionLocal<Boolean?> = compositionLocalOf { null }

/**
 * Only where the screen reader follows the input focus (TalkBack): that is what [ScreenReaderTurn] needs. Nobody else may
 * notice anything of it, neither with the keyboard nor by touch.
 */
@Composable
internal fun isScreenReaderOn(): Boolean = LocalIsScreenReaderOn.current ?: isPlatformScreenReaderOn()

@Composable
internal expect fun isPlatformScreenReaderOn(): Boolean
