package de.felixlf.gradingscale2.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * Runs again on every configuration change, also when [isLight] stays the same: the activity is not created again when
 * the phone is turned, and enableEdgeToEdge() then sets the icons for the theme. It does so while the change is handed
 * to the views; this effect follows with the next composition, so it always has the last word.
 */
@Composable
internal actual fun StatusBarIconsEffect(isLight: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isLight, LocalConfiguration.current) {
        view.findWindow()?.let { window ->
            // The system names it the other way round: a light status bar has dark icons.
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isLight
        }
        onDispose {}
    }
}

/** A sheet's own window comes first: its context leads to the activity behind it. */
private fun View.findWindow(): Window? = (parent as? DialogWindowProvider)?.window ?: context.findActivity()?.window

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
