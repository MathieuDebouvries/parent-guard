package com.parentguard.app

import android.app.Application
import com.parentguard.app.billing.BillingManager
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.util.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ParentGuardApp : Application() {

    lateinit var prefs: AppPrefs
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        Notifications.createChannels(this)
        // Connexion anonyme en arrière-plan pour que Firestore soit prêt.
        appScope.launch { runCatching { FamilyRepository.ensureSignedIn() } }
        // Connexion à Google Play Billing (abonnements) : offres + abonnement actif.
        BillingManager.start(this)
    }
}
