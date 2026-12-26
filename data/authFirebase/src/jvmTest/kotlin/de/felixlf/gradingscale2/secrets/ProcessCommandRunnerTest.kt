package de.felixlf.gradingscale2.secrets

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

class ProcessCommandRunnerTest {
    private val hasShell = File("/bin/sh").canExecute()

    @Test
    fun passesStandardInputAndReturnsExitCodeAndOutput() {
        if (!hasShell) return

        val result = ProcessCommandRunner().run(listOf("/bin/sh", "-c", "read line; echo \"got \$line\"; exit 3"), stdin = "value\n")

        assertEquals(3, result?.exitCode)
        assertEquals("got value\n", result?.stdout)
    }

    @Test
    fun programWhichDoesNotEndIsStopped() {
        if (!hasShell) return
        var result: CommandResult? = null

        val elapsed = measureTime {
            result = ProcessCommandRunner(timeout = 100.milliseconds).run(listOf("/bin/sh", "-c", "exec sleep 30"), stdin = null)
        }

        assertNull(result)
        assertTrue(elapsed.inWholeSeconds < 10)
    }

    @Test
    fun missingProgramGivesNoResult() {
        assertNull(ProcessCommandRunner().run(listOf("/does/not/exist"), stdin = null))
    }
}
