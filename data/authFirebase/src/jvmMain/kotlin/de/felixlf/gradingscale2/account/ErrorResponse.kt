package de.felixlf.gradingscale2.account

import kotlinx.serialization.Serializable

@Serializable
internal class ErrorResponse(val error: Body) {
    @Serializable
    class Body(val message: String)
}
