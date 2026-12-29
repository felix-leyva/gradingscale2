package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld

/** Chooses what the teacher does next. The [interlude] gets the device. */
internal class RandomTeacher(
    private val ledger: TeacherLedger,
    private val choices: Choices,
    private val tally: Tally,
    private val interlude: suspend (SyncWorld) -> String,
) {
    /** One action, which may find nothing to do. */
    suspend fun act(world: SyncWorld) {
        val teacher = TeacherAtDevice(world, ledger, choices) { interlude(world) }
        val action = checkNotNull(choices.pick(weightedActions))
        val detail = action.perform(teacher) ?: "nothing here"
        if (teacher.hasChanged) tally.count(Tally.nameOf(action))
        val end = if (teacher.hasChanged) "" else " (no change)"
        ledger.steps += "${world.deviceId}: ${action.name}: $detail$end"
    }

    companion object {
        val actions: List<TeacherAction> = GradeActions.all + ClassActions.all + PupilActions.all + EvaluationActions.all +
            RubricActions.all + CriteriaActions.all + LevelActions.all + ScaleActions.all
        private val weightedActions = actions.flatMap { action -> List(action.weight) { action } }
    }
}
