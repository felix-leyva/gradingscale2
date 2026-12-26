package de.felixlf.gradingscale2.spike.s0

import io.ktor.client.HttpClient
import kotlin.time.Duration.Companion.seconds

private const val SETTINGS = "socket-timeout 60s"

/** Connect, multi-path patch, cancel by a rules change and a refused connect, all against the emulator. */
suspend fun emulatorScenarios(client: HttpClient, node: EmulatorNode): List<Row> =
    listOf(connect(client, node), defaultAccept(node), patch(client, node), cancel(client, node), refused(client, node))

/** Records what Ktor's own headers get; not an expectation, the finding behind [probeClient]'s default. */
private suspend fun defaultAccept(node: EmulatorNode): Row {
    prepare(node)
    val log = probeClient(eventStreamAcceptOnly = false).use { client ->
        probeStream(client, node.stream("node"), Scenario(limit = 10.seconds) { it.saw("put") })
    }
    return Row("measure: connect with Ktor's own Accept header", SETTINGS, log.saw("put"), log)
}

private suspend fun prepare(node: EmulatorNode) {
    node.rules(readable = true)
    node.put("node", """{"seeded":1}""")
}

private suspend fun connect(client: HttpClient, node: EmulatorNode): Row {
    prepare(node)
    val log = probeStream(client, node.stream("node"), Scenario(limit = 10.seconds) { it.saw("put") })
    val first = log.events().firstOrNull()
    val passed = first?.what == "put" && first.detail.contains("\"path\":\"/\"") && first.detail.contains("seeded")
    return Row("emulator connect", SETTINGS, passed, log)
}

private suspend fun patch(client: HttpClient, node: EmulatorNode): Row {
    prepare(node)
    val scenario = Scenario(
        limit = 4.seconds,
        onFirstEvent = { node.patch("node", """{"left/value":"l","right/value":"r"}""") },
    )
    val log = probeStream(client, node.stream("node"), scenario)
    val patches = log.filter { it.what == "patch" }
    val passed = patches.size == 1 && "left" in patches.first().detail && "right" in patches.first().detail
    return Row("emulator multi-path patch", SETTINGS, passed, log)
}

private suspend fun cancel(client: HttpClient, node: EmulatorNode): Row {
    prepare(node)
    val scenario = Scenario(limit = 10.seconds, onFirstEvent = { node.rules(readable = false) }) { it.saw("cancel") }
    val log = probeStream(client, node.stream("node"), scenario)
    node.rules(readable = true)
    return Row("emulator cancel on rules change", SETTINGS, log.saw("cancel"), log)
}

private suspend fun refused(client: HttpClient, node: EmulatorNode): Row {
    prepare(node)
    val log = probeStream(client, node.stream("closed"), Scenario(limit = 10.seconds))
    val passed = log.any { "status=401" in it.detail && "Permission denied" in it.detail }
    return Row("emulator 401 on connect", SETTINGS, passed, log)
}
