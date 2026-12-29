package de.felixlf.gradingscale2.utils

import java.text.DecimalFormatSymbols
import java.util.Locale

actual fun deviceDecimalSeparator(): Char = decimalSeparatorOf(
    osName = System.getProperty("os.name").orEmpty(),
    environment = System::getenv,
    javaFormatLocale = Locale.getDefault(Locale.Category.FORMAT),
)

/** On Linux and other Unix, Java takes its format locale from the language settings and ignores `LC_NUMERIC`. */
internal fun decimalSeparatorOf(osName: String, environment: (String) -> String?, javaFormatLocale: Locale): Char {
    val javaFollowsTheSystem = osName.startsWith("Windows") || osName.startsWith("Mac")
    val posixLocale = if (javaFollowsTheSystem) null else posixNumericLocale(environment)
    return DecimalFormatSymbols.getInstance(posixLocale ?: javaFormatLocale).decimalSeparator
}
