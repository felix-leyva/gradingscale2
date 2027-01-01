import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.net.URI
import java.net.URISyntaxException

/** Google's number for a web client. Android asks for a token under its id, `default_web_client_id`. */
private const val WEB_CLIENT_TYPE = "3"

/**
 * Why this Android build must not go to Play. A part of the accounts whose address is missing is left out of the app
 * without a word, so only a check before the upload can tell. The messages never hold a value: CI logs are public.
 * [packageName] is the published application id.
 */
internal fun publicationProblems(
    isSigned: Boolean,
    addresses: EnvironmentValues,
    hasAccountFeatures: Boolean,
    googleServicesJson: String?,
    packageName: String,
): List<String> = listOfNotNull(
    (
        "release signing is not configured (set -Pgradingscale.signingFile, ANDROID_KEYSTORE_* env vars, " +
            "or ~/.config/gradingscale2/release/signing.properties)"
        ).takeIf { !isSigned },
    "GRADINGSCALE_BASE_URL is not set in the environment or in local.properties".takeIf { addresses.baseUrl.isBlank() },
) + if (hasAccountFeatures) accountProblems(addresses, googleServicesJson, packageName) else emptyList()

private fun accountProblems(addresses: EnvironmentValues, googleServicesJson: String?, packageName: String) = listOfNotNull(
    "GRADINGSCALE_SHARED_URL is not set: the app could not delete an account, sync or share"
        .takeIf { addresses.sharedUrl.isBlank() },
    "GRADINGSCALE_WEB_APP_URL is not a plain https address: the app would have no Google button"
        .takeIf { !isPlainHttps(addresses.webAppUrl) },
    "google-services.json has no web OAuth client for $packageName: the app would have no Google button"
        .takeIf { !hasWebClient(googleServicesJson, packageName) },
)

/** As strict as `googleReturnAddress` of `:data:authFirebase`, which this build does not know. */
private fun isPlainHttps(address: String): Boolean =
    try {
        val uri = URI(address.trim().trimEnd('/'))
        uri.scheme == "https" && !uri.host.isNullOrEmpty() &&
            uri.rawQuery == null && uri.rawFragment == null && uri.rawUserInfo == null
    } catch (_: URISyntaxException) {
        false
    }

private fun hasWebClient(googleServicesJson: String?, packageName: String): Boolean =
    try {
        val config = Gson().fromJson(googleServicesJson.orEmpty(), JsonObject::class.java) ?: JsonObject()
        (googleClientOf(config, packageName)?.getAsJsonArray("oauth_client") ?: JsonArray())
            .map { it.asJsonObject }
            .any { it.get("client_type")?.asString == WEB_CLIENT_TYPE && !it.get("client_id")?.asString.isNullOrBlank() }
    } catch (_: RuntimeException) {
        // Gson has no common type for "no JSON", "this part is missing" and "it is something else".
        false
    }
