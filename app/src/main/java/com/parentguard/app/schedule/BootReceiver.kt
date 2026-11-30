package com.parentguard.app.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reprogramme les pauses après un redémarrage du téléphone. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            BlockingScheduler(context).scheduleAll(SampleRules)
        }
    }
}
