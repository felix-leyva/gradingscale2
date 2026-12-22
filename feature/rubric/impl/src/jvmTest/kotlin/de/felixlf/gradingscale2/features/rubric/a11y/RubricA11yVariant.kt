package de.felixlf.gradingscale2.features.rubric.a11y

/**
 * The render matrix of issue #24 (OQ-3 A): phone screens at both §11 widths and font scales plus dark at the hardest
 * size; desktop screens at 1280 dp light/dark plus a 130 % sanity check (the JVM has no OS font scale).
 */
internal enum class RubricA11yVariant(
    val tag: String,
    val widthDp: Int,
    val heightDp: Int,
    val density: Float,
    val fontScale: Float,
    val darkTheme: Boolean,
    val isDesktop: Boolean,
) {
    Phone320Huge("320dp-200-light", widthDp = 320, heightDp = 780, density = 1.5f, fontScale = 2f, darkTheme = false, isDesktop = false),
    Phone360Large("360dp-130-light", widthDp = 360, heightDp = 780, density = 1.5f, fontScale = 1.3f, darkTheme = false, isDesktop = false),
    Phone360Dark("360dp-100-dark", widthDp = 360, heightDp = 780, density = 1.5f, fontScale = 1f, darkTheme = true, isDesktop = false),
    Phone320HugeDark("320dp-200-dark", widthDp = 320, heightDp = 780, density = 1.5f, fontScale = 2f, darkTheme = true, isDesktop = false),
    Desktop("1280dp-100-light", widthDp = 1280, heightDp = 800, density = 1f, fontScale = 1f, darkTheme = false, isDesktop = true),
    DesktopDark("1280dp-100-dark", widthDp = 1280, heightDp = 800, density = 1f, fontScale = 1f, darkTheme = true, isDesktop = true),
    DesktopLarge("1280dp-130-light", widthDp = 1280, heightDp = 800, density = 1f, fontScale = 1.3f, darkTheme = false, isDesktop = true),
    Desktop760("760dp-100-light", widthDp = 760, heightDp = 800, density = 1f, fontScale = 1f, darkTheme = false, isDesktop = true),
    Desktop840Short(
        "840x600dp-100-light",
        widthDp = 840,
        heightDp = 600,
        density = 1f,
        fontScale = 1f,
        darkTheme = false,
        isDesktop = true,
    ),
    Desktop840Huge("840dp-200-light", widthDp = 840, heightDp = 800, density = 1f, fontScale = 2f, darkTheme = false, isDesktop = true),
    Desktop840HugeDark("840dp-200-dark", widthDp = 840, heightDp = 800, density = 1f, fontScale = 2f, darkTheme = true, isDesktop = true),
    ;

    companion object {
        val phone: List<RubricA11yVariant> = entries.filterNot { it.isDesktop }
        val desktop: List<RubricA11yVariant> = listOf(Desktop, DesktopDark, DesktopLarge)

        /** Issue #48: also the narrowest real desktop content (760 dp), a short window and 200 % text. */
        val desktopDialog: List<RubricA11yVariant> = entries.filter { it.isDesktop }
    }
}
