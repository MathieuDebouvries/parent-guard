package com.parentguard.app.sos

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.android.gms.location.LocationServices
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.util.Notifications

/**
 * Déclenche une alerte SOS : alarme sonore à plein volume + vibration + notification,
 * et envoie la position aux parents via Firestore.
 * Dans une vraie app, un push FCM préviendrait aussi le parent app fermée.
 */
object SosManager {

    fun trigger(context: Context, childName: String) {
        SosAlarm.start(context)
        notifyParents(context, childName)
        pushSos(context, childName)
    }

    /** Coupe l'alarme sonore et la vibration (le SOS reste envoyé aux parents). */
    fun stopAlarm(context: Context) {
        SosAlarm.stop(context)
    }

    /** L'alarme sonore/vibrante est-elle en cours ? */
    fun isAlarmPlaying(): Boolean = SosAlarm.isPlaying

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

    private fun notifyParents(context: Context, childName: String) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) return

        val notif = NotificationCompat.Builder(context, Notifications.CHANNEL_SOS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_sos, childName))
            .setContentText(context.getString(R.string.sos_notif_body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(Notifications.NOTIF_SOS, notif)
    }
}
