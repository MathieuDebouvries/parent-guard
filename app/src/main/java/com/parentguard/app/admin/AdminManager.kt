package com.parentguard.app.admin

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Aide à activer/vérifier le Device Admin et à verrouiller l'écran. */
class AdminManager(private val context: Context) {

    private val dpm =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val component = ComponentName(context, ParentGuardDeviceAdminReceiver::class.java)

    fun isActive(): Boolean = dpm.isAdminActive(component)

    /** Intent à lancer pour demander à l'utilisateur d'activer l'admin. */
    fun enableIntent(): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Activez la protection pour empêcher la désinstallation de ParentGuard."
            )
        }

    /** Verrouille immédiatement l'écran (nécessite la politique force-lock). */
    fun lockNow() {
        if (isActive()) dpm.lockNow()
    }

    /**
     * Désactive l'administrateur : lève la protection anti-désinstallation.
     * À n'appeler qu'après re-saisie du code parent.
     */
    fun disable() {
        if (isActive()) dpm.removeActiveAdmin(component)
    }
}
