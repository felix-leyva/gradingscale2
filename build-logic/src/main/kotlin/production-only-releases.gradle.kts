// A release, package or upload is refused in a development build (#374). The tasks depend on the check instead of
// getting a doFirst: that of `bundleRelease` would run after everything it bundles is already built.
val requireProductionEnvironment = tasks.register<RequireProductionEnvironmentTask>("requireProductionEnvironment") {
    group = "verification"
    description = "Refuses release, package and upload tasks without -Pgradingscale.env=production."
    environment.set(buildEnvironment().gradleName)
}

tasks.matching { isReleaseTask(it.name) }.configureEach { dependsOn(requireProductionEnvironment) }
