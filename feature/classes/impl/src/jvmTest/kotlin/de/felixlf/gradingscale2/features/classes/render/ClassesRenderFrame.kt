package de.felixlf.gradingscale2.features.classes.render

/**
 * How a body is shown (RubricA11yFrame precedent). Sheet and dialog windows do not render in ImageComposeScene, so
 * their bodies are framed by hand: a phone sheet stops 24 dp below the top (spec §11).
 */
internal sealed interface ClassesRenderFrame {
    data object Screen : ClassesRenderFrame

    data object PhoneSheet : ClassesRenderFrame

    data class DesktopDialog(val maxWidthDp: Int) : ClassesRenderFrame
}
