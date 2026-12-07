package com.parentguard.app.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/** État de position d'un enfant, tel que lu par le parent. */
data class ChildState(
    val name: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val battery: Int = -1,
    val updatedAtMillis: Long = 0L,
)

/** Événement SOS émis par l'enfant. */
data class SosEvent(
    val name: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val atMillis: Long = 0L,
)

/** Zone sûre définie par le parent (cercle lat/lng + rayon en mètres). */
data class Zone(
    val id: String,
    val name: String,
    val lat: Double,
    val lng: Double,
    val radius: Float,
)

/** Entrée/sortie d'une zone, journalisée par l'enfant. */
data class ZoneEvent(
    val type: String = "",     // "enter" | "exit"
    val zoneId: String = "",
    val childName: String = "",
    val atMillis: Long = 0L,
)

/**
 * Accès Firestore pour relier parent et enfant.
 *
 * Structure :
 *   pairingCodes/{CODE}                      -> { familyId }
 *   families/{familyId}                      -> { createdBy, createdAt }
 *   families/{familyId}/children/{childId}   -> { name, lat, lng, battery, updatedAt }
 *   families/{familyId}/sos/{autoId}         -> { name, lat, lng, at }
 */
object FamilyRepository {

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    val uid: String? get() = auth.currentUser?.uid

    /** Connexion anonyme (idempotente). Retourne l'uid de l'appareil. */
    suspend fun ensureSignedIn(): String {
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().await().user!!.uid
    }

    /** Côté parent : crée une famille et son code d'appairage. */
    suspend fun createFamily(): Pair<String, String> {
        val me = ensureSignedIn()
        val familyId = db.collection("families").document().id
        val code = generateCode()
        db.collection("families").document(familyId)
            .set(mapOf("createdBy" to me, "createdAt" to FieldValue.serverTimestamp())).await()
        db.collection("pairingCodes").document(code)
            .set(mapOf("familyId" to familyId)).await()
        return familyId to code
    }

    /** Côté enfant : rejoint une famille via le code. Retourne le familyId ou null. */
    suspend fun joinFamily(code: String): String? {
        ensureSignedIn()
        val snap = db.collection("pairingCodes").document(code.trim().uppercase()).get().await()
        return snap.getString("familyId")
    }

