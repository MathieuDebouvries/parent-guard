package com.parentguard.app.geofence

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.parentguard.app.firebase.Zone
import com.parentguard.app.permissions.Perms

/**
 * (Ré)enregistre les zones sûres auprès de l'API Geofencing d'Android.
 * Android surveille ensuite les entrées/sorties en arrière-plan et réveille
 * [GeofenceBroadcastReceiver] à chaque transition.
 */
object GeofenceManager {

    fun register(context: Context, zones: List<Zone>) {
        // La géolocalisation en arrière-plan est requise pour les geofences persistants.
        if (!Perms.locationBackground(context)) return

        val client = LocationServices.getGeofencingClient(context)
        val pending = pendingIntent(context)

        // On repart d'une base propre.
        client.removeGeofences(pending)
        if (zones.isEmpty()) return

        val geofences = zones.map { z ->
            Geofence.Builder()
                .setRequestId(z.id)
                .setCircularRegion(z.lat, z.lng, z.radius)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(
                    Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT
                )
                .build()
        }

        val request = GeofencingRequest.Builder()
            // Pas de déclenchement immédiat au ré-enregistrement (évite les doublons).
            .setInitialTrigger(0)
            .addGeofences(geofences)
            .build()

        try {
            client.addGeofences(request, pending)
        } catch (_: SecurityException) {
            // Permission retirée entre-temps : ignore.
        }
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }
}
