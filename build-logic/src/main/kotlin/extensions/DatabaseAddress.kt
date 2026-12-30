import java.net.URI
import java.net.URISyntaxException

/**
 * Tells the databases apart by their name, so that a computer without any list, such as CI, decides right too. A
 * production database must therefore never be named `…-test` or `…-dev`.
 */
object DatabaseAddress {
    /** The two forms Firebase gives out. More parts in the host would hide the real name of the database. */
    private val instanceHost = Regex("""([a-z0-9-]+)(?:\.firebaseio\.com|\.[a-z0-9-]+\.firebasedatabase\.app)""")
    private val developmentName = Regex(""".*-(?:test|dev)""")
    private val httpsPorts = setOf(-1, 443)

    /** Null for neither: no https, a path, user info, another host. See firebase/database-addresses.json for the cases. */
    fun environmentOf(address: String): BuildEnvironment? {
        val uri = parsed(address) ?: return null
        val name = instanceNameOf(uri)
        return when {
            name != null && developmentName.matches(name) -> BuildEnvironment.Development
            name != null -> BuildEnvironment.Production
            isInvented(uri) || isEmulator(uri) -> BuildEnvironment.Development
            else -> null
        }
    }

    /** Returns the trimmed address, "" for a blank one. The error names [variable], never the value: CI logs are public. */
    fun require(environment: BuildEnvironment, variable: String, address: String?): String {
        val trimmed = address.orEmpty().trim()
        if (trimmed.isEmpty()) return ""
        val found = requireNotNull(environmentOf(trimmed)) { "$variable is not the address of a database" }
        require(found == environment) {
            "$variable names a ${found.gradleName} database, but this is a ${environment.gradleName} build"
        }
        return trimmed
    }

    private fun parsed(address: String): URI? =
        try {
            URI(address.trim())
        } catch (_: URISyntaxException) {
            null
        }

    private fun instanceNameOf(uri: URI): String? =
        uri.takeIf { isHttps(it) && hasOnlyHost(it) && it.port in httpsPorts }
            ?.let { instanceHost.matchEntire(it.host.orEmpty().lowercase()) }
            ?.let { it.groupValues[1] }

    /** `.invalid` never leads anywhere (RFC 2606). */
    private fun isInvented(uri: URI) =
        isHttps(uri) && hasOnlyHost(uri) && uri.host.orEmpty().lowercase().endsWith(".invalid")

    /** The emulator takes the name of the database as a query. */
    private fun isEmulator(uri: URI) = ThisComputer.isHostOf(uri) && hasNoPath(uri) && uri.rawFragment == null

    private fun isHttps(uri: URI) = uri.scheme.equals("https", ignoreCase = true)

    private fun hasOnlyHost(uri: URI) =
        hasNoPath(uri) && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null

    private fun hasNoPath(uri: URI) = uri.rawPath.orEmpty() in setOf("", "/")
}
