package de.felixlf.gradingscale2.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_aqua
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_blue
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_green
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_magenta
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_orange
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_red
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_violet
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_yellow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource

internal const val SUB_CRITERION_SINGLE_TINT_FRACTION = 0.30f
internal const val SUB_CRITERION_MIN_TINT_FRACTION = 0.12f
internal const val SUB_CRITERION_MAX_TINT_FRACTION = 0.62f

/**
 * Fixed 8-hue categorical palette assigned to sibling rubric criteria by position (spec §10.2).
 */
@Immutable
enum class CriterionHue(
    val position: Int,
    val labelRes: StringResource,
    val lightColor: Color,
    val darkColor: Color,
) {
    BLUE(
        position = 1,
        labelRes = Res.string.rubric_color_hue_blue,
        lightColor = Color(0xFF257DE0),
        darkColor = Color(0xFF338CED),
    ),
    ORANGE(
        position = 2,
        labelRes = Res.string.rubric_color_hue_orange,
        lightColor = Color(0xFFF47230),
        darkColor = Color(0xFFE76624),
    ),
    AQUA(
        position = 3,
        labelRes = Res.string.rubric_color_hue_aqua,
        lightColor = Color(0xFF00B894),
        darkColor = Color(0xFF00A888),
    ),
    YELLOW(
        position = 4,
        labelRes = Res.string.rubric_color_hue_yellow,
        lightColor = Color(0xFFF2A600),
        darkColor = Color(0xFFD28E05),
    ),
    MAGENTA(
        position = 5,
        labelRes = Res.string.rubric_color_hue_magenta,
        lightColor = Color(0xFFEE7FAC),
        darkColor = Color(0xFFE24D8B),
    ),
    GREEN(
        position = 6,
        labelRes = Res.string.rubric_color_hue_green,
        lightColor = Color(0xFF008A17),
        darkColor = Color(0xFF0AAC23),
    ),
    VIOLET(
        position = 7,
        labelRes = Res.string.rubric_color_hue_violet,
        lightColor = Color(0xFF6A4CE2),
        darkColor = Color(0xFF9887EF),
    ),
    RED(
        position = 8,
        labelRes = Res.string.rubric_color_hue_red,
        lightColor = Color(0xFFEC4647),
        darkColor = Color(0xFFEB6263),
    ),
    ;

    fun color(isDark: Boolean): Color = if (isDark) darkColor else lightColor

    companion object {
        fun forSiblingIndex(siblingIndex: Int): CriterionHue = entries[siblingIndex.mod(entries.size)]
    }
}

/**
 * Container and foreground pair for a custom rubric level badge or preview segment.
 */
@Immutable
data class LevelRampColor(
    val container: Color,
    val onContainer: Color,
)

/**
 * Rubric-specific theme colour roles that extend [androidx.compose.material3.MaterialTheme.colorScheme]
 * for light and dark mode (spec §10).
 *
 * UI invariant across all rubric screens: tappable cards ([raisedCard]) must remain lighter than
 * their enclosing container (`MaterialTheme.colorScheme.surfaceContainer` / `surfaceContainerLow`)
 * in both light and dark modes.
 *
 * [warningContainer] and [onWarningContainer] carry spec §10.1's amber `--c-tertiary-container` /
 * `--c-on-tertiary-container` role (current step, tonal buttons, pie highlight, and warnings) because
 * `MaterialTheme.colorScheme.tertiaryContainer` is reserved for the app's slate-blue tertiary palette.
 */
@Immutable
data class RubricColors(
    val isDark: Boolean,
    val raisedCard: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val subCriterionTintTarget: Color,
    val criterionPalette: ImmutableList<Color>,
    val levelRamp: ImmutableList<LevelRampColor>,
    val editing: EditingColors,
) {
    /**
     * Returns the categorical criterion colour assigned by [siblingIndex] among siblings.
     * Wraps modulo [criterionPalette] size if there are more than 8 siblings.
     */
    fun criterionColor(siblingIndex: Int): Color = criterionPalette[siblingIndex.mod(criterionPalette.size)]

    /**
     * Computes a sub-criterion tint by mixing [parentColor] toward [subCriterionTintTarget] in sRGB,
     * spanning 12 % to 62 % across siblings (or 30 % for a single sub-criterion).
     */
    fun subCriterionColor(
        parentColor: Color,
        subIndex: Int,
        subCount: Int,
    ): Color = mixSrgb(
        start = parentColor,
        target = subCriterionTintTarget,
        fraction = subCriterionTintFraction(subIndex = subIndex, subCount = subCount),
    )

    /**
     * Computes a sub-criterion tint from its parent's [parentSiblingIndex] in [criterionPalette].
     */
    fun subCriterionColor(
        parentSiblingIndex: Int,
        subIndex: Int,
        subCount: Int,
    ): Color = subCriterionColor(
        parentColor = criterionColor(parentSiblingIndex),
        subIndex = subIndex,
        subCount = subCount,
    )

    /**
     * Returns the sequential teal level-ramp pair for [levelIndex] (0 = strongest/highest level).
     * Wraps modulo [levelRamp] size.
     */
    fun levelRampColor(levelIndex: Int): LevelRampColor = levelRamp[levelIndex.mod(levelRamp.size)]
}

