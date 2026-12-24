package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified

/**
 * Width that the navigation leaves for the content. The navigation knows its own fixed width, so this is a subtraction
 * (window − rail − side insets) and needs no BoxWithConstraints. Unspecified = no navigation beside the content: the
 * window is used.
 */
val LocalContentWidth: ProvidableCompositionLocal<Dp> = compositionLocalOf { Dp.Unspecified }

/** The width a screen really has: what the rail leaves, else the window. */
@Composable
fun currentContentWidth(): Dp {
    val contentWidth = LocalContentWidth.current
    return if (contentWidth.isSpecified) contentWidth else currentWindowWidth()
}

/** For the navigation, which subtracts itself from it; screens use [currentContentWidth]. */
@Composable
fun currentWindowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

/** The whole window, also what the bars of the system and of the app take of it. */
@Composable
fun currentWindowHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
