package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.daos.SeenCoachMarksDao
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

val preferencesModule = module {
    includes(getPlatformPreferencesModule())
    single<PreferencesDaoImpl>() bind PreferencesDao::class
    single<SignedInAccountDaoImpl>() bind SignedInAccountDao::class
    single<AccountDeletionDaoImpl>() bind AccountDeletionDao::class
    single<SeenCoachMarksDaoImpl>() bind SeenCoachMarksDao::class
}

expect fun getPlatformPreferencesModule(): Module
