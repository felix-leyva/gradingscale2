package de.felixlf.gradingscale2.sync.fake

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The line between one device and the [FakeSyncServer], with the ways a request and its answer get lost. */
class FakeNetwork {
    private val reachable = MutableStateFlow(true)
    private var fault = Fault.None
    private var held: (() -> Unit)? = null

    val isOnline: StateFlow<Boolean> = reachable.asStateFlow()

    /** How many requests left the device, also those which never arrived. */
    var requestCount: Int = 0
        private set

    fun setOnline(isOnline: Boolean) {
        reachable.value = isOnline
    }

    /** The next request arrives and is applied, but its answer is lost. */
    fun loseNextAnswer() {
        fault = Fault.LoseAnswer
    }

    /** The next request never arrives. */
    fun dropNextRequest() {
        fault = Fault.Drop
    }

    /** The next request gets no answer and arrives only with [deliverHeld]: a late duplicate. */
    fun holdNextRequest() {
        fault = Fault.Hold
    }

    fun deliverHeld() {
        checkNotNull(held) { "Nothing is held" }.invoke()
        held = null
    }

    /** Returns the answer to [request], or `null` if none comes back. */
    internal fun <T : Any> exchange(request: () -> T): T? {
        if (!reachable.value) return null
        requestCount++
        val current = fault
        fault = Fault.None
        return when (current) {
            Fault.None -> request()
            Fault.LoseAnswer -> {
                request()
                null
            }
            Fault.Drop -> null
            Fault.Hold -> {
                held = { request() }
                null
            }
        }
    }

    private enum class Fault { None, LoseAnswer, Drop, Hold }
}
