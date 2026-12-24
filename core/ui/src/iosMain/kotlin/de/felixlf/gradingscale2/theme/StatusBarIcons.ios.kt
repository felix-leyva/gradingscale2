package de.felixlf.gradingscale2.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import platform.UIKit.UIApplication
import platform.UIKit.UIStatusBarStyleDefault
import platform.UIKit.UIStatusBarStyleLightContent
import platform.UIKit.setStatusBarStyle

/** Works for the whole app only because Info.plist switches the style per view controller off. */
@Composable
internal actual fun StatusBarIconsEffect(isLight: Boolean) = SideEffect {
    UIApplication.sharedApplication.setStatusBarStyle(
        if (isLight) UIStatusBarStyleLightContent else UIStatusBarStyleDefault,
        animated = false,
    )
}
