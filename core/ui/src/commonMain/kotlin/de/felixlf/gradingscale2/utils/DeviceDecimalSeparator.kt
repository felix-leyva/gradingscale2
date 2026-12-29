package de.felixlf.gradingscale2.utils

/**
 * The sign the device writes in decimal numbers. Spreadsheets read pasted numbers by the settings of the device, not by
 * the language of the app (English only), so the two must not be mixed up.
 */
expect fun deviceDecimalSeparator(): Char
