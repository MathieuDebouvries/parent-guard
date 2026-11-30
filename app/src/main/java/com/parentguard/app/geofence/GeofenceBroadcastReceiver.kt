package com.parentguard.app.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository

/**
 * Reçoit les transitions de zone et les journalise dans Firestore
 * (le dashboard parent résout le nom de la zone via son id).
 */
class GeofenceBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val type = when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> "enter"
            Geofence.GEOFENCE_TRANSITION_EXIT -> "exit"
            else -> return
        }

        val prefs = AppPrefs(context)
        val familyId = prefs.familyId ?: return
        val childName = prefs.childName

        event.triggeringGeofences?.forEach { g ->
            FamilyRepository.writeZoneEvent(familyId, childName, g.requestId, type)
        }
    }
}
