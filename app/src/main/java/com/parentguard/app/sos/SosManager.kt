package com.parentguard.app.sos

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.parentguard.app.R
import com.parentguard.app.util.Notifications

/**
 * Déclenche une alerte SOS : vibration forte + notification.
 * Dans une vraie app : envoi de la position et d'une alarme au(x) parent(s) via un backend
 * (push FCM), même si l'app enfant est en arrière-plan ou en pause.
 */
object SosManager {

    fun trigger(context: Context, childName: String) {
        vibrateStrong(context)
        notifyParents(context, childName)
        // TODO: envoyer la position GPS actuelle + déclencher l'alarme sonore distante.
    }

    private fun vibrateStrong(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 400, 150, 400, 150, 600)
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun notifyParents(context: Context, childName: String) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) return

        val notif = NotificationCompat.Builder(context, Notifications.CHANNEL_SOS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_sos, childName))
            .setContentText("Position partagée. Ouvre ParentGuard.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(Notifications.NOTIF_SOS, notif)
    }
}
