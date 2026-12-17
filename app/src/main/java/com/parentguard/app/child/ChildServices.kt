package com.parentguard.app.child

import android.content.Context
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.data.BlockRulesStore
import com.parentguard.app.data.Role
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.location.LocationForegroundService
import com.parentguard.app.permissions.Perms
import com.parentguard.app.schedule.BlockingScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Point d'entrée unique qui (re)démarre les services côté enfant selon les permissions
 * réellement accordées. Appelé à l'ouverture de l'app enfant et au redémarrage du téléphone.
 */
object ChildServices {

    fun startAll(context: Context) {
        val prefs = AppPrefs(context)

        // Ne rien faire tant que l'appareil n'est pas configuré en mode enfant et prêt.
        if (prefs.role != Role.CHILD || !prefs.childSetupComplete) return

        // Suivi de position continu : nécessite la localisation en arrière-plan.
        if (Perms.locationBackground(context)) {
            LocationForegroundService.start(context)
        }

        // Enregistre le token FCM de l'enfant pour recevoir les demandes d'écoute (push), même app fermée.
        val fid = prefs.familyId
        val cid = prefs.childId
        if (fid != null && cid != null) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { FamilyRepository.registerChildToken(fid, cid) }
            }
        }

        // Pauses programmées : nécessite l'autorisation des alarmes exactes.
        if (Perms.exactAlarms(context)) {
            // 1) Programme tout de suite à partir du cache local (fonctionne hors-ligne / au boot).
            BlockingScheduler(context).scheduleAll(BlockRulesStore.load(context))

            // 2) Rafraîchit depuis Firestore, met à jour le cache, puis reprogramme.
            val familyId = prefs.familyId
            if (familyId != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        val rules = FamilyRepository.getBlockRules(familyId)
                        BlockRulesStore.save(context, rules)
                        BlockingScheduler(context).scheduleAll(rules)
                    }
                }
            }
        }

        // Répertoire : lit les contacts du téléphone et les envoie au parent (si autorisé).
        val familyId = prefs.familyId
        if (familyId != null && Perms.contacts(context)) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val contacts = ContactsReader.read(context)
                    FamilyRepository.saveChildContacts(familyId, contacts)
                }
            }
        }
    }
}
