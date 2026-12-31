package de.felixlf.gradingscale2.account

import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.OAuthProvider

/** From the ID token alone, which [checkedIdToken] has looked at. */
internal fun googleCredential(token: GoogleIdToken): AuthCredential =
    OAuthProvider.newCredentialBuilder("google.com").setIdTokenWithRawNonce(token.idToken, token.rawNonce).build()
