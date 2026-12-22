package de.felixlf.gradingscale2.di

import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration

/** App start on every platform; it runs once per process, so the logger is added here: Napier keeps every one it gets. */
fun koinSetup(config: KoinAppDeclaration? = null): KoinApplication {
    Napier.base(DebugAntilog())
    return startKoin {
        config?.invoke(this)
        modules(mainModule)
        printLogger()
    }
}
