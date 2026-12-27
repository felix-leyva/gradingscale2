package de.felixlf.gradingscale2.network.di

import org.koin.core.module.Module

/** Binds `ConnectionReturns`. Creating it registers nothing at the system: only collecting its signals does. */
internal expect fun connectionPlatformModule(): Module
