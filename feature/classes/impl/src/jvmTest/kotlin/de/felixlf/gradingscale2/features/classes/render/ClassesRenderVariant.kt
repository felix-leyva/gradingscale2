package de.felixlf.gradingscale2.features.classes.render

/**
 * The #46 render matrix: phone boards at 360 and 411 dp light/dark, the §11 hardest case (320 dp, 200 %) light/dark and
 * a 130 % check; desktop at 1280 dp light/dark + 130 %, at 840 dp light/dark, and at 760 dp: the narrowest desktop
 * window (840 dp) minus the app's 80 dp navigation rail, which these frames do not draw. The long class screen is also rendered in tall windows (only those screens: the whole matrix that tall runs out of memory).
 */
internal enum class ClassesRenderVariant(
    val tag: String,
    val widthDp: Int,
    val heightDp: Int,
    val fontScale: Float,
    val darkTheme: Boolean,
    val isDesktop: Boolean,
) {
    Phone360("360dp-100-light", widthDp = 360, heightDp = 780, fontScale = 1f, darkTheme = false, isDesktop = false),
    Phone360Dark("360dp-100-dark", widthDp = 360, heightDp = 780, fontScale = 1f, darkTheme = true, isDesktop = false),
    Phone411("411dp-100-light", widthDp = 411, heightDp = 860, fontScale = 1f, darkTheme = false, isDesktop = false),
    Phone411Dark("411dp-100-dark", widthDp = 411, heightDp = 860, fontScale = 1f, darkTheme = true, isDesktop = false),
    Phone360Large("360dp-130-light", widthDp = 360, heightDp = 780, fontScale = 1.3f, darkTheme = false, isDesktop = false),
    Phone320Huge("320dp-200-light", widthDp = 320, heightDp = 780, fontScale = 2f, darkTheme = false, isDesktop = false),
    Phone320HugeDark("320dp-200-dark", widthDp = 320, heightDp = 780, fontScale = 2f, darkTheme = true, isDesktop = false),
    Phone360Tall("360dp-100-light-tall", widthDp = 360, heightDp = 1500, fontScale = 1f, darkTheme = false, isDesktop = false),
    Phone360TallDark("360dp-100-dark-tall", widthDp = 360, heightDp = 1500, fontScale = 1f, darkTheme = true, isDesktop = false),
    Phone320HugeTall("320dp-200-light-tall", widthDp = 320, heightDp = 2700, fontScale = 2f, darkTheme = false, isDesktop = false),
    Phone320HugeTallDark("320dp-200-dark-tall", widthDp = 320, heightDp = 2700, fontScale = 2f, darkTheme = true, isDesktop = false),
    Desktop1280("1280dp-100-light", widthDp = 1280, heightDp = 800, fontScale = 1f, darkTheme = false, isDesktop = true),
    Desktop1280Dark("1280dp-100-dark", widthDp = 1280, heightDp = 800, fontScale = 1f, darkTheme = true, isDesktop = true),
    Desktop1280Large("1280dp-130-light", widthDp = 1280, heightDp = 800, fontScale = 1.3f, darkTheme = false, isDesktop = true),
    Desktop840("840dp-100-light", widthDp = 840, heightDp = 800, fontScale = 1f, darkTheme = false, isDesktop = true),
    Desktop840Dark("840dp-100-dark", widthDp = 840, heightDp = 800, fontScale = 1f, darkTheme = true, isDesktop = true),
    Desktop760("760dp-100-light", widthDp = 760, heightDp = 800, fontScale = 1f, darkTheme = false, isDesktop = true),

    /** #47: a short desktop window and the largest text in the narrowest common window (tall dialogs must scroll). */
    Desktop840Short("840x600dp-100-light", widthDp = 840, heightDp = 600, fontScale = 1f, darkTheme = false, isDesktop = true),
    Desktop840Huge("840dp-200-light", widthDp = 840, heightDp = 800, fontScale = 2f, darkTheme = false, isDesktop = true),
    Desktop840HugeDark("840dp-200-dark", widthDp = 840, heightDp = 800, fontScale = 2f, darkTheme = true, isDesktop = true),
    ;

    val density: Float get() = if (isDesktop) 1f else 1.5f

    companion object {
        /** The phone matrix at the board height. */
        val phone: List<ClassesRenderVariant> =
            listOf(Phone360, Phone360Dark, Phone411, Phone411Dark, Phone360Large, Phone320Huge, Phone320HugeDark)

        /** Tall windows for the long class screen, so quick add, suggestions and the Evaluations card are in the image. */
        val phoneTall: List<ClassesRenderVariant> = listOf(Phone360Tall, Phone360TallDark, Phone320HugeTall, Phone320HugeTallDark)

        /** The #46 desktop matrix (unchanged by the #47 extras below). */
        val desktop: List<ClassesRenderVariant> =
            listOf(Desktop1280, Desktop1280Dark, Desktop1280Large, Desktop840, Desktop840Dark, Desktop760)

        /** #47 dialogs that must scroll: a short window and 200 % text. */
        val desktopTight: List<ClassesRenderVariant> = listOf(Desktop840Short, Desktop840Huge, Desktop840HugeDark)

        /** Extra states (not a board): the default size, dark, and the hardest size. */
        val phoneStates: List<ClassesRenderVariant> = listOf(Phone360, Phone360Dark, Phone320Huge)
        val desktopStates: List<ClassesRenderVariant> = listOf(Desktop1280, Desktop840Dark, Desktop760)
    }
}
