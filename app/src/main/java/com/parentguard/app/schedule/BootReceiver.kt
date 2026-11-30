package com.parentguard.app.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.parentguard.app.child.ChildServices

/** Après un redémarrage : relance le suivi de position et reprogramme les pauses. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ChildServices.startAll(context)
        }
    }
}
