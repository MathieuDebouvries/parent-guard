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
import com.google.android.gms.location.LocationServices
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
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
        pushSos(context, childName)
    }

    /** Écrit l'alerte SOS dans Firestore, avec la dernière position connue si disponible. */
    private fun pushSos(context: Context, childName: String) {
        val prefs = AppPrefs(context)
        val familyId = prefs.familyId ?: return
        val childId = prefs.childId ?: return

        val hasLocation = ActivityCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasLocation) {
            LocationServices.getFusedLocationProviderClient(context).lastLocation
                .addOnSuccessListener { loc ->
                    FamilyRepository.raiseSos(familyId, childId, childName, loc?.latitude, loc?.longitude)
                }
                .addOnFailureListener {
                    FamilyRepository.raiseSos(familyId, childId, childName, null, null)
                }
        } else {
            FamilyRepository.raiseSos(familyId, childId, childName, null, null)
        }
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
