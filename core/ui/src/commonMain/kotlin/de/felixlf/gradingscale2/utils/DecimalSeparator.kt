package de.felixlf.gradingscale2.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Default '.', so previews and tests do not depend on the machine; only the app root reads the device. */
@Suppress("ktlint:standard:property-naming")
val LocalDecimalSeparator = staticCompositionLocalOf { '.' }

/** The app types and shows numbers with a comma or a point only; other signs (Arabic U+066B) become a point. */
fun normalizedDecimalSeparator(separator: Char): Char = if (separator == ',') ',' else '.'

/** For number texts only: every point of the text is replaced. */
fun String.withDecimalSeparator(separator: Char): String = if (separator == ',') replace('.', ',') else this

/**
 * For number texts only (never names): UIStates and :core:domain keep '.', because their texts are parsed again
 * (GradedPointsText, export cells).
 */
@Composable
fun String.localizedDecimals(): String = withDecimalSeparator(LocalDecimalSeparator.current)
