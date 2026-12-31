package de.felixlf.gradingscale2.account

import android.app.Activity
import android.app.Application
import android.os.Bundle
import arrow.core.Either
import arrow.core.left
import java.util.concurrent.CopyOnWriteArraySet

/**
 * The Activity that can open Google's sign-in, so that neither the port nor the screens need one. Register it before the
 * first Activity starts. No reference outlives the destruction of its Activity.
 */
internal class ForegroundActivity : Application.ActivityLifecycleCallbacks {
    /** One [show] which has not ended. */
    private class Shown(val activity: Activity, val onReturn: () -> Unit) {
        @Volatile
        var isCovered = false
    }

    private val shown = CopyOnWriteArraySet<Shown>()

    @Volatile
    private var latest: Activity? = null

    /**
     * Runs [page] with the Activity in front. [onReturn] is called when that Activity is in front again after something
     * covered it, and when it is destroyed: then [page] has to end by itself, as nobody would answer any more. It is
     * called at once, within Android's own call, so that an answer which came before counts as earlier.
     */
    suspend fun <T> show(onReturn: () -> Unit, page: suspend (Activity) -> Either<SdkFailure, T>): Either<SdkFailure, T> {
        val activity = latest ?: return SdkFailure("no-activity").left()
        val entry = Shown(activity, onReturn)
        shown += entry
        return try {
            page(activity)
        } finally {
            shown -= entry
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityResumed(activity: Activity) {
        latest = activity
        shownOn(activity).filter { it.isCovered }.forEach { it.onReturn() }
    }

    override fun onActivityPaused(activity: Activity) = shownOn(activity).forEach { it.isCovered = true }

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) {
        if (latest === activity) latest = null
        shownOn(activity).forEach {
            it.onReturn()
            shown -= it
        }
    }

    private fun shownOn(activity: Activity): List<Shown> = shown.filter { it.activity === activity }
}
