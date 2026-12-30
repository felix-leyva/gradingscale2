package de.felixlf.gradingscale2.db

import kotlin.test.Test
import kotlin.test.assertEquals

class WebDatabaseNamesTest {
    /** Literal, because the data of the released web app lies there. */
    @Test
    fun production_keeps_the_released_names() {
        val names = WebDatabaseNames(isDevelopment = false)

        assertEquals("gradingscale.db", names.file)
        assertEquals("gradingscale-db", names.lock)
    }

    @Test
    fun development_has_its_own_file_and_lock() {
        val names = WebDatabaseNames(isDevelopment = true)

        assertEquals("gradingscale-dev.db", names.file)
        assertEquals("gradingscale-db-dev", names.lock)
    }
}
