package com.parentguard.app.billing

import androidx.annotation.StringRes
import com.parentguard.app.R

/**
 * Formules d'abonnement ParentGuard et fonctions qu'elles débloquent.
 *
 *  - GRATUIT : position temps réel + SOS (toujours disponibles)
 *  - BASIC   : + zones de sécurité + horaires d'utilisation
 *  - PREMIUM : + blocage d'applications + écoute ambiante (20 min/mois)
 */
enum class Tier {
    FREE, BASIC, PREMIUM;

    /** Vrai si cette formule est au moins aussi complète que [other]. */
    fun atLeast(other: Tier): Boolean = ordinal >= other.ordinal

    val canUseZones: Boolean get() = atLeast(BASIC)
    val canUseSchedules: Boolean get() = atLeast(BASIC)
    val canUseAppBlocking: Boolean get() = atLeast(PREMIUM)
    val canUseMicListening: Boolean get() = atLeast(PREMIUM)

    val labelFr: String
        get() = when (this) {
            FREE -> "Gratuit"
            BASIC -> "Basic"
            PREMIUM -> "Premium"
        }

    /** Libellé localisé de la formule (à résoudre via stringResource). */
    @get:StringRes
    val labelRes: Int
        get() = when (this) {
            FREE -> R.string.tier_free
            BASIC -> R.string.tier_basic
            PREMIUM -> R.string.tier_premium
        }
}

/**
 * Identifiants des produits et plans d'abonnement, tels qu'ils devront être
 * créés dans la Play Console (Monétiser → Produits → Abonnements).
 *
 * Chaque produit d'abonnement a deux plans de base : mensuel et annuel.
 * Les PRIX se définissent dans la Console, jamais dans le code.
 */
object BillingIds {
    const val PRODUCT_BASIC = "parentguard_basic"
    const val PRODUCT_PREMIUM = "parentguard_premium"

    const val PLAN_MONTHLY = "monthly"
    const val PLAN_YEARLY = "yearly"

    val ALL_PRODUCTS = listOf(PRODUCT_BASIC, PRODUCT_PREMIUM)

    /** La formule correspondant à un identifiant de produit acheté. */
    fun tierFor(productId: String): Tier = when (productId) {
        PRODUCT_PREMIUM -> Tier.PREMIUM
        PRODUCT_BASIC -> Tier.BASIC
        else -> Tier.FREE
    }
}
