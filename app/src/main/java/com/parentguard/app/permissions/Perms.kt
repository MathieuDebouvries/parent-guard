package com.parentguard.app.permissions

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.parentguard.app.admin.AdminManager

/**
 * Vérifie l'état de chaque permission dont ParentGuard a besoin côté enfant.
 * Chaque fonction tient compte de la version d'Android (certaines permissions
 * n'existent qu'à partir d'une API donnée et sont alors considérées acquises).
 */
object Perms {

    private fun has(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Notifications — runtime à partir d'Android 13. */
    fun notifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            has(context, Manifest.permission.POST_NOTIFICATIONS)

    /** Localisation « pendant l'utilisation ». */
    fun locationForeground(context: Context): Boolean =
        has(context, Manifest.permission.ACCESS_FINE_LOCATION)

    /** Localisation en arrière-plan — « Toujours autoriser » (Android 10+). */
    fun locationBackground(context: Context): Boolean =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) locationForeground(context)
        else has(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    fun contacts(context: Context): Boolean =
        has(context, Manifest.permission.READ_CONTACTS)

    /** Micro — nécessaire pour l'écoute ambiante déclenchée par le parent. */
    fun microphone(context: Context): Boolean =
        has(context, Manifest.permission.RECORD_AUDIO)

    /** Alarmes exactes — réglage spécial à partir d'Android 12. */
    fun exactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    /** Affichage par-dessus les autres apps (écran de verrouillage de pause). */
    fun overlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Device Admin actif (anti-désinstallation). */
    fun deviceAdmin(context: Context): Boolean = AdminManager(context).isActive()
}
