package de.felixlf.gradingscale2.sync.fake

import kotlin.io.encoding.Base64
import kotlin.time.Clock

/**
 * An ID token without a signature, which only the fake server and the database emulator take. The address counts as
 * confirmed, as the rules will ask of an email account.
 */
fun unsignedIdToken(uid: String, provider: String): String {
    val now = Clock.System.now().epochSeconds
    val encoding = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

    fun part(json: String) = encoding.encode(json.encodeToByteArray())

    val claims = """{"iss":"https://securetoken.google.com/demo-gradingscale","aud":"demo-gradingscale",""" +
        """"sub":"$uid","user_id":"$uid","iat":$now,"exp":${now + 3600},""" +
        """"email_verified":true,"firebase":{"sign_in_provider":"$provider","identities":{}}}"""
    return "${part("""{"alg":"none","typ":"JWT"}""")}.${part(claims)}."
}
