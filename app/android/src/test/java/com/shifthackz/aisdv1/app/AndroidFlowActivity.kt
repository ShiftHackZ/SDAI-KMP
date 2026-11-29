package com.shifthackz.aisdv1.app

import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import com.shifthackz.aisdv1.presentation.activity.AiStableDiffusionActivity
import org.robolectric.RuntimeEnvironment

/**
 * Launches the actual activity with the manifest's file provider bound to this app data directory.
 * Robolectric reuses AndroidX statics while replacing the application and its cache directory.
 * Reattaching the provider clears the previous directory binding through the normal AndroidX API.
 *
 * @author Dmitriy Moroz
 */
internal fun launchFlowActivity(): ActivityScenario<AiStableDiffusionActivity> {
    val application = RuntimeEnvironment.getApplication()
    val provider = requireNotNull(
        application.packageManager.resolveContentProvider(
            "${application.packageName}.fileprovider",
            PackageManager.GET_META_DATA,
        )
    )
    FileProvider().attachInfo(application, provider)
    return ActivityScenario.launch(AiStableDiffusionActivity::class.java)
}
