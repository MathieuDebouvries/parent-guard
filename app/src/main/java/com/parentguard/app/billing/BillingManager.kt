package com.parentguard.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pont unique vers Google Play Billing pour les abonnements ParentGuard.
 *
 * Expose la **formule active** ([tier]) et les **offres** disponibles ([products]),
 * tous deux observables par l'UI. À l'achat ou au démarrage, l'abonnement est
 * détecté, « acquitté » auprès de Google, puis publié dans Firestore (vérification
 * « simple » : la Cloud Function s'y fie pour le verrou de l'écoute ambiante).
 */
object BillingManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tier = MutableStateFlow(Tier.FREE)
    val tier: StateFlow<Tier> = _tier.asStateFlow()

    private val _products = MutableStateFlow<List<ProductDetails>>(emptyList())
    val products: StateFlow<List<ProductDetails>> = _products.asStateFlow()

    private var client: BillingClient? = null
    private var appContext: Context? = null

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            handlePurchases(purchases)
        }
    }

    /** À appeler une fois au démarrage de l'app (Application.onCreate). */
    fun start(context: Context) {
        if (client != null) return
        appContext = context.applicationContext
        val c = BillingClient.newBuilder(context.applicationContext)
            .setListener(purchasesListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
            )
            .build()
        client = c
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProducts()
                    refreshPurchases()
                }
            }

            override fun onBillingServiceDisconnected() {
                // La reconnexion est tentée automatiquement à la prochaine requête.
            }
        })
    }

    /** Charge les détails (prix localisés, offres) des produits d'abonnement. */
    private fun queryProducts() {
        val c = client ?: return
        val productList = BillingIds.ALL_PRODUCTS.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
        c.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _products.value = details
            }
        }
    }

    /** Relit les abonnements en cours (restauration au lancement). */
    fun refreshPurchases() {
        val c = client ?: return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS).build()
        c.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        var best = Tier.FREE
        for (p in purchases) {
            if (p.purchaseState != Purchase.PurchaseState.PURCHASED) continue
            if (!p.isAcknowledged) acknowledge(p)
            for (productId in p.products) {
                val t = BillingIds.tierFor(productId)
                if (t.ordinal > best.ordinal) best = t
            }
        }
        _tier.value = best
        publishEntitlement(best)
    }

    private fun acknowledge(p: Purchase) {
        val c = client ?: return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(p.purchaseToken).build()
        c.acknowledgePurchase(params) { /* on relira l'état au besoin */ }
    }

    /** Publie la formule active sur le document de la famille (vérif « simple »). */
    private fun publishEntitlement(tier: Tier) {
        val ctx = appContext ?: return
        val familyId = AppPrefs(ctx).familyId ?: return
        scope.launch {
            runCatching { FamilyRepository.saveEntitlement(familyId, tier.name) }
        }
    }

    /**
     * Lance le tunnel d'achat pour un plan donné.
     * @param basePlanId [BillingIds.PLAN_MONTHLY] ou [BillingIds.PLAN_YEARLY]
     */
    fun purchase(activity: Activity, productId: String, basePlanId: String) {
        val c = client ?: return
        val details = _products.value.firstOrNull { it.productId == productId } ?: return
        val offer = details.subscriptionOfferDetails
            ?.firstOrNull { it.basePlanId == basePlanId }
            ?: details.subscriptionOfferDetails?.firstOrNull()
            ?: return

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offer.offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        c.launchBillingFlow(activity, flowParams)
    }

    /** Prix localisé formaté d'un plan (ex. « 3,99 € »), ou null si indisponible. */
    fun formattedPrice(productId: String, basePlanId: String): String? {
        val details = _products.value.firstOrNull { it.productId == productId } ?: return null
        val offer = details.subscriptionOfferDetails
            ?.firstOrNull { it.basePlanId == basePlanId } ?: return null
        return offer.pricingPhases.pricingPhaseList.firstOrNull()?.formattedPrice
    }
}
