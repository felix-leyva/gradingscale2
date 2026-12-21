package de.felixlf.gradingscale2.features.rubric.a11y

/**
 * How a body is shown. Sheet and dialog windows do not render in ImageComposeScene, so their bodies are framed by
 * hand: a phone sheet stops 24 dp below the top (spec §11) so clipping or a missing inner scroll is visible.
 */
internal sealed interface RubricA11yFrame {
    data object Screen : RubricA11yFrame

    data object PhoneSheet : RubricA11yFrame

    data class DesktopDialog(val maxWidthDp: Int) : RubricA11yFrame
}
