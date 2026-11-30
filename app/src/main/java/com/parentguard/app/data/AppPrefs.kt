package com.parentguard.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/** Rôle de l'appareil sur lequel l'app est installée. */
enum class Role { UNSET, PARENT, CHILD }

/**
 * Stockage local simple (SharedPreferences).
 * Le code PIN parent n'est jamais stocké en clair : on garde un sel aléatoire et le
 * SHA-256 de (sel + PIN). Dans une vraie app, la config serait aussi synchronisée via un backend.
 */
class AppPrefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("parentguard", Context.MODE_PRIVATE)

    var role: Role
        get() = runCatching { Role.valueOf(sp.getString(KEY_ROLE, Role.UNSET.name)!!) }
            .getOrDefault(Role.UNSET)
        set(value) = sp.edit().putString(KEY_ROLE, value.name).apply()

    var childName: String
        get() = sp.getString(KEY_CHILD_NAME, "l'enfant") ?: "l'enfant"
        set(value) = sp.edit().putString(KEY_CHILD_NAME, value).apply()

    var locationSharing: Boolean
        get() = sp.getBoolean(KEY_LOC, false)
        set(value) = sp.edit().putBoolean(KEY_LOC, value).apply()

    var blockingActive: Boolean
        get() = sp.getBoolean(KEY_BLOCK, false)
        set(value) = sp.edit().putBoolean(KEY_BLOCK, value).apply()

    /** Le parcours de permissions côté enfant a-t-il été terminé une fois ? */
    var childSetupComplete: Boolean
        get() = sp.getBoolean(KEY_CHILD_SETUP, false)
        set(value) = sp.edit().putBoolean(KEY_CHILD_SETUP, value).apply()

    /** Identifiant de la famille partagée (créé par le parent, rejoint par l'enfant). */
    var familyId: String?
        get() = sp.getString(KEY_FAMILY, null)
        set(value) = sp.edit().putString(KEY_FAMILY, value).apply()

    /** Code d'appairage à communiquer à l'enfant (côté parent). */
    var pairingCode: String?
        get() = sp.getString(KEY_PAIR_CODE, null)
        set(value) = sp.edit().putString(KEY_PAIR_CODE, value).apply()

    /** Identifiant du device enfant dans la famille (= son uid Firebase). */
    var childId: String?
        get() = sp.getString(KEY_CHILD_ID, null)
        set(value) = sp.edit().putString(KEY_CHILD_ID, value).apply()

    val isPaired: Boolean get() = familyId != null

    // ----------------------------- Code PIN parent -----------------------------

    /** Un PIN parent a-t-il déjà été défini ? */
    fun hasPin(): Boolean = sp.getString(KEY_PIN_HASH, null) != null

    /** Définit (ou remplace) le PIN parent. Génère un nouveau sel aléatoire. */
    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        sp.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    /** Vérifie un PIN saisi contre le hash stocké (comparaison à temps constant). */
    fun verifyPin(entered: String): Boolean {
        val saltStr = sp.getString(KEY_PIN_SALT, null) ?: return false
        val hashStr = sp.getString(KEY_PIN_HASH, null) ?: return false
        val salt = Base64.decode(saltStr, Base64.NO_WRAP)
        val expected = Base64.decode(hashStr, Base64.NO_WRAP)
        return MessageDigest.isEqual(expected, hashPin(entered, salt))
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").run {
            update(salt)
            digest(pin.toByteArray(Charsets.UTF_8))
        }

    companion object {
        private const val KEY_ROLE = "role"
        private const val KEY_PIN_HASH = "parent_pin_hash"
        private const val KEY_PIN_SALT = "parent_pin_salt"
        private const val KEY_CHILD_NAME = "child_name"
        private const val KEY_LOC = "location_sharing"
        private const val KEY_BLOCK = "blocking_active"
        private const val KEY_CHILD_SETUP = "child_setup_complete"
        private const val KEY_FAMILY = "family_id"
        private const val KEY_PAIR_CODE = "pairing_code"
        private const val KEY_CHILD_ID = "child_id"
    }
}
