package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.BuildConfigs.ORGANIZATION
import de.felixlf.gradingscale2.BuildConfigs.PACKAGE_NAME
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import io.github.xxfast.kstore.file.FileCodec
import io.github.xxfast.kstore.storeOf
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import net.harawata.appdirs.AppDirsFactory
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import java.io.File
import java.nio.file.Path as NioPath

private const val PREFERENCES_FILE_NAME = "preferences.json"

/** Versions up to versionCode 1 named the folder after their versionCode, so a later one must not move it. */
private const val LEGACY_PREFERENCES_VERSION = "1"

internal fun legacyJvmPreferencesDir(): String =
    AppDirsFactory.getInstance().getUserDataDir(PACKAGE_NAME, LEGACY_PREFERENCES_VERSION, ORGANIZATION)

internal fun resolveJvmPreferencesDir(
    unversionedDir: String = AppDirsFactory.getInstance().getUserDataDir(PACKAGE_NAME, null, ORGANIZATION),
    legacyVersionedDir: String = legacyJvmPreferencesDir(),
): String {
    val targetDir = File(unversionedDir)
    val targetFile = File(targetDir, PREFERENCES_FILE_NAME)
    val legacyFile = File(legacyVersionedDir, PREFERENCES_FILE_NAME)
    if (!targetFile.exists() && legacyFile.exists() && targetFile.absolutePath != legacyFile.absolutePath) {
        runCatching {
            targetDir.mkdirs()
            legacyFile.copyTo(targetFile, overwrite = false)
        }
    }
    return unversionedDir
}

internal fun createJvmPreferenceStore(filesDir: String = resolveJvmPreferencesDir()): PreferenceStore {
    val files = Path(filesDir)
    with(SystemFileSystem) { if (!exists(files)) createDirectories(files) }
    val filePath = "$filesDir/$PREFERENCES_FILE_NAME"
    return storeOf(
        codec = ResilientCodec(FileCodec(file = Path(filePath), json = preferencesJson)),
        default = AppPreferences.default,
    )
}

private fun providePreferenceStore(): PreferenceStore = createJvmPreferenceStore()

/** Not beside the database: who copies the data folder must not take the id along. On Windows both can be in one folder. */
internal fun jvmInstallationIdDir(): NioPath =
    NioPath.of(AppDirsFactory.getInstance().getUserConfigDir(PACKAGE_NAME, null, ORGANIZATION))

private fun provideInstallationId(): InstallationId = StoredInstallationId(FileInstallationIdPlace(::jvmInstallationIdDir))

actual fun getPlatformPreferencesModule(): Module = module {
    single { create(::providePreferenceStore) }
    single { create(::provideInstallationId) }
}
