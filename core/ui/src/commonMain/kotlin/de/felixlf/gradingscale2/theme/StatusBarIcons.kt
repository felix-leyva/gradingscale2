package de.felixlf.gradingscale2.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Sets the status bar icons of the window it is composed in, from what is on screen now, so no screen has to put them
 * back. Two kinds of window need the call: the app itself ([AppTheme]) and each bottom sheet, whose window covers the status
 * bar and where Material would choose the icons for the sheet's colour. But the sheet itself always stays below the status
 * bar (AppModalBottomSheet), so the title is what lies behind them.
 * Compose dialogs and menus choose no icons of their own.
 */
@Composable
internal fun StatusBarIcons() = StatusBarIconsEffect(isLight = areStatusBarIconsLight())

/** The one decision for all windows. */
@Composable
internal fun areStatusBarIconsLight(): Boolean = MaterialTheme.rubricColors.isDark || isDarkTitleShown()

/** Does nothing where the app draws no status bar (desktop, web). */
@Composable
internal expect fun StatusBarIconsEffect(isLight: Boolean)
