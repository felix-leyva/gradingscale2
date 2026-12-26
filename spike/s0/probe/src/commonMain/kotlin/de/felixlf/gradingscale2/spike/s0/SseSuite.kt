package de.felixlf.gradingscale2.spike.s0

/** Every scenario of AC-4 that runs without the real server, identical on all four engines. */
suspend fun runSseSuite(servers: ProbeServers): List<Row> = probeClient().use { client ->
    val node = EmulatorNode(client, servers.emulator, servers.namespace)
    emulatorScenarios(client, node) + fakeScenarios(client, servers.fake) + timeoutScenarios(servers.fake)
}

fun List<Observation>.saw(what: String) = any { it.what == what }

/** Server events only, without the probe's own notes. */
fun List<Observation>.events() = filterNot { it.what in setOf("open", "end", "error", "idle", "limit") }

/**
 * Scenarios that must hold. The two timeout scenarios hold when one client setting passes both: a quiet
 * stream survives and a silent one fails.
 */
fun failedScenarios(rows: List<Row>): List<String> {
    val (timeouts, others) = rows.partition { it.scenario.startsWith("keep-alive") || it.scenario == "silent stall" }
    val workingSetting = timeouts.groupBy { it.settings }.any { (_, both) -> both.size == 2 && both.all { it.passed } }
    return others.filterNot { it.passed || it.scenario.startsWith("measure:") }.map { it.scenario } +
        if (workingSetting) emptyList() else listOf("no client setting passes keep-alive and stall")
}
