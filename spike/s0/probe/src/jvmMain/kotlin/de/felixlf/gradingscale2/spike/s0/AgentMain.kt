package de.felixlf.gradingscale2.spike.s0

import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess

/** Desktop agent of the real-server check: `AgentMain <control server URL>`. */
fun main(args: Array<String>) {
    runBlocking { runAgent(args.single(), "desktop") }
    exitProcess(0)
}
