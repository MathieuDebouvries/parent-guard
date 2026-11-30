package com.parentguard.app.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.ui.child.LockActivity

/** Reçoit le top horaire d'une pause et verrouille (ou déverrouille) le téléphone. */
class BlockingAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val lock = intent.getBooleanExtra(EXTRA_LOCK, false)
        val prefs = AppPrefs(context)
        prefs.blockingActive = lock

        if (lock) {
            LockActivity.show(context)
        }
        // La fin de pause laisse l'écran de blocage se fermer de lui-même (à câbler).

        // Reprogramme pour le lendemain.
        BlockingScheduler(context).scheduleAll(SampleRules)
    }

    companion object {
        const val EXTRA_LOCK = "extra_lock"
    }
}
