package com.shifthackz.aisdv1.feature.iap

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * Tracks the foreground host for Play's purchase sheet and triggers reconciliation on resume.
 *
 * @param onResume Starts a Play purchase query when an activity becomes active.
 * @author Dmitriy Moroz
 */
internal class PlayIapActivityCallbacks(private val onResume: () -> Unit) :
    Application.ActivityLifecycleCallbacks {

    var activity: Activity? = null
        private set

    override fun onActivityResumed(activity: Activity) {
        this.activity = activity
        onResume()
    }

    override fun onActivityPaused(activity: Activity) {
        if (this.activity === activity) this.activity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
