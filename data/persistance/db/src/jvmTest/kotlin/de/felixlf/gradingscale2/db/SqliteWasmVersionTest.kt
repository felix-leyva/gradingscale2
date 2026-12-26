package de.felixlf.gradingscale2.db

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The web database corrupts with sqlite-wasm 3.53 and does not load with 3.55 (see /build.gradle.kts). CI builds no
 * Wasm, so the yarn lock is checked here.
 */
class SqliteWasmVersionTest {

    @Test
    fun the_wasm_yarn_lock_holds_only_sqlite_3_54() {
        val lines = File("../../../kotlin-js-store/wasm/yarn.lock").readLines()

        val versions = lines.indices
            .filter { !lines[it].startsWith(" ") && "@sqlite.org/sqlite-wasm@" in lines[it] }
            .map { entry -> lines.drop(entry + 1).first { it.trim().startsWith("version ") }.substringAfter('"').substringBefore('"') }

        assertTrue(versions.isNotEmpty() && versions.all { it.startsWith("3.54.") }, "sqlite-wasm versions: $versions")
    }
}
