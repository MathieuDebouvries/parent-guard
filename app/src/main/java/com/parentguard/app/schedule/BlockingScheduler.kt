package com.parentguard.app.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Programme le début et la fin de chaque pause avec AlarmManager (alarmes exactes).
 * À l'heure dite, BlockingAlarmReceiver reçoit l'intention et affiche/retire l'écran de blocage.
 */
class BlockingScheduler(private val context: Context) {

    private val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAll(rules: List<BlockRule>) {
        rules.filter { it.enabled }.forEach { rule ->
            scheduleAt(rule.id * 10, rule.start, lock = true)
            scheduleAt(rule.id * 10 + 1, rule.end, lock = false)
        }
    }

    private fun scheduleAt(requestCode: Int, hhmm: String, lock: Boolean) {
        val (h, m) = hhmm.split(":").map { it.toInt() }
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }

        val intent = Intent(context, BlockingAlarmReceiver::class.java)
            .putExtra(BlockingAlarmReceiver.EXTRA_LOCK, lock)
        val pi = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // setAlarmClock survit au Doze ; nécessite SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM.
        am.setAlarmClock(AlarmManager.AlarmClockInfo(next.timeInMillis, pi), pi)
    }
}
