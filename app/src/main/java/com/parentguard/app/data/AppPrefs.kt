package com.parentguard.app.data

import android.content.Context
import android.content.SharedPreferences

/** Rôle de l'appareil sur lequel l'app est installée. */
enum class Role { UNSET, PARENT, CHILD }

/**
 * Stockage local simple (SharedPreferences).
 * Dans une vraie app, le code parent serait haché et la config synchronisée via un backend.
 */
class AppPrefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("parentguard", Context.MODE_PRIVATE)

    var role: Role
        get() = runCatching { Role.valueOf(sp.getString(KEY_ROLE, Role.UNSET.name)!!) }
            .getOrDefault(Role.UNSET)
        set(value) = sp.edit().putString(KEY_ROLE, value.name).apply()

    /** Code PIN parent — ici en clair pour la maquette ; à hacher en production. */
    var parentPin: String?
        get() = sp.getString(KEY_PIN, null)
        set(value) = sp.edit().putString(KEY_PIN, value).apply()

    var childName: String
        get() = sp.getString(KEY_CHILD_NAME, "l'enfant") ?: "l'enfant"
        set(value) = sp.edit().putString(KEY_CHILD_NAME, value).apply()

    var locationSharing: Boolean
        get() = sp.getBoolean(KEY_LOC, false)
        set(value) = sp.edit().putBoolean(KEY_LOC, value).apply()

    var blockingActive: Boolean
        get() = sp.getBoolean(KEY_BLOCK, false)
        set(value) = sp.edit().putBoolean(KEY_BLOCK, value).apply()

    fun isPinValid(entered: String): Boolean = parentPin != null && parentPin == entered

    companion object {
        private const val KEY_ROLE = "role"
        private const val KEY_PIN = "parent_pin"
        private const val KEY_CHILD_NAME = "child_name"
        private const val KEY_LOC = "location_sharing"
        private const val KEY_BLOCK = "blocking_active"
    }
}
