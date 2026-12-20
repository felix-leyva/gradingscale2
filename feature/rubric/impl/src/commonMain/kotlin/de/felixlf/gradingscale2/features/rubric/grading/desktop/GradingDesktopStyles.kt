package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** The board's desktop text sizes (size / line height in sp) on the theme's typography, so fonts and colours follow it. */
@Composable
internal fun desktopTextStyle(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal): TextStyle =
    MaterialTheme.typography.bodyMedium.merge(TextStyle(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight))

/** 12/16 Medium with 0.5 sp letter spacing: corner, column labels and the menu header. */
@Composable
internal fun desktopLabelStyle(size: Int = 12, lineHeight: Int = 16): TextStyle =
    desktopTextStyle(size, lineHeight, FontWeight.Medium).merge(TextStyle(letterSpacing = LABEL_LETTER_SPACING))

/** Serif grade and title text (board Georgia). */
@Composable
internal fun desktopSerifStyle(size: Int, lineHeight: Int): TextStyle =
    desktopTextStyle(size, lineHeight).merge(TextStyle(fontFamily = FontFamily.Serif))

private val LABEL_LETTER_SPACING: TextUnit = 0.5.sp
