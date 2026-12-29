package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SelfSyncingDevice
import de.felixlf.gradingscale2.db.SyncWorld

/** What a random run does to one [SelfSyncingDevice], and whether it had an effect. */
internal class WorkingDevice(val device: SelfSyncingDevice) {
    val world: SyncWorld = device.world
    private val network = world.network
    private val effects = mutableListOf<Fault>()
    private var armed: Fault? = null
    private var requestsBeforeFault = 0
    private var askedBefore = 0

    fun open() = device.openApp()

    fun kill() = device.killApp()

    fun reopen() {
        kill()
        open()
        effects += Fault.APP_KILLED
    }

    fun toggleOnline(): Boolean {
        network.setOnline(!network.isOnline.value)
        return network.isOnline.value
    }

    fun toggleVisible(): Boolean {
        device.isVisible.value = !device.isVisible.value
        if (!device.isVisible.value) effects += Fault.HIDDEN
        return device.isVisible.value
    }

    /** Also hits a request of the doorbell, if that one is next. */
    fun arm(fault: Fault) {
        if (fault == Fault.LOST_ANSWER) network.loseNextAnswer() else network.dropNextRequest()
        armed = fault
        requestsBeforeFault = network.requestCount
    }

    /** What took effect since the last call. Offline counts if a round asked for something meanwhile. */
    fun takeEffects(): List<Fault> {
        val hit = armed.takeIf { network.requestCount > requestsBeforeFault }
        if (hit != null) armed = null
        val offline = Fault.OFFLINE.takeIf { !network.isOnline.value && device.requests.size > askedBefore }
        askedBefore = device.requests.size
        return (effects + listOfNotNull(hit, offline)).also { effects.clear() }
    }

    fun endFaults() {
        network.setOnline(true)
        device.isVisible.value = true
    }
}
