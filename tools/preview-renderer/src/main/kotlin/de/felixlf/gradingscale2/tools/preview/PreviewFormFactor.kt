package de.felixlf.gradingscale2.tools.preview

/**
 * Canonical viewport specs matching `@FormFactorPreviews` in `:core:ui` so headless
 * screenshots reflect the same adaptive breakpoints as IDE previews.
 */
enum class PreviewFormFactor(
    val widthDp: Int,
    val heightDp: Int,
    val density: Float,
) {
    Phone(widthDp = 411, heightDp = 891, density = 1.5f),
    Foldable(widthDp = 673, heightDp = 841, density = 1.5f),
    Tablet(widthDp = 1280, heightDp = 800, density = 1.0f),
    Desktop(widthDp = 1920, heightDp = 1080, density = 1.0f),
}
