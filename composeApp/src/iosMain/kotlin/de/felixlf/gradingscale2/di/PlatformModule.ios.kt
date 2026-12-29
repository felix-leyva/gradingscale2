package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.device.IosOwnDevice
import de.felixlf.gradingscale2.device.IosSystemTime
import de.felixlf.gradingscale2.device.LentBackgroundTime
import de.felixlf.gradingscale2.device.SystemTime
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.export.ExportFolder
import de.felixlf.gradingscale2.export.IosExportFileSaver
import de.felixlf.gradingscale2.export.IosTableClipboardExporter
import de.felixlf.gradingscale2.export.ShareSheet
import de.felixlf.gradingscale2.utils.DefaultDispatcherProvider
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

private fun provideAppVisibilityState() = AppVisibilityState(runsWhileHidden = false)

actual fun getApplicationModule() =
    module {
        single<DefaultDispatcherProvider>() bind DispatcherProvider::class
        single<IosTableClipboardExporter>() bind TableClipboardExporter::class
        single<ExportFolder>()
        single<ShareSheet>()
        single<IosExportFileSaver>() bind ExportFileSaver::class
        single { create(::provideAppVisibilityState) } bind AppVisibility::class
        single<IosSystemTime>() bind SystemTime::class
        single<LentBackgroundTime>() bind BackgroundTime::class
        single<IosOwnDevice>() bind OwnDevice::class
    }
