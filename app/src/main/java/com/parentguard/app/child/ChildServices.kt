package com.parentguard.app.child

import android.content.Context
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.data.Role
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.location.LocationForegroundService
import com.parentguard.app.permissions.Perms
import com.parentguard.app.schedule.BlockingScheduler
import com.parentguard.app.schedule.SampleRules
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

        // Pauses programmées : nécessite l'autorisation des alarmes exactes.
        if (Perms.exactAlarms(context)) {
            BlockingScheduler(context).scheduleAll(SampleRules)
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
