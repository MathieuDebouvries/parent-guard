package com.parentguard.app.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Tant que ce receiver est administrateur actif de l'appareil, Android empêche la
 * désinstallation de ParentGuard. Pour désinstaller, il faut d'abord désactiver l'admin,
 * ce que l'app protège derrière le code parent.
 */
class ParentGuardDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        // Admin activé : la protection anti-désinstallation est en place.
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Désactiver ParentGuard retirera la protection parentale et permettra la désinstallation."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        // Admin désactivé : la protection est levée.
    }
}
