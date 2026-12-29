package de.felixlf.gradingscale2.network.sharing

import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpMethod

/** A bad network between one test and its server. Faults which name a `PATCH` hit the next one only. */
class SharedFaults {
    var isOffline = false
    var losesNextPatchAnswer = false
    var dropsNextPatch = false

    /** Runs before the next `PATCH` leaves: what somebody else does between a look and a change. */
    var beforeNextPatch: (suspend () -> Unit)? = null

    /** Reads of an address which holds this get no answer. */
    var failsReadsOf: String? = null

    val plugin = createClientPlugin("SharedFaults") {
        on(Send) { request ->
            check(!isOffline) { "No network" }
            val lost = failsReadsOf
            check(lost == null || request.method != HttpMethod.Get || lost !in request.url.buildString()) { "No answer" }
            val isPatch = request.method == HttpMethod.Patch
            if (isPatch) beforeNextPatch?.also { beforeNextPatch = null }?.invoke()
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
