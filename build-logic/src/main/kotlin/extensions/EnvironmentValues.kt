/** One place for every value that differs, so that no module reads local.properties on its own in development. */
class EnvironmentValues(val baseUrl: String, val sharedUrl: String, val webAppUrl: String, val testAccounts: String)
