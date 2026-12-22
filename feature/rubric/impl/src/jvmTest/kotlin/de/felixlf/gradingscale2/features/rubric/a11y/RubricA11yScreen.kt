package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.runtime.Composable

/** One row of the checklist: a named screen or body, its frame, and the variants it is rendered in. */
internal class RubricA11yScreen(
    val name: String,
    val frame: RubricA11yFrame,
    val variants: List<RubricA11yVariant>,
    val content: @Composable () -> Unit,
) {
    companion object {
        fun phone(name: String, frame: RubricA11yFrame = RubricA11yFrame.Screen, content: @Composable () -> Unit) =
            RubricA11yScreen(name, frame, RubricA11yVariant.phone, content)

        fun desktop(name: String, frame: RubricA11yFrame = RubricA11yFrame.Screen, content: @Composable () -> Unit) =
            RubricA11yScreen(name, frame, RubricA11yVariant.desktop, content)

        fun desktopDialog(name: String, maxWidthDp: Int, content: @Composable () -> Unit) =
            RubricA11yScreen(name, RubricA11yFrame.DesktopDialog(maxWidthDp), RubricA11yVariant.desktopDialog, content)
    }
}