internal fun subCriterionTintFraction(
    subIndex: Int,
    subCount: Int,
): Float {
    if (subCount <= 1) return SUB_CRITERION_SINGLE_TINT_FRACTION
    val clampedIndex = subIndex.coerceIn(0, subCount - 1)
    val span = SUB_CRITERION_MAX_TINT_FRACTION - SUB_CRITERION_MIN_TINT_FRACTION
    return SUB_CRITERION_MIN_TINT_FRACTION + span * (clampedIndex.toFloat() / (subCount - 1).toFloat())
}

/**
 * Linearly interpolates between [start] and [target] in sRGB colour space to match CSS `color-mix(in srgb, ...)`.
 */
internal fun mixSrgb(
    start: Color,
    target: Color,
    fraction: Float,
): Color {
    val t = fraction.coerceIn(0f, 1f)
    val srgbStart = start.convert(ColorSpaces.Srgb)
    val srgbTarget = target.convert(ColorSpaces.Srgb)
    return Color(
        red = srgbStart.red + (srgbTarget.red - srgbStart.red) * t,
        green = srgbStart.green + (srgbTarget.green - srgbStart.green) * t,
        blue = srgbStart.blue + (srgbTarget.blue - srgbStart.blue) * t,
        alpha = srgbStart.alpha + (srgbTarget.alpha - srgbStart.alpha) * t,
        colorSpace = ColorSpaces.Srgb,
    )
}

/** Of the app's own scheme; [AppTheme] replaces it when another scheme is on. */
private val defaultEditingColors = EditingColors(
    container = primaryLight,
    onContainer = onPrimaryLight,
    selected = primaryContainerLight,
    onSelected = onPrimaryContainerLight,
)

val lightRubricColors = RubricColors(
    isDark = false,
    raisedCard = surfaceContainerLowestLight,
    warning = Color(0xFF7E5700),
    warningContainer = Color(0xFFFFEBCD),
    onWarningContainer = Color(0xFF2C1A00),
    subCriterionTintTarget = Color(0xFFFFFFFF),
    criterionPalette = CriterionHue.entries.map { it.lightColor }.toImmutableList(),
    levelRamp = persistentListOf(
        LevelRampColor(container = Color(0xFF00504A), onContainer = Color(0xFFFFFFFF)),
        LevelRampColor(container = primaryLight, onContainer = Color(0xFFFFFFFF)),
        LevelRampColor(container = Color(0xFF3B9B8F), onContainer = Color(0xFF00201D)),
        LevelRampColor(container = Color(0xFF7CC7BC), onContainer = Color(0xFF00201D)),
        LevelRampColor(container = Color(0xFFB9E6DF), onContainer = Color(0xFF00201D)),
        LevelRampColor(container = Color(0xFFDFF3EF), onContainer = Color(0xFF00201D)),
    ),
    editing = defaultEditingColors,
)

val darkRubricColors = RubricColors(
    isDark = true,
    raisedCard = surfaceBrightDark,
    warning = Color(0xFFF5BD48),
    warningContainer = Color(0xFF5C4300),
    onWarningContainer = Color(0xFFFFDEAB),
    subCriterionTintTarget = Color(0xFFE2E3D8),
    criterionPalette = CriterionHue.entries.map { it.darkColor }.toImmutableList(),
    levelRamp = persistentListOf(
        LevelRampColor(container = Color(0xFFA0F2E5), onContainer = Color(0xFF00201D)),
        LevelRampColor(container = Color(0xFF84D5C9), onContainer = Color(0xFF00201D)),
        LevelRampColor(container = Color(0xFF4FA89C), onContainer = Color(0xFF00201D)),
        LevelRampColor(container = Color(0xFF2A7A70), onContainer = Color(0xFFE0FFF9)),
        LevelRampColor(container = Color(0xFF1D554E), onContainer = Color(0xFFC8F5EE)),
        LevelRampColor(container = Color(0xFF173A36), onContainer = Color(0xFFA0F2E5)),
    ),
    editing = defaultEditingColors,
)
