package com.parentguard.app.schedule

/** Une pause programmée : plage horaire + jours concernés. */
data class BlockRule(
    val id: Int,
    val emoji: String,
    val start: String,   // "HH:mm"
    val end: String,     // "HH:mm"
    val days: String,    // libellé lisible
    val enabled: Boolean,
)

/** Règles d'exemple affichées dans l'écran Blocage. */
val SampleRules = listOf(
    BlockRule(1, "🌙", "21:00", "07:00", "Tous les soirs · Dodo", true),
    BlockRule(2, "🏫", "08:30", "16:30", "Lun–Ven · Heures de classe", true),
    BlockRule(3, "🍽️", "19:00", "19:45", "Tous les jours · Repas", false),
)
