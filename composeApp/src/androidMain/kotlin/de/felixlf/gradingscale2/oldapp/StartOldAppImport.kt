package de.felixlf.gradingscale2.oldapp

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.old_app_import_failed
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.Koin

/** Brings over the data of the app that this one replaces on Google Play. Call it once per process, after Koin starts. */
fun Koin.startOldAppImport() {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        // First the built-in scales, as on a new install: they get their fixed sort keys only while no other scale is stored.
        get<GetAllGradeScalesUseCase>().invoke().first()
        if (get<OldAppImport>().run() is OldAppImportResult.Failed) {
            get<ShowSnackbarUseCase>().invoke(
                message = Res.string.old_app_import_failed,
                actionLabel = null,
                duration = ShowSnackbarUseCase.SnackbarDuration.Long,
            )
        }
    }
}
