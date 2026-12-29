package de.felixlf.gradingscale2.uicomponents.screenreader

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Touch exploration, not "accessibility on": password managers and automation tools are accessibility services too. */
@Composable
internal actual fun isPlatformScreenReaderOn(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true
    }
}
