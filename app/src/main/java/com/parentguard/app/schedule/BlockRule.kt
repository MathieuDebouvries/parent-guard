package com.parentguard.app.schedule

import org.json.JSONArray
import org.json.JSONObject

/**
 * Une pause programmée, créée par le parent et synchronisée via Firestore.
 *
 * Les heures sont stockées en **minutes depuis minuit** (0..1439) pour éviter les
 * ambiguïtés de format. `days` liste les jours concernés en valeurs
 * [java.util.Calendar.DAY_OF_WEEK] (1 = dimanche … 7 = samedi).
 */
data class BlockRule(
    val id: String,
    val label: String,
    val emoji: String = "🌙",
    val startMinutes: Int,
    val endMinutes: Int,
    val days: Set<Int> = ALL_DAYS,
    val enabled: Boolean = true,
) {
    val startHHmm: String get() = hhmm(startMinutes)
    val endHHmm: String get() = hhmm(endMinutes)
    val daysLabel: String get() = daysToLabel(days)

    /** Représentation Firestore (les entiers sont stockés en Long par Firestore). */
    fun toMap(): Map<String, Any> = mapOf(
        "label" to label,
        "emoji" to emoji,
        "startMinutes" to startMinutes.toLong(),
        "endMinutes" to endMinutes.toLong(),
        "days" to days.sorted().map { it.toLong() },
        "enabled" to enabled,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("emoji", emoji)
        put("startMinutes", startMinutes)
        put("endMinutes", endMinutes)
        put("days", JSONArray(days.sorted()))
        put("enabled", enabled)
    }

    companion object {
        val ALL_DAYS = setOf(1, 2, 3, 4, 5, 6, 7)
        val WEEKDAYS = setOf(2, 3, 4, 5, 6) // lundi..vendredi
        val WEEKEND = setOf(1, 7)           // dimanche, samedi

        fun hhmm(min: Int): String {
            val m = ((min % 1440) + 1440) % 1440
            return "%02d:%02d".format(m / 60, m % 60)
        }

        /** Construit une règle depuis un document Firestore. */
        fun fromMap(id: String, m: Map<String, Any?>): BlockRule? {
            val start = (m["startMinutes"] as? Number)?.toInt() ?: return null
            val end = (m["endMinutes"] as? Number)?.toInt() ?: return null
            val days = (m["days"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }?.toSet()
            return BlockRule(
                id = id,
                label = m["label"] as? String ?: "Pause",
                emoji = m["emoji"] as? String ?: "🌙",
                startMinutes = start,
                endMinutes = end,
                days = if (days.isNullOrEmpty()) ALL_DAYS else days,
                enabled = m["enabled"] as? Boolean ?: true,
            )
        }

        fun fromJson(o: JSONObject): BlockRule {
            val arr = o.optJSONArray("days")
            val days = mutableSetOf<Int>()
            if (arr != null) for (i in 0 until arr.length()) days.add(arr.getInt(i))
            return BlockRule(
                id = o.getString("id"),
                label = o.optString("label", "Pause"),
                emoji = o.optString("emoji", "🌙"),
                startMinutes = o.getInt("startMinutes"),
                endMinutes = o.getInt("endMinutes"),
                days = if (days.isEmpty()) ALL_DAYS else days,
                enabled = o.optBoolean("enabled", true),
            )
        }

        fun listToJson(rules: List<BlockRule>): String =
            JSONArray().apply { rules.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(s: String?): List<BlockRule> {
            if (s.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(s)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(emptyList())
        }

        private val DAY_ABBR = mapOf(
            1 to "Dim", 2 to "Lun", 3 to "Mar", 4 to "Mer", 5 to "Jeu", 6 to "Ven", 7 to "Sam",
        )

        fun daysToLabel(days: Set<Int>): String = when {
            days.size == 7 -> "Tous les jours"
            days == WEEKDAYS -> "Lun–Ven"
            days == WEEKEND -> "Week-end"
            days.isEmpty() -> "Jamais"
            else -> (1..7).filter { it in days }.joinToString(", ") { DAY_ABBR[it] ?: "?" }
        }
    }
}
