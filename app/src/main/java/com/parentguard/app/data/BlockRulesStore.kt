package com.parentguard.app.data

import android.content.Context
import com.parentguard.app.schedule.BlockRule

/**
 * Cache local des règles de blocage, pour pouvoir (re)programmer les alarmes
 * hors-ligne et au redémarrage, sans attendre Firestore.
 * Réutilise le même SharedPreferences que [AppPrefs].
 */
object BlockRulesStore {
    private const val KEY = "block_rules_json"

    private fun sp(context: Context) =
        context.applicationContext.getSharedPreferences("parentguard", Context.MODE_PRIVATE)

    fun save(context: Context, rules: List<BlockRule>) {
        sp(context).edit().putString(KEY, BlockRule.listToJson(rules)).apply()
    }

    fun load(context: Context): List<BlockRule> =
        BlockRule.listFromJson(sp(context).getString(KEY, null))
}
