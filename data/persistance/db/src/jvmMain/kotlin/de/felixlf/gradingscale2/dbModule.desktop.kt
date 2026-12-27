@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2

import arrow.core.Some
import de.felixlf.gradingscale2.db.DriverFactory
import de.felixlf.gradingscale2.db.JVMDriverFactory
import de.felixlf.gradingscale2.entities.daos.localdata.OldDataCopies
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** The desktop app never kept its data anywhere but in this database. */
private fun provideOldDataCopies(): OldDataCopies = OldDataCopies { Some(Unit) }

internal actual fun getDbPlatformModule(): Module =
    module {
        single<JVMDriverFactory>() bind DriverFactory::class
        includes(sqlDaoModule)
        single { create(::provideOldDataCopies) }
    }
