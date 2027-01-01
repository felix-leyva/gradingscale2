private val comment = Regex("""/\*[\s\S]*?\*/|(?:^|\s)//.*""", RegexOption.MULTILINE)
private val googleClientId = Regex("""\bgoogleClientId["']?\s*:\s*["']([^"']*)["']""")

/** Google's ids begin with the number of the project; the placeholder of the template does not. */
private val realClientId = Regex("""\d[\w-]*\.apps\.googleusercontent\.com""")

/**
 * Why this web build with accounts must not be published. [firebaseConfig] is the text of the firebase-config.js that
 * Gradle puts into the build, null without one. The messages never hold a value.
 */
internal fun webAccountProblems(sharedUrl: String, firebaseConfig: String?): List<String> = listOfNotNull(
    "GRADINGSCALE_SHARED_URL is not set: the app could not delete an account, sync or share".takeIf { sharedUrl.isBlank() },
    (
        "composeApp/src/wasmJsMain/resources/firebase-config.js is missing or has no real googleClientId: " +
            "neither the web app nor the desktop and Android apps could sign in with Google"
        ).takeIf { !hasGoogleClientId(firebaseConfig.orEmpty()) },
)

private fun hasGoogleClientId(firebaseConfig: String): Boolean =
    googleClientId.find(firebaseConfig.replace(comment, ""))
        ?.let { realClientId.matches(it.groupValues[1].trim()) } ?: false
