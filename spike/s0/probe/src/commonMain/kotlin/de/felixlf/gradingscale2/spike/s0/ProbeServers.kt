package de.felixlf.gradingscale2.spike.s0

/** Where the two local servers are, seen from the platform under test. */
data class ProbeServers(val fake: String, val emulator: String, val namespace: String) {
    companion object {
        fun at(host: String, platform: String) =
            ProbeServers("http://$host:8765/s", "http://$host:9000", "demo-gradingscale-s0-$platform")
    }
}
