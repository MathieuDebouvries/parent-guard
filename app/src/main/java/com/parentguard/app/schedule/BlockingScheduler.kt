package com.parentguard.app.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Programme le début et la fin de chaque pause avec AlarmManager (alarmes exactes).
 * À l'heure dite, [BlockingAlarmReceiver] reçoit l'intention et affiche/retire l'écran de blocage.
 *
 * Chaque règle active occupe deux codes de requête consécutifs : `index*2` (verrouillage,
 * à l'heure de début) et `index*2+1` (déverrouillage, à l'heure de fin). Avant de
 * (re)programmer, on annule tout l'intervalle pour ne pas laisser d'alarmes orphelines
 * après une suppression ou une désactivation.
 */
class BlockingScheduler(private val context: Context) {

    private val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAll(rules: List<BlockRule>) {
        cancelRange()
        rules.filter { it.enabled }.take(MAX_RULES).forEachIndexed { i, rule ->
            scheduleAt(i * 2, rule.id, rule.startMinutes, lock = true)
            scheduleAt(i * 2 + 1, rule.id, rule.endMinutes, lock = false)
        }
    }

    private fun scheduleAt(requestCode: Int, ruleId: String, minutes: Int, lock: Boolean) {
        val h = (minutes / 60) % 24
        val m = minutes % 60
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }

        // setAlarmClock survit au Doze ; nécessite SCHEDULE_EXACT_ALARM (accordé au runtime).
        am.setAlarmClock(AlarmManager.AlarmClockInfo(next.timeInMillis, pendingIntent(requestCode, ruleId, lock)), pendingIntent(requestCode, ruleId, lock))
    }

    private fun pendingIntent(requestCode: Int, ruleId: String, lock: Boolean): PendingIntent {
        val intent = Intent(context, BlockingAlarmReceiver::class.java)
            .putExtra(BlockingAlarmReceiver.EXTRA_LOCK, lock)
            .putExtra(BlockingAlarmReceiver.EXTRA_RULE_ID, ruleId)
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelRange() {
        for (code in 0 until MAX_RULES * 2) {
            val intent = Intent(context, BlockingAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context, code, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) am.cancel(pi)
        }
    }

    companion object {
        private const val MAX_RULES = 50
    }
}
