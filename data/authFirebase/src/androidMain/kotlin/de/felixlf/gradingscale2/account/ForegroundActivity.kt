package de.felixlf.gradingscale2.account

import android.app.Activity
import android.app.Application
import android.os.Bundle
import arrow.core.Either
import arrow.core.left
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select

/**
 * The Activity that can show a system dialog, so that neither the port nor the screens need one. Register it before the
 * first Activity starts. No reference outlives the destruction of its Activity.
 */
internal class ForegroundActivity : Application.ActivityLifecycleCallbacks {
    private val alive = MutableStateFlow(emptySet<Activity>())

    @Volatile
    private var latest: Activity? = null

    /**
     * [show] ends as cancelled when its Activity is destroyed: nobody would answer then, and the caller would wait for
     * ever. It must be that Activity, not the latest one, because the play-services library puts its own on top.
     */
    suspend fun <T> showDialog(show: suspend (Activity) -> Either<SdkFailure, T>): Either<SdkFailure, T> {
        val activity = latest ?: return SdkFailure("no-activity").left()
        return coroutineScope {
            val answer = async { show(activity) }
            val destroyed = launch { alive.first { activity !in it } }
            try {
                // An answer that is already there wins
                select {
                    answer.onAwait { it }
                    destroyed.onJoin { SdkFailure(SdkFailureCodes.CANCELLED).left() }
                }
            } finally {
                coroutineContext.cancelChildren()
            }
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityResumed(activity: Activity) {
        alive.update { it + activity }
        latest = activity
    }

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) {
        if (latest === activity) latest = null
        alive.update { it - activity }
    }
}
