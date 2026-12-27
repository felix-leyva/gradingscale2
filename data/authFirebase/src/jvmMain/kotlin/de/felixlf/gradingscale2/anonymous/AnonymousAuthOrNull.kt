@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.anonymous

import de.felixlf.gradingscale2.AuthGateway

/** No gateway without an API key: a build without google-services.json must not send requests which can only fail. */
internal fun anonymousAuthOrNull(apiKey: String, create: () -> AuthGateway): AuthGateway? =
    if (apiKey.isBlank()) null else create()
