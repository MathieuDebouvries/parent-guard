package com.parentguard.app.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.data.BlockRulesStore
import com.parentguard.app.ui.child.LockActivity
import java.util.Calendar

/** Reçoit le top horaire d'une pause et verrouille (ou déverrouille) le téléphone. */
class BlockingAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val lock = intent.getBooleanExtra(EXTRA_LOCK, false)
        val ruleId = intent.getStringExtra(EXTRA_RULE_ID)
        val prefs = AppPrefs(context)
        val rules = BlockRulesStore.load(context)

        if (lock) {
            val rule = rules.find { it.id == ruleId }
            val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            // On ne verrouille que si la règle existe, est active et concerne le jour courant.
            if (rule != null && rule.enabled && today in rule.days) {
                prefs.blockingActive = true
                LockActivity.show(context)
            }
        } else {
            prefs.blockingActive = false
            // La fin de pause laisse l'écran de blocage se fermer (à câbler côté LockActivity).
        }

        // Reprogramme le prochain cycle à partir du cache local.
        BlockingScheduler(context).scheduleAll(rules)
    }

    companion object {
        const val EXTRA_LOCK = "extra_lock"
        const val EXTRA_RULE_ID = "extra_rule_id"
    }
}
