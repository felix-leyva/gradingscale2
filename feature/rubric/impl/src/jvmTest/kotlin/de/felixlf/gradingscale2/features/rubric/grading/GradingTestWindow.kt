package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * The phone a grading screen is tested in. The window decides about the compact form, the content is what the system
 * bars and the app's own two bars or rails leave of it (plan of issue #68, AC-4). The split screens are upright phones
 * shared with another app: low and narrow, without a minimum of their own.
 */
internal enum class GradingTestWindow(val windowWidth: Int, val windowHeight: Int, val contentWidth: Int, val contentHeight: Int) {
    Upright(windowWidth = 320, windowHeight = 640, contentWidth = 320, contentHeight = 464),
    UprightWider(windowWidth = 360, windowHeight = 640, contentWidth = 360, contentHeight = 464),
    SidewaysGestures(windowWidth = 640, windowHeight = 360, contentWidth = 520, contentHeight = 312),
    SidewaysThreeButtons(windowWidth = 640, windowHeight = 360, contentWidth = 472, contentHeight = 336),
    Split320(windowWidth = 320, windowHeight = 400, contentWidth = 320, contentHeight = 400),
    Split360(windowWidth = 360, windowHeight = 400, contentWidth = 360, contentHeight = 400),
    Split412(windowWidth = 412, windowHeight = 420, contentWidth = 412, contentHeight = 420),
    ;

    @Composable
    fun Screen(
        uiState: GradeStudentUIState,
        fontScale: Float,
        darkTheme: Boolean = false,
        onBack: () -> Unit = {},
        onCommand: (GradeStudentCommand) -> Unit = {},
    ) = CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        AppTheme(darkTheme = darkTheme) {
            Box(modifier = Modifier.size(contentWidth.dp, contentHeight.dp)) {
                GradeStudentPhoneContent(
                    uiState = uiState,
                    onCommand = onCommand,
                    onBack = onBack,
                    snackbarHostState = remember { SnackbarHostState() },
                )
            }
        }
    }
}
