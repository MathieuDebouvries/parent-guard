package com.parentguard.app.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.parentguard.app.R

object Notifications {
    const val CHANNEL_LOCATION = "location"
    const val CHANNEL_SOS = "sos"
    const val CHANNEL_MIC = "mic"

    const val NOTIF_LOCATION = 1001
    const val NOTIF_SOS = 1003
    const val NOTIF_MIC = 1004

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_LOCATION,
                context.getString(R.string.channel_location_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = context.getString(R.string.channel_location_desc) }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SOS,
                context.getString(R.string.channel_sos_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = context.getString(R.string.channel_sos_desc) }
        )

        // Canal visible (IMPORTANCE_HIGH) : l'enfant doit clairement voir quand le micro est actif.
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MIC,
                context.getString(R.string.channel_mic_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = context.getString(R.string.channel_mic_desc) }
        )
    }
}
