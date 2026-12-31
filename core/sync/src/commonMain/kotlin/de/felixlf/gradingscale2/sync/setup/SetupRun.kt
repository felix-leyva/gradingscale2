package de.felixlf.gradingscale2.sync.setup

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.ShippedExamples
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.sync.attempt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** One attempt to take the data over: a look at the account, then [AccountTakeOver]. */
internal class SetupRun(
    private val look: AccountLook,
    private val takeOver: AccountTakeOver,
    private val builtInScales: GradeScaleGenerator,
    private val shippedExamples: ShippedExamples,
    private val preferences: PreferencesDao,
    private val deletion: DeletionWatch,
    private val installationId: InstallationId,
) {
    suspend fun run(choice: TakeOverChoice, accountUid: String): TakeOverResult {
        val snapshot = look.look(accountUid).getOrElse { return TakeOverResult.Failed(it) }
        val scales = shippedScales() ?: return TakeOverResult.Failed(SetupObstacle.TryLater)
        val shipped = ShippedContent(scales, examples())
        // Without it the next start would take the data for an old copy
        val installation = installationId.read().getOrElse { return TakeOverResult.Failed(SetupObstacle.TryLater) }
        if (deletion.readIsPending()) return TakeOverResult.Refused
        // The commit changes the owner, which cancels the caller: what follows it has to happen all the same
        return withContext(NonCancellable) {
            takeOver.apply(choice, snapshot, shipped, installation).also { forgetSelection(it) }
        }
    }

    /** Null also for an empty list: then every built-in scale would look like the teacher's own, or be missing. */
    private suspend fun shippedScales(): ImmutableList<GradeScale>? =
        attempt("Reading the shipped scales") { builtInScales.getGradeScales().toImmutableList() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }

    /** Empty is no obstacle, unlike missing scales: the example then counts as the teacher's, which only leads to a question. */
    private suspend fun examples(): ImmutableList<BundledExample> =
        attempt("Reading the shipped example") { shippedExamples.all() }.getOrElse { persistentListOf() }

    private suspend fun forgetSelection(result: TakeOverResult) {
        if (result is TakeOverResult.Done && result.changedScales) preferences.setLastSelectedGradeScaleId(null)
    }
}
