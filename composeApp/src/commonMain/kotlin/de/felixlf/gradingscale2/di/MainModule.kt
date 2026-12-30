package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.core.presentation.di.presentationModule
import de.felixlf.gradingscale2.core.ui.di.coreUiModule
import de.felixlf.gradingscale2.core.usecases.di.usecasesModule
import de.felixlf.gradingscale2.dbModule
import de.felixlf.gradingscale2.feature.account.di.accountFeatureModule
import de.felixlf.gradingscale2.feature.calculator.di.calculatorFeatureModule
import de.felixlf.gradingscale2.feature.classes.di.classesFeatureModule
import de.felixlf.gradingscale2.feature.export.di.exportFeatureModule
import de.felixlf.gradingscale2.feature.gradescales.di.gradeScalesFeatureModule
import de.felixlf.gradingscale2.feature.importer.di.importerFeatureModule
import de.felixlf.gradingscale2.feature.rubric.di.rubricFeatureModule
import de.felixlf.gradingscale2.feature.settings.di.settingsFeatureModule
import de.felixlf.gradingscale2.feature.sharing.di.sharingFeatureModule
import de.felixlf.gradingscale2.feature.weightedcalculator.di.weightedCalculatorFeatureModule
import de.felixlf.gradingscale2.network.di.networkModule
import de.felixlf.gradingscale2.sharedprefs.preferencesModule
import org.koin.dsl.module

val mainModule = module {
    includes(
        getApplicationModule(),
        authModule,
        dbModule,
        networkModule,
        presentationModule,
        coreUiModule,
        usecasesModule,
        calculatorFeatureModule,
        importerFeatureModule,
        weightedCalculatorFeatureModule,
        gradeScalesFeatureModule,
        rubricFeatureModule,
        classesFeatureModule,
        // Also with the release switch off: it creates nothing before it is asked, and AccountHost does not ask then.
        accountFeatureModule,
        sharingFeatureModule,
        exportFeatureModule,
        settingsFeatureModule,
        // In every build too: with the release switch off it makes a service that does nothing.
        syncModule,
        preferencesModule,
        diagnosticsModule,
    )
}
