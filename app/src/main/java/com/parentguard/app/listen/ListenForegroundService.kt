package com.parentguard.app.listen

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.parentguard.app.R
import com.parentguard.app.util.Notifications

/**
 * Écoute transparente. Le service affiche une notification HIGH visible par l'enfant,
 * et Android montre le voyant micro : l'écoute n'est jamais masquée.
 *
 * La capture et le streaming audio réels (AudioRecord + WebRTC/backend) sont à implémenter ici.
 */
class ListenForegroundService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notif = NotificationCompat.Builder(this, Notifications.CHANNEL_LISTEN)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notif_listen))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        ServiceCompat.startForeground(
            this, Notifications.NOTIF_LISTEN, notif,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        )
        // TODO: démarrer AudioRecord et transmettre le flux au parent.
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            context.startForegroundService(Intent(context, ListenForegroundService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ListenForegroundService::class.java))
        }
    }
}
