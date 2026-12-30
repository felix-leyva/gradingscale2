package de.felixlf.gradingscale2

/** Not translated: only the people who make the app see a development build. */
internal const val DEVELOPMENT_WORD = "Development"

/** The title of the desktop window and of the web page. */
internal fun appTitle(isDevelopment: Boolean = BuildConfigs.IS_DEVELOPMENT): String =
    if (isDevelopment) "Grading Scale · $DEVELOPMENT_WORD" else "Grading Scale"
