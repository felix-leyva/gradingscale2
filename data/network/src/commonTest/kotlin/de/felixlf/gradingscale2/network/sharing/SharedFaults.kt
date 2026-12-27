package de.felixlf.gradingscale2.network.sharing

import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpMethod

/** A bad network between one test and its server. Faults which name a `PATCH` hit the next one only. */
class SharedFaults {
    var isOffline = false
    var losesNextPatchAnswer = false
    var dropsNextPatch = false

    val plugin = createClientPlugin("SharedFaults") {
        on(Send) { request ->
            check(!isOffline) { "No network" }
            val isPatch = request.method == HttpMethod.Patch
            if (isPatch && dropsNextPatch) {
                dropsNextPatch = false
                error("Never sent")
            }
            val call = proceed(request)
            if (isPatch && losesNextPatchAnswer) {
                losesNextPatchAnswer = false
                error("No answer")
            }
            call
        }
    }
}
