package de.felixlf.gradingscale2.utils

import java.text.DecimalFormatSymbols
import java.util.Locale

actual fun deviceDecimalSeparator(): Char = DecimalFormatSymbols.getInstance(Locale.getDefault(Locale.Category.FORMAT)).decimalSeparator
