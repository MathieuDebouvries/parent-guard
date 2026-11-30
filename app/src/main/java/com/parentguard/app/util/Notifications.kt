package com.parentguard.app.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.parentguard.app.R

object Notifications {
    const val CHANNEL_LOCATION = "location"
    const val CHANNEL_LISTEN = "listen"
    const val CHANNEL_SOS = "sos"

    const val NOTIF_LOCATION = 1001
    const val NOTIF_LISTEN = 1002
    const val NOTIF_SOS = 1003

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_LOCATION,
                context.getString(R.string.channel_location_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = context.getString(R.string.channel_location_desc) }
        )

        // Importance HIGH : le micro actif doit rester visible pour l'enfant (transparence).
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_LISTEN,
                context.getString(R.string.channel_listen_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = context.getString(R.string.channel_listen_desc) }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SOS,
                context.getString(R.string.channel_sos_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = context.getString(R.string.channel_sos_desc) }
        )
    }
}
