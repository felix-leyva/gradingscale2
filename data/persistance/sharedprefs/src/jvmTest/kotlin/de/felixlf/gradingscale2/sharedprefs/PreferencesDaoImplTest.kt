package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreferencesDaoImplTest {

    @Test
    fun setLastSelectedGradeScaleId_returns_None_when_store_encode_throws() = runTest {
        val failingCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                throw IllegalStateException("Disk full")
            }

            override suspend fun decode(): AppPreferences? = null
        }
        val store = storeOf(default = AppPreferences.default, codec = failingCodec)
        val sut = PreferencesDaoImpl(preferencesStore = store)

        val result = sut.setLastSelectedGradeScaleId("scale-1")

        assertTrue(result.isNone())
    }

    @Test
    fun setLastSelectedGradeScaleId_persists_value_on_success() = runTest {
        var stored: AppPreferences? = null
        val inMemoryCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                stored = value
            }

            override suspend fun decode(): AppPreferences? = stored
        }
        val store = storeOf(default = AppPreferences.default, codec = inMemoryCodec)
        val sut = PreferencesDaoImpl(preferencesStore = store)

        val result = sut.setLastSelectedGradeScaleId("scale-1")

        assertTrue(result.isSome())
        assertEquals("scale-1", sut.getLastSelectedGradeScaleId().first())
    }

    @Test
    fun file_preference_store_ignores_unknown_json_keys_and_recovers_from_corrupted_file_A3_12() = runTest {
        val tempDir = Files.createTempDirectory("prefs-a3-12")
        try {
            val prefsFile = tempDir.resolve("preferences.json").toFile()
            // 1. Unknown JSON key from future version must not crash decoding
            prefsFile.writeText("""{"lastSelectedGradeScaleId":"scale-future","unknownFutureKey":42}""")
            val storeWithUnknownKeys = createJvmPreferenceStore(tempDir.toAbsolutePath().toString())
            val dao1 = PreferencesDaoImpl(storeWithUnknownKeys)
            assertEquals("scale-future", dao1.getLastSelectedGradeScaleId().first())

            // 2. Truncated / corrupted JSON must recover to AppPreferences.default instead of throwing SerializationException
            prefsFile.writeText("{corrupted-json")
            val storeWithCorruptedFile = createJvmPreferenceStore(tempDir.toAbsolutePath().toString())
            val dao2 = PreferencesDaoImpl(storeWithCorruptedFile)
            assertNull(dao2.getLastSelectedGradeScaleId().first())

            // And subsequent writes after corruption recovery must succeed
            assertTrue(dao2.setLastSelectedGradeScaleId("scale-recovered").isSome())
            assertEquals("scale-recovered", dao2.getLastSelectedGradeScaleId().first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun resolveJvmPreferencesDir_uses_unversioned_dir_and_migrates_legacy_versioned_preferences_A3_16() = runTest {
        val tempRoot = Files.createTempDirectory("prefs-a3-16")
        try {
            val unversionedDir = tempRoot.resolve("unversioned").toFile()
            val legacyVersionedDir = tempRoot.resolve("1").toFile().apply { mkdirs() }
            val legacyFile = legacyVersionedDir.resolve("preferences.json")
            legacyFile.writeText("""{"lastSelectedGradeScaleId":"legacy-scale-id"}""")

            val resolvedDir = resolveJvmPreferencesDir(
                unversionedDir = unversionedDir.absolutePath,
                legacyVersionedDir = legacyVersionedDir.absolutePath,
            )
            assertEquals(unversionedDir.absolutePath, resolvedDir, "A3-16: Desktop preferences must use unversioned directory")

            val store = createJvmPreferenceStore(resolvedDir)
            val dao = PreferencesDaoImpl(store)
            assertEquals(
                "legacy-scale-id",
                dao.getLastSelectedGradeScaleId().first(),
                "A3-16: Must migrate existing preferences.json from versioned folder",
            )
        } finally {
            tempRoot.toFile().deleteRecursively()
        }
    }

    @Test
    fun legacyJvmPreferencesDir_stays_the_folder_of_versionCode_1_after_later_releases() {
        assertEquals("1", File(legacyJvmPreferencesDir()).name)
    }

    private fun inMemoryDao(initial: AppPreferences? = null): PreferencesDaoImpl {
        var stored: AppPreferences? = initial
        val codec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                stored = value
            }

            override suspend fun decode(): AppPreferences? = stored
        }
        return PreferencesDaoImpl(preferencesStore = storeOf(default = AppPreferences.default, codec = codec))
    }

    @Test
    fun gradingAutoAdvance_defaultStore_isTrue() = runTest {
        assertEquals(true, inMemoryDao().getGradingAutoAdvance().first())
    }

    @Test
    fun gradingAutoAdvance_persistsFalse_andKeepsTheSelectedScale() = runTest {
        val sut = inMemoryDao()
        assertTrue(sut.setLastSelectedGradeScaleId("scale-1").isSome())

        assertTrue(sut.setGradingAutoAdvance(false).isSome())

        assertEquals(false, sut.getGradingAutoAdvance().first())
        assertEquals("scale-1", sut.getLastSelectedGradeScaleId().first())

        assertTrue(sut.setLastSelectedGradeScaleId("scale-2").isSome())
        assertEquals(false, sut.getGradingAutoAdvance().first())
    }

    @Test
    fun gradingAutoAdvance_storeWithoutValue_readsTrue() = runTest {
        val failingCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) = Unit

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = PreferencesDaoImpl(preferencesStore = storeOf(codec = failingCodec))
        assertEquals(true, sut.getGradingAutoAdvance().first())
    }

    @Test
    fun gradingAutoAdvance_returnsNone_whenStoreEncodeThrows() = runTest {
        val failingCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                throw IllegalStateException("Disk full")
            }

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = PreferencesDaoImpl(preferencesStore = storeOf(default = AppPreferences.default, codec = failingCodec))
        assertTrue(sut.setGradingAutoAdvance(false).isNone())
    }

    @Test
    fun gradingAutoAdvance_fileWrittenBeforeTheKeyExisted_decodesToTrue() = runTest {
        val tempDir = Files.createTempDirectory("prefs-auto-advance")
        try {
            tempDir.resolve("preferences.json").toFile().writeText("""{"lastSelectedGradeScaleId":"s"}""")
            val dao = PreferencesDaoImpl(createJvmPreferenceStore(tempDir.toAbsolutePath().toString()))
            assertEquals(true, dao.getGradingAutoAdvance().first())
            assertEquals("s", dao.getLastSelectedGradeScaleId().first())

            assertTrue(dao.setGradingAutoAdvance(false).isSome())
            val reopened = PreferencesDaoImpl(createJvmPreferenceStore(tempDir.toAbsolutePath().toString()))
            assertEquals(false, reopened.getGradingAutoAdvance().first())
            assertEquals("s", reopened.getLastSelectedGradeScaleId().first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun gradingAxesSwapped_defaultStore_isFalse() = runTest {
        assertEquals(false, inMemoryDao().getGradingAxesSwapped().first())
    }

    @Test
    fun gradingAxesSwapped_persistsTrue_andKeepsTheOtherPreferences() = runTest {
        val sut = inMemoryDao()
        assertTrue(sut.setLastSelectedGradeScaleId("scale-1").isSome())
        assertTrue(sut.setGradingAutoAdvance(false).isSome())

        assertTrue(sut.setGradingAxesSwapped(true).isSome())

        assertEquals(true, sut.getGradingAxesSwapped().first())
        assertEquals(false, sut.getGradingAutoAdvance().first())
        assertEquals("scale-1", sut.getLastSelectedGradeScaleId().first())

        assertTrue(sut.setGradingAutoAdvance(true).isSome())
        assertEquals(true, sut.getGradingAxesSwapped().first())
    }

    @Test
    fun gradingAxesSwapped_storeWithoutValue_readsFalse() = runTest {
        val emptyCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) = Unit

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = PreferencesDaoImpl(preferencesStore = storeOf(codec = emptyCodec))
        assertEquals(false, sut.getGradingAxesSwapped().first())
    }

    @Test
    fun gradingAxesSwapped_returnsNone_whenStoreEncodeThrows() = runTest {
        val failingCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                throw IllegalStateException("Disk full")
            }

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = PreferencesDaoImpl(preferencesStore = storeOf(default = AppPreferences.default, codec = failingCodec))
        assertTrue(sut.setGradingAxesSwapped(true).isNone())
    }

    @Test
    fun gradingAxesSwapped_fileWrittenBeforeTheKeyExisted_decodesToFalse() = runTest {
        val tempDir = Files.createTempDirectory("prefs-axes-swapped")
        try {
            tempDir.resolve("preferences.json").toFile().writeText("""{"lastSelectedGradeScaleId":"s","gradingAutoAdvance":false}""")
            val dao = PreferencesDaoImpl(createJvmPreferenceStore(tempDir.toAbsolutePath().toString()))
            assertEquals(false, dao.getGradingAxesSwapped().first())
            assertEquals(false, dao.getGradingAutoAdvance().first())

            assertTrue(dao.setGradingAxesSwapped(true).isSome())
            val reopened = PreferencesDaoImpl(createJvmPreferenceStore(tempDir.toAbsolutePath().toString()))
            assertEquals(true, reopened.getGradingAxesSwapped().first())
            assertEquals(false, reopened.getGradingAutoAdvance().first())
            assertEquals("s", reopened.getLastSelectedGradeScaleId().first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun acceptedSharingRules_defaultStore_isNull() = runTest {
        assertNull(inMemoryDao().getAcceptedSharingRules().first())
    }

    @Test
    fun acceptedSharingRules_persistsTheVersion_andKeepsTheOtherPreferences() = runTest {
        val sut = inMemoryDao()
        assertTrue(sut.setLastSelectedGradeScaleId("scale-1").isSome())
        assertTrue(sut.setGradingAutoAdvance(false).isSome())

        assertTrue(sut.setAcceptedSharingRules(2).isSome())

        assertEquals(2, sut.getAcceptedSharingRules().first())
        assertEquals("scale-1", sut.getLastSelectedGradeScaleId().first())
        assertEquals(false, sut.getGradingAutoAdvance().first())

        assertTrue(sut.setLastSelectedGradeScaleId("scale-2").isSome())
        assertEquals(2, sut.getAcceptedSharingRules().first())
    }

    /** The rules are accepted for the device, so whoever signs out or deletes the account leaves them accepted. */
    @Test
    fun acceptedSharingRules_stayWhenTheAccountOfTheDeviceIsForgotten() = runTest {
        var stored: AppPreferences? = AppPreferences.default.copy(acceptedSharingRules = 2)
        val codec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                stored = value
            }

            override suspend fun decode(): AppPreferences? = stored
        }
        val store = storeOf(default = AppPreferences.default, codec = codec)

        assertTrue(SignedInAccountDaoImpl(store).setSignedInAccount(null).isSome())
        assertTrue(AccountDeletionDaoImpl(store).setPendingDeletion(null).isSome())

        assertEquals(2, PreferencesDaoImpl(store).getAcceptedSharingRules().first())
    }

    @Test
    fun acceptedSharingRules_returnsNone_whenStoreEncodeThrows() = runTest {
        val failingCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                throw IllegalStateException("Disk full")
            }

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = PreferencesDaoImpl(preferencesStore = storeOf(default = AppPreferences.default, codec = failingCodec))
        assertTrue(sut.setAcceptedSharingRules(1).isNone())
    }

    @Test
    fun acceptedSharingRules_fileWrittenBeforeTheKeyExisted_decodesToNull() = runTest {
        val tempDir = Files.createTempDirectory("prefs-sharing-rules")
        try {
            tempDir.resolve("preferences.json").toFile().writeText("""{"lastSelectedGradeScaleId":"s","gradingAxesSwapped":true}""")
            val dao = PreferencesDaoImpl(createJvmPreferenceStore(tempDir.toAbsolutePath().toString()))
            assertNull(dao.getAcceptedSharingRules().first())

            assertTrue(dao.setAcceptedSharingRules(1).isSome())
            val reopened = PreferencesDaoImpl(createJvmPreferenceStore(tempDir.toAbsolutePath().toString()))
            assertEquals(1, reopened.getAcceptedSharingRules().first())
            assertEquals(true, reopened.getGradingAxesSwapped().first())
            assertEquals("s", reopened.getLastSelectedGradeScaleId().first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun chosenGradePercentage_defaultStore_isLowest() = runTest {
        assertEquals(CalculationSettings(ChosenGradePercentage.Lowest), inMemoryDao().getCalculationSettings().first())
    }

    @Test
    fun chosenGradePercentage_everyOptionSurvivesAReopenedFile_andKeepsTheOtherPreferences() = runTest {
        ChosenGradePercentage.entries.forEach { option ->
            withPreferencesFile("""{"lastSelectedGradeScaleId":"s","gradingAutoAdvance":false}""") { open ->
                assertTrue(open().setChosenGradePercentage(option).isSome())

                val reopened = open()
                assertEquals(option, reopened.getCalculationSettings().first().chosenGrade)
                assertEquals("s", reopened.getLastSelectedGradeScaleId().first())
                assertEquals(false, reopened.getGradingAutoAdvance().first())
            }
        }
    }

    @Test
    fun chosenGradePercentage_missingAndNullAreLowest() = runTest {
        listOf(
            """{"lastSelectedGradeScaleId":"s"}""",
            """{"lastSelectedGradeScaleId":"s","chosenGradePercentage":null}""",
        ).forEach { file ->
            withPreferencesFile(file) { open ->
                assertEquals(CalculationSettings(), open().getCalculationSettings().first(), file)
                assertEquals("s", open().getLastSelectedGradeScaleId().first(), file)
            }
        }
    }

    /** A file that cannot be decoded is erased: an option of a newer version must not sign the teacher out. */
    @Test
    fun chosenGradePercentage_unknownNameIsLowest_andNothingElseIsLost() = runTest {
        val file = """{"lastSelectedGradeScaleId":"s","gradingAutoAdvance":false,"chosenGradePercentage":"Random",""" +
            """"signedInAccount":{"uid":"u1","email":"a@b.invalid","provider":"Google","isEmailConfirmed":true}}"""
        val tempDir = Files.createTempDirectory("prefs-unknown-option")
        try {
            tempDir.resolve("preferences.json").toFile().writeText(file)
            val store = createJvmPreferenceStore(tempDir.toAbsolutePath().toString())
            val dao = PreferencesDaoImpl(store)

            assertEquals(CalculationSettings(), dao.getCalculationSettings().first())
            assertEquals("s", dao.getLastSelectedGradeScaleId().first())
            assertEquals(false, dao.getGradingAutoAdvance().first())
            assertEquals("u1", SignedInAccountDaoImpl(store).getSignedInAccount().first()?.uid)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    /** The option belongs to the device, so whoever signs out or deletes the account leaves it. */
    @Test
    fun chosenGradePercentage_staysWhenTheAccountOfTheDeviceIsForgotten() = runTest {
        var stored: AppPreferences? = AppPreferences.default
        val codec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                stored = value
            }

            override suspend fun decode(): AppPreferences? = stored
        }
        val store = storeOf(default = AppPreferences.default, codec = codec)
        assertTrue(PreferencesDaoImpl(store).setChosenGradePercentage(ChosenGradePercentage.Highest).isSome())
        val deletion = PendingAccountDeletion(uid = "u1", removesLocalData = true, stage = AccountDeletionStage.Online)

        assertTrue(SignedInAccountDaoImpl(store).setSignedInAccount(null).isSome())
        assertTrue(AccountDeletionDaoImpl(store).setPendingDeletion(deletion).isSome())
        assertTrue(AccountDeletionDaoImpl(store).setPendingDeletion(null).isSome())

        assertEquals(ChosenGradePercentage.Highest, PreferencesDaoImpl(store).getCalculationSettings().first().chosenGrade)
    }

    @Test
    fun chosenGradePercentage_returnsNone_whenStoreEncodeThrows() = runTest {
        val failingCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                throw IllegalStateException("Disk full")
            }

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = PreferencesDaoImpl(preferencesStore = storeOf(default = AppPreferences.default, codec = failingCodec))
        assertTrue(sut.setChosenGradePercentage(ChosenGradePercentage.Middle).isNone())
        assertEquals(CalculationSettings(), sut.getCalculationSettings().first())
    }

    @Test
    fun shownDecimals_everyOptionSurvivesAReopenedFile_andKeepsTheOtherPreferences() = runTest {
        ShownDecimals.entries.forEach { option ->
            withPreferencesFile("""{"lastSelectedGradeScaleId":"s","chosenGradePercentage":"Middle"}""") { open ->
                assertTrue(open().setShownDecimals(option).isSome())

                assertEquals(CalculationSettings(ChosenGradePercentage.Middle, option), open().getCalculationSettings().first())
                assertEquals("s", open().getLastSelectedGradeScaleId().first())
            }
        }
    }

    @Test
    fun shownDecimals_stayWhenTheChosenGradeChanges() = runTest {
        withPreferencesFile("""{"lastSelectedGradeScaleId":"s","shownDecimals":"Whole"}""") { open ->
            assertTrue(open().setChosenGradePercentage(ChosenGradePercentage.Highest).isSome())

            assertEquals(
                CalculationSettings(ChosenGradePercentage.Highest, ShownDecimals.Whole),
                open().getCalculationSettings().first(),
            )
        }
    }

    @Test
    fun shownDecimals_missingAndNullAreTwo() = runTest {
        listOf(
            """{"lastSelectedGradeScaleId":"s"}""",
            """{"lastSelectedGradeScaleId":"s","shownDecimals":null}""",
        ).forEach { file ->
            withPreferencesFile(file) { open ->
                assertEquals(ShownDecimals.Two, open().getCalculationSettings().first().decimals, file)
                assertEquals("s", open().getLastSelectedGradeScaleId().first(), file)
            }
        }
    }

    /** Each of the two is read on its own, and neither makes the file undecodable: such a file is erased. */
    @Test
    fun calculationSettings_unknownNameInOneKeepsTheOther_andTheAccount() = runTest {
        val account = """"signedInAccount":{"uid":"u1","email":"a@b.invalid","provider":"Google","isEmailConfirmed":true}"""
        mapOf(
            """"chosenGradePercentage":"Highest","shownDecimals":"Three"""" to
                CalculationSettings(ChosenGradePercentage.Highest, ShownDecimals.Two),
            """"chosenGradePercentage":"Random","shownDecimals":"One"""" to
                CalculationSettings(ChosenGradePercentage.Lowest, ShownDecimals.One),
        ).forEach { (names, expected) ->
            val tempDir = Files.createTempDirectory("prefs-unknown-decimals")
            try {
                tempDir.resolve("preferences.json").toFile().writeText("""{"lastSelectedGradeScaleId":"s",$names,$account}""")
                val store = createJvmPreferenceStore(tempDir.toAbsolutePath().toString())

                assertEquals(expected, PreferencesDaoImpl(store).getCalculationSettings().first(), names)
                assertEquals("u1", SignedInAccountDaoImpl(store).getSignedInAccount().first()?.uid, names)
            } finally {
                tempDir.toFile().deleteRecursively()
            }
        }
    }

    @Test
    fun shownDecimals_returnsNone_whenStoreEncodeThrows() = runTest {
        val failingCodec = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) {
                throw IllegalStateException("Disk full")
            }

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = PreferencesDaoImpl(preferencesStore = storeOf(default = AppPreferences.default, codec = failingCodec))
        assertTrue(sut.setShownDecimals(ShownDecimals.Whole).isNone())
        assertEquals(CalculationSettings(), sut.getCalculationSettings().first())
    }

    /** [block] gets a function that opens the file anew, as after a restart. */
    private suspend fun withPreferencesFile(content: String, block: suspend (open: () -> PreferencesDaoImpl) -> Unit) {
        val tempDir = Files.createTempDirectory("prefs-chosen-grade")
        try {
            tempDir.resolve("preferences.json").toFile().writeText(content)
            block { PreferencesDaoImpl(createJvmPreferenceStore(tempDir.toAbsolutePath().toString())) }
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
}
