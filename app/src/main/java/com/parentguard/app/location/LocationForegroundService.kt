package com.parentguard.app.location

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.*
import com.google.firebase.firestore.ListenerRegistration
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.geofence.GeofenceManager
import com.parentguard.app.util.Notifications

/**
 * Service en avant-plan qui partage la position de l'enfant à intervalle régulier.
 * Affiche une notification permanente (exigée par Android et utile pour la transparence).
 */
class LocationForegroundService : Service() {

    private lateinit var client: FusedLocationProviderClient
    private lateinit var prefs: AppPrefs
    private var zonesReg: ListenerRegistration? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            val familyId = prefs.familyId ?: return
            val childId = prefs.childId ?: return
            FamilyRepository.pushChildLocation(
                familyId, childId, prefs.childName,
                loc.latitude, loc.longitude, batteryPercent()
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        client = LocationServices.getFusedLocationProviderClient(this)
        prefs = AppPrefs(this)
    }

    private fun batteryPercent(): Int {
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        requestUpdates()
        registerZoneWatcher()
        return START_STICKY
    }

    /** Écoute les zones du parent et (ré)enregistre les geofences à chaque changement. */
    private fun registerZoneWatcher() {
        zonesReg?.remove()
        val familyId = prefs.familyId ?: return
        zonesReg = FamilyRepository.listenZones(familyId) { zones ->
            GeofenceManager.register(this, zones)
        }
    }

    private fun startAsForeground() {
        val notif = NotificationCompat.Builder(this, Notifications.CHANNEL_LOCATION)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notif_location))
            .setOngoing(true)
            .build()

        ServiceCompat.startForeground(
            this, Notifications.NOTIF_LOCATION, notif,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        )
    }

    private fun requestUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 60_000L)
            .setMinUpdateIntervalMillis(30_000L)
            .build()
        client.requestLocationUpdates(request, callback, mainLooper)
    }

    override fun onDestroy() {
        client.removeLocationUpdates(callback)
        zonesReg?.remove()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            val i = Intent(context, LocationForegroundService::class.java)
            context.startForegroundService(i)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationForegroundService::class.java))
        }
    }
}
