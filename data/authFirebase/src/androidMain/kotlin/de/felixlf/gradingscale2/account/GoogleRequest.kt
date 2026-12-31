package de.felixlf.gradingscale2.account

import java.net.URLEncoder

/** The address of Google's page. It asks for the email only (#279): any other scope brings name and picture along. */
internal fun googleRequest(clientId: String, returnAddress: String, attempt: GoogleAttempt): String {
    val parameters = listOf(
        "client_id" to clientId,
        "redirect_uri" to returnAddress,
        "response_type" to "id_token",
        "scope" to "openid email",
        "state" to attempt.state,
        "nonce" to attempt.nonceHash,
        // Without it Google silently takes the account which the browser knows.
        "prompt" to "select_account",
    )
    return parameters.joinToString("&", prefix = "https://accounts.google.com/o/oauth2/v2/auth?") { (name, value) ->
        "$name=${URLEncoder.encode(value, "UTF-8")}"
    }
}
