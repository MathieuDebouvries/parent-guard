package com.parentguard.app.firebase

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.parentguard.app.schedule.BlockRule
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File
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

/** Un contact du répertoire de l'enfant. */
data class Contact(
    val name: String = "",
    val phone: String = "",
)

/** Une demande d'écoute ambiante et son clip, tels que suivis par le parent. */
data class MicClip(
    val id: String = "",
    val status: String = "",      // pending | sent | ready | failed
    val url: String? = null,
    val durationSec: Int = 0,
    val createdAtMillis: Long = 0L,
    val error: String? = null,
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

    // ----------------------------- Push SOS (FCM) -----------------------------

    /**
     * Côté parent : enregistre le token FCM de cet appareil sous
     * families/{familyId}/parents/{uid}, pour que la Cloud Function puisse lui
     * envoyer un push lors d'un SOS (même app fermée).
     */
    suspend fun saveParentToken(familyId: String, token: String) {
        val me = ensureSignedIn()
        db.collection("families").document(familyId).collection("parents").document(me)
            .set(
                mapOf(
                    "fcmToken" to token,
                    "platform" to "android",
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
    }

    /** Côté parent : récupère le token FCM courant puis l'enregistre. */
    suspend fun registerParentToken(familyId: String) {
        val token = FirebaseMessaging.getInstance().token.await()
        saveParentToken(familyId, token)
    }

    /**
     * Côté enfant : enregistre son token FCM sur son propre document
     * `families/{familyId}/children/{childId}`, pour que la Cloud Function
     * puisse lui pousser une demande d'écoute ambiante (même app fermée).
     */
    suspend fun saveChildToken(familyId: String, childId: String, token: String) {
        db.collection("families").document(familyId).collection("children").document(childId)
            .set(
                mapOf(
                    "fcmToken" to token,
                    "tokenUpdatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge()
            ).await()
    }

    /** Côté enfant : récupère le token FCM courant puis l'enregistre. */
    suspend fun registerChildToken(familyId: String, childId: String) {
        val token = FirebaseMessaging.getInstance().token.await()
        saveChildToken(familyId, childId, token)
    }

    // ----------------------------- Abonnement (entitlement) -----------------------------

    /**
     * Côté parent : publie la formule active ("FREE" | "BASIC" | "PREMIUM") sur le document
     * de la famille, pour que la Cloud Function puisse autoriser les fonctions payantes
     * (vérification « simple », à durcir plus tard côté serveur).
     */
    suspend fun saveEntitlement(familyId: String, tier: String) {
        val me = ensureSignedIn()
        db.collection("families").document(familyId)
            .set(
                mapOf(
                    "tier" to tier,
                    "tierBy" to me,
                    "tierUpdatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge()
            ).await()
    }

    // ----------------------------- Écoute ambiante (clips micro) -----------------------------

    /**
     * Côté enfant : met en ligne le clip audio enregistré puis marque la requête « prête ».
     *
     * Le fichier est stocké dans Firebase Storage sous
     * `families/{familyId}/clips/{requestId}.m4a`, et le document
     * `families/{familyId}/micRequests/{requestId}` est mis à jour avec l'URL de lecture.
     */
    suspend fun uploadMicClipAndMarkReady(
        familyId: String, childId: String, requestId: String, file: File, durationSec: Int,
    ) {
        ensureSignedIn()
        val ref = FirebaseStorage.getInstance().reference
            .child("families/$familyId/clips/$requestId.m4a")
        ref.putFile(Uri.fromFile(file)).await()
        val url = ref.downloadUrl.await().toString()

        db.collection("families").document(familyId).collection("micRequests").document(requestId)
            .set(
                mapOf(
                    "status" to "ready",
                    "url" to url,
                    "childId" to childId,
                    "durationSec" to durationSec,
                    "readyAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge()
            ).await()
    }

    /**
     * Côté parent : crée une demande d'écoute ambiante (statut « pending »).
     * La Cloud Function `onMicRequestCreated` prend le relais et pousse la demande à l'enfant.
     * Retourne l'identifiant de la demande.
     */
    suspend fun requestMic(familyId: String, childId: String?, durationSec: Int): String {
        val me = ensureSignedIn()
        val doc = db.collection("families").document(familyId).collection("micRequests").document()
        doc.set(
            mapOf(
                "status" to "pending",
                "durationSec" to durationSec,
                "childId" to childId,
                "requestedBy" to me,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        return doc.id
    }

    /** Côté parent : observe les secondes d'écoute consommées sur un mois ("YYYY-MM"). */
    fun observeMicUsageSec(familyId: String, monthKey: String): Flow<Int> = callbackFlow {
        val reg = db.collection("families").document(familyId)
            .collection("micUsage").document(monthKey)
            .addSnapshotListener { snap, err ->
                if (err != null) { trySend(0); return@addSnapshotListener }
                trySend((snap?.getLong("usedSec") ?: 0L).toInt())
            }
        awaitClose { reg.remove() }
    }

    /** Côté parent : observe les demandes d'écoute récentes et leurs clips. */
    fun observeMicRequests(familyId: String, max: Long = 20): Flow<List<MicClip>> = callbackFlow {
        val reg = db.collection("families").document(familyId).collection("micRequests")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(max)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) { trySend(emptyList()); return@addSnapshotListener }
                trySend(
                    snap.documents.map { d ->
                        MicClip(
                            id = d.id,
                            status = d.getString("status") ?: "",
                            url = d.getString("url"),
                            durationSec = (d.getLong("durationSec") ?: 0L).toInt(),
                            createdAtMillis = d.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                            error = d.getString("error"),
                        )
                    }
                )
            }
        awaitClose { reg.remove() }
    }

    /** Côté enfant : signale qu'une requête d'écoute a échoué (micro refusé, upload KO…). */
    suspend fun markMicRequestFailed(familyId: String, requestId: String, reason: String) {
        db.collection("families").document(familyId).collection("micRequests").document(requestId)
            .set(
                mapOf(
                    "status" to "failed",
                    "error" to reason,
                    "failedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge()
            ).await()
    }

    // ----------------------------- Règles de blocage -----------------------------

    /** Côté parent : crée ou met à jour une règle de blocage. */
    suspend fun saveBlockRule(familyId: String, rule: BlockRule) {
        db.collection("families").document(familyId).collection("blockRules")
            .document(rule.id).set(rule.toMap()).await()
    }

    /** Côté parent : supprime une règle. */
    suspend fun deleteBlockRule(familyId: String, ruleId: String) {
        db.collection("families").document(familyId).collection("blockRules")
            .document(ruleId).delete().await()
    }

    /** Côté enfant : récupère toutes les règles (lecture ponctuelle). */
    suspend fun getBlockRules(familyId: String): List<BlockRule> {
        val snap = db.collection("families").document(familyId)
            .collection("blockRules").get().await()
        return snap.documents.mapNotNull { d -> BlockRule.fromMap(d.id, d.data ?: emptyMap()) }
    }

    /** Observe les règles en temps réel (écran parent). */
    fun listenBlockRules(familyId: String, onChange: (List<BlockRule>) -> Unit): ListenerRegistration =
        db.collection("families").document(familyId).collection("blockRules")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                onChange(snap.documents.mapNotNull { d -> BlockRule.fromMap(d.id, d.data ?: emptyMap()) })
            }

    // ----------------------------- Répertoire (contacts) -----------------------------

    /** Côté enfant : envoie le répertoire (lecture seule par le parent). */
    fun saveChildContacts(familyId: String, contacts: List<Contact>) {
        db.collection("families").document(familyId).collection("childData").document("contacts")
            .set(
                mapOf(
                    "items" to contacts.map { mapOf("name" to it.name, "phone" to it.phone) },
                    "count" to contacts.size,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
    }

    /** Côté parent : observe le répertoire de l'enfant. */
    fun observeContacts(familyId: String): Flow<List<Contact>> = callbackFlow {
        val reg = db.collection("families").document(familyId)
            .collection("childData").document("contacts")
            .addSnapshotListener { snap, err ->
                if (err != null) { trySend(emptyList()); return@addSnapshotListener }
                @Suppress("UNCHECKED_CAST")
                val items = snap?.get("items") as? List<Map<String, Any?>>
                val list = items?.map {
                    Contact(it["name"] as? String ?: "", it["phone"] as? String ?: "")
                } ?: emptyList()
                trySend(list)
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
