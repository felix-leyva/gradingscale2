private val comment = Regex("""/\*[\s\S]*?\*/|(?:^|\s)//.*""", RegexOption.MULTILINE)
private val googleClientId = Regex("""\bgoogleClientId["']?\s*:\s*["']([^"']*)["']""")

/** Google's ids begin with the number of the project; the placeholder of the template does not. */
private val realClientId = Regex("""\d[\w-]*\.apps\.googleusercontent\.com""")
private val projectNumber = Regex("""\bmessagingSenderId["']?\s*:\s*["'](\d+)["']""")

/**
 * Why this web build with accounts must not be published. [firebaseConfig] is the text of the firebase-config.js that
 * Gradle puts into the build, null without one. The messages never hold a value.
 */
internal fun webAccountProblems(sharedUrl: String, firebaseConfig: String?): List<String> {
    val config = firebaseConfig.orEmpty().replace(comment, "")
    val clientId = googleClientId.find(config)?.groupValues?.get(1)?.trim().orEmpty()
    val project = projectNumber.find(config)?.groupValues?.get(1)
    return listOfNotNull(
        "GRADINGSCALE_SHARED_URL is not set: the app could not delete an account, sync or share"
            .takeIf { sharedUrl.isBlank() },
        (
            "composeApp/src/wasmJsMain/resources/firebase-config.js is missing or has no real googleClientId: " +
                "neither the web app nor the desktop app could sign in with Google"
            ).takeIf { !realClientId.matches(clientId) },
        // The web config of the project which only hosts the site, with the client id added to it.
        (
            "composeApp/src/wasmJsMain/resources/firebase-config.js mixes two projects: googleClientId does not " +
                "belong to the project of messagingSenderId"
            ).takeIf { realClientId.matches(clientId) && project != null && !clientId.startsWith("$project-") },
    )
}
