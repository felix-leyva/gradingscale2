package de.felixlf.gradingscale2.db.convergence

/** The ways to run seeds, with what a developer types to repeat one. */
internal enum class RunStyle(val label: String, private val command: String) {
    ROUNDS("A (rounds, fake server)", ":data:persistance:db:jvmTest --tests '*RandomConvergenceTest'"),
    WORKER("B (real worker, fake server)", ":data:persistance:db:jvmTest --tests '*WorkerConvergenceTest'"),
    RESTORE("restore (rounds, fake server)", ":data:persistance:db:jvmTest --tests '*RestoreConvergenceTest'"),
    OLD_COPY("false old copies (rounds, fake server)", ":data:persistance:db:jvmTest --tests '*OldCopyConvergenceTest'"),
    EMULATOR("emulator (rounds, real rules)", ":data:persistance:db:convergenceEmulatorTest --tests '*ConvergenceEmulatorTest'"),
    RESTORE_EMULATOR("restore (rounds, real rules)", ":data:persistance:db:convergenceEmulatorTest --tests '*ConvergenceEmulatorTest'"),
    OLD_COPY_EMULATOR("false old copies (real rules)", ":data:persistance:db:convergenceEmulatorTest --tests '*ConvergenceEmulatorTest'"),
    ;

    fun repeatCommand(seed: Int): String {
        val gradle = "./gradlew $command -P${SeedSettings.SEEDS}=$seed"
        return if (this in listOf(EMULATOR, RESTORE_EMULATOR, OLD_COPY_EMULATOR)) {
            "npx --yes firebase-tools@15.11.0 emulators:exec --config firebase/firebase.json --only database " +
                "--project demo-gradingscale \"$gradle\""
        } else {
            gradle
        }
    }
}