    /** Côté enfant : met à jour sa position (fire-and-forget, géré hors ligne par Firestore). */
    fun pushChildLocation(
        familyId: String, childId: String, name: String,
        lat: Double, lng: Double, battery: Int,
    ) {
        db.collection("families").document(familyId).collection("children").document(childId)
            .set(
                mapOf(
                    "name" to name, "lat" to lat, "lng" to lng,
                    "battery" to battery, "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
    }

    /** Côté enfant : émet une alerte SOS. */
    fun raiseSos(familyId: String, childId: String, name: String, lat: Double?, lng: Double?) {
        db.collection("families").document(familyId).collection("sos").add(
            mapOf(
                "childId" to childId, "name" to name,
                "lat" to lat, "lng" to lng, "at" to FieldValue.serverTimestamp()
            )
        )
    }

    /** Côté parent : observe la position du premier enfant de la famille. */
    fun observeChild(familyId: String): Flow<ChildState?> = callbackFlow {
        val reg = db.collection("families").document(familyId).collection("children")
            .addSnapshotListener { snap, err ->
                if (err != null) { trySend(null); return@addSnapshotListener }
                val doc = snap?.documents?.firstOrNull()
                if (doc == null) { trySend(null); return@addSnapshotListener }
                trySend(
                    ChildState(
                        name = doc.getString("name") ?: "",
                        lat = doc.getDouble("lat"),
                        lng = doc.getDouble("lng"),
                        battery = (doc.getLong("battery") ?: -1L).toInt(),
                        updatedAtMillis = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
                    )
                )
            }
        awaitClose { reg.remove() }
    }

    /** Côté enfant : écoute les zones définies par le parent (pour (ré)enregistrer les geofences). */
    fun listenZones(familyId: String, onChange: (List<Zone>) -> Unit): ListenerRegistration =
        db.collection("families").document(familyId).collection("zones")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                onChange(
                    snap.documents.mapNotNull { d ->
                        val lat = d.getDouble("lat") ?: return@mapNotNull null
                        val lng = d.getDouble("lng") ?: return@mapNotNull null
                        Zone(
                            id = d.id,
                            name = d.getString("name") ?: "Zone",
                            lat = lat, lng = lng,
                            radius = (d.getDouble("radius") ?: 150.0).toFloat()
                        )
                    }
                )
            }

    /** Côté enfant : journalise une entrée/sortie de zone ("enter" | "exit"). */
    fun writeZoneEvent(familyId: String, childName: String, zoneId: String, type: String) {
        db.collection("families").document(familyId).collection("events").add(
            mapOf(
                "type" to type, "zoneId" to zoneId, "childName" to childName,
                "at" to FieldValue.serverTimestamp()
            )
        )
    }

    /** Côté parent : observe le dernier SOS reçu. */
    fun observeLatestSos(familyId: String): Flow<SosEvent?> = callbackFlow {
        val reg = db.collection("families").document(familyId).collection("sos")
            .orderBy("at", Query.Direction.DESCENDING).limit(1)
            .addSnapshotListener { snap, err ->
                if (err != null) { trySend(null); return@addSnapshotListener }
                val doc = snap?.documents?.firstOrNull()
                if (doc == null) { trySend(null); return@addSnapshotListener }
                trySend(
                    SosEvent(
                        name = doc.getString("name") ?: "",
                        lat = doc.getDouble("lat"),
                        lng = doc.getDouble("lng"),
                        atMillis = doc.getTimestamp("at")?.toDate()?.time ?: 0L,
                    )
                )
            }
        awaitClose { reg.remove() }
    }

    // ----------------------------- Zones sûres -----------------------------

    /** Côté parent : crée ou met à jour une zone sûre. */
    suspend fun saveZone(familyId: String, zone: Zone) {
        db.collection("families").document(familyId).collection("zones").document(zone.id)
            .set(
                mapOf(
                    "name" to zone.name,
                    "lat" to zone.lat,
                    "lng" to zone.lng,
                    "radius" to zone.radius.toDouble(),
                )
            ).await()
    }

    /** Côté parent : supprime une zone. */
    suspend fun deleteZone(familyId: String, zoneId: String) {
        db.collection("families").document(familyId).collection("zones")
            .document(zoneId).delete().await()
    }

    /** Côté parent : observe les zones (écran). */
    fun observeZones(familyId: String): Flow<List<Zone>> = callbackFlow {
        val reg = db.collection("families").document(familyId).collection("zones")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) { trySend(emptyList()); return@addSnapshotListener }
                trySend(
                    snap.documents.mapNotNull { d ->
                        val lat = d.getDouble("lat") ?: return@mapNotNull null
                        val lng = d.getDouble("lng") ?: return@mapNotNull null
                        Zone(
                            id = d.id,
                            name = d.getString("name") ?: "Zone",
                            lat = lat, lng = lng,
                            radius = (d.getDouble("radius") ?: 150.0).toFloat(),
                        )
                    }
                )
            }
        awaitClose { reg.remove() }
    }

    /** Côté parent : observe les dernières entrées/sorties de zones. */
    fun observeZoneEvents(familyId: String, max: Long = 20): Flow<List<ZoneEvent>> = callbackFlow {
        val reg = db.collection("families").document(familyId).collection("events")
            .orderBy("at", Query.Direction.DESCENDING).limit(max)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) { trySend(emptyList()); return@addSnapshotListener }
                trySend(
                    snap.documents.map { d ->
                        ZoneEvent(
                            type = d.getString("type") ?: "",
                            zoneId = d.getString("zoneId") ?: "",
                            childName = d.getString("childName") ?: "",
                            atMillis = d.getTimestamp("at")?.toDate()?.time ?: 0L,
                        )
                    }
                )
            }
        awaitClose { reg.remove() }
    }

    /** Code à 6 caractères, sans caractères ambigus (0/O, 1/I). */
    private fun generateCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
    }
}
