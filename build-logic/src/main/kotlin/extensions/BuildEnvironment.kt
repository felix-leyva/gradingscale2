/** What development adds to every name that a production build has too: application id, folders, keychain entries. */
const val DEVELOPMENT_SUFFIX = ".dev"

/** What a build may talk to (#374). [gradleName] is its name on the command line, in Sentry and in the web build. */
enum class BuildEnvironment(val gradleName: String) {
    Development("development"),
    Production("production"),
    ;

    /** Production keeps [productionName] for good: under it lies the data of everybody who has the app. */
    fun nameOf(productionName: String): String =
        if (this == Production) productionName else productionName + DEVELOPMENT_SUFFIX
}
