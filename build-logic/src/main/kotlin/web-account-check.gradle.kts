// A web build with accounts is published by a script or by hand, and both end in `wasmJsBrowserDistribution`. Without
// its addresses it would lack parts of the accounts, and the Android and desktop apps sign in through its pages.
if (buildEnvironment() == BuildEnvironment.Production && hasAccountFeatures()) {
    val verifyWebAccounts = tasks.register<RefuseIncompleteReleaseTask>("verifyWebAccounts") {
        group = "verification"
        description = "Refuses a production web build with accounts that lacks the shared database or Google's client id."
        // Only this folder: the template's in src/jsMain is not part of Gradle's output.
        val firebaseConfig = layout.projectDirectory.file("src/wasmJsMain/resources/firebase-config.js")
        problems.set(
            webAccountProblems(environmentValues().sharedUrl, providers.fileContents(firebaseConfig).asText.orNull),
        )
    }

    tasks.matching { it.name == "wasmJsBrowserDistribution" }.configureEach { dependsOn(verifyWebAccounts) }
}
