package de.felixlf.gradingscale2.db.convergence

import kotlin.random.Random
import kotlin.test.fail

/** A [HardCase] on three devices with real rounds, once with each of the two editing devices first. The third only watches. */
internal class HardCaseRun(private val case: HardCase, private val server: () -> ConvergenceServer) {
    fun assertConverges() {
        val failures = listOf(false, true).mapNotNull { isSecondFirst ->
            val ledger = TeacherLedger()
            val problems = SeedSuite.problemsOf { SeedSuite.limited { problems(isSecondFirst, ledger) } }
            problems.takeIf { it.isNotEmpty() }?.let { found ->
                val order = if (isSecondFirst) "d2, d1, d3" else "d1, d2, d3"
                "${case.name}, synced in the order $order\n${found.joinToString("\n")}"
            }
        }
        if (failures.isNotEmpty()) fail(failures.joinToString("\n\n"))
    }

    private suspend fun problems(isSecondFirst: Boolean, ledger: TeacherLedger): List<ConvergenceProblem> {
        val uid = "case-${HardCases.all.indexOf(case)}-$isSecondFirst"
        return DeviceGroup.open(server(), uid, size = 3).use { group ->
            val choices = Choices(Random(seed = 0))
            group.start(ledger, choices)
            val teachers = group.worlds.map { TeacherAtDevice(it, ledger, choices) }
            case.prepare(teachers.first())
            group.devices.forEach { it.round() }
            case.unknownToThird(teachers[1])
            listOf(group.devices[1], group.devices[0]).forEach { it.round() }

            case.edits(teachers[0], teachers[1])
            check(teachers.take(2).all { it.hasChanged }) { "The script did not change anything on one device" }
            val editing = group.devices.take(2).let { if (isSecondFirst) it.reversed() else it }
            if (case.isRace) editing.first().line.onPage = { isLast -> if (isLast) editing.last().round() }
            val third = group.devices.last()
            // The one that had its round in between comes last: the third has to settle the conflict without it
            val order = if (case.isRace) listOf(editing.first(), third, editing.last()) else editing + third
            order.forEach {
                it.round()
                it.line.disarm()
                group.look(ledger)
            }

            val problems = group.ending(ledger, Tally()).problems()
            problems + group.worlds.mapNotNull { world ->
                case.wrongAt(HardCaseEnd(world, ledger, later = editing.last().world.deviceId))
                    ?.let { ConvergenceProblem(Check.CASE_OUTCOME, "${world.deviceId}: $it") }
            }
        }
    }
}
