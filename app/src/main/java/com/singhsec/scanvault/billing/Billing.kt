package com.singhsec.scanvault.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Products {
    const val MONTHLY = "foliovault_pro_monthly"   // $4.99/mo
    const val YEARLY = "foliovault_pro_yearly"     // $24.99/yr, 7-day trial
    const val LIFETIME = "foliovault_pro_lifetime" // $49.99 one-time
    val subs = listOf(MONTHLY, YEARLY)
}

data class OfferUi(
    val productId: String, val title: String, val price: String, val detail: String,
    val perMonth: String = "", val hasTrial: Boolean = false,
)

/** Play Billing 8. Prices always rendered from Play; fallbacks only before Play responds. */
class BillingManager(context: Context, private val onProChanged: (Boolean) -> Unit) : PurchasesUpdatedListener {
    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro
    private val _offers = MutableStateFlow<List<OfferUi>>(emptyList())
    val offers: StateFlow<List<OfferUi>> = _offers
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    private var details: Map<String, ProductDetails> = emptyMap()

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    fun start() {
        if (client.isReady) { refresh(); return }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
            }
            override fun onBillingServiceDisconnected() { /* next start() reconnects */ }
        })
    }

    fun refresh() {
        queryProducts(); queryPurchases()
    }

    private fun queryProducts() {
        val subParams = QueryProductDetailsParams.newBuilder().setProductList(
            Products.subs.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.SUBS).build() }
        ).build()
        client.queryProductDetailsAsync(subParams) { _, result -> mergeDetails(result.productDetailsList) }
        val inappParams = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(Products.LIFETIME).setProductType(BillingClient.ProductType.INAPP).build())
        ).build()
        client.queryProductDetailsAsync(inappParams) { _, result -> mergeDetails(result.productDetailsList) }
    }

    private fun mergeDetails(list: List<ProductDetails>) {
        details = details + list.associateBy { it.productId }
        _offers.value = listOf(Products.MONTHLY, Products.YEARLY, Products.LIFETIME).mapNotNull { id ->
            val d = details[id] ?: return@mapNotNull null
            val subOffer = d.subscriptionOfferDetails?.let { offers ->
                offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } } ?: offers.firstOrNull()
            }
            val price = subOffer?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
                ?: d.oneTimePurchaseOfferDetails?.formattedPrice ?: ""
            val trial = subOffer?.pricingPhases?.pricingPhaseList?.any { it.priceAmountMicros == 0L } == true
            val paidPhase = subOffer?.pricingPhases?.pricingPhaseList?.lastOrNull { it.priceAmountMicros > 0 }
            val perMonth = if (id == Products.YEARLY && paidPhase != null) {
                val fmt = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.US)
                runCatching { fmt.currency = java.util.Currency.getInstance(paidPhase.priceCurrencyCode) }
                fmt.format(paidPhase.priceAmountMicros / 12.0 / 1_000_000.0) + "/month, billed yearly"
            } else ""
            OfferUi(id, when (id) {
                Products.MONTHLY -> "Pro Monthly"; Products.YEARLY -> "Pro Yearly"; else -> "Pro Lifetime"
            }, price, when {
                id == Products.YEARLY && trial -> "7-day free trial, then yearly. Cancel anytime in Google Play."
                id == Products.YEARLY -> "Billed yearly. Cancel anytime in Google Play."
                id == Products.MONTHLY -> "Billed monthly. Cancel anytime in Google Play."
                else -> "One-time payment. Yours forever."
            }, perMonth = perMonth, hasTrial = trial)
        }
    }

    fun queryPurchases() {
        var found = false
        var pending = 2
        var allOk = true
        fun done() {
            // A failed query (offline, Play hiccup) proves nothing: keep the cached
            // entitlement instead of stripping Pro from a paying user.
            if (--pending == 0 && allOk) { _isPro.value = found; onProChanged(found) }
        }
        for (type in listOf(BillingClient.ProductType.SUBS, BillingClient.ProductType.INAPP)) {
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, purchases ->
                if (result.responseCode != BillingClient.BillingResponseCode.OK) allOk = false
                for (p in purchases) {
                    if (p.purchaseState == Purchase.PurchaseState.PURCHASED && p.products.any { it in Products.subs + Products.LIFETIME }) {
                        found = true
                        if (!p.isAcknowledged) acknowledge(p)
                    }
                }
                done()
            }
        }
    }

    private fun acknowledge(purchase: Purchase) {
        client.acknowledgePurchase(
            AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        ) { }
    }

    fun launch(activity: Activity, productId: String) {
        val d = details[productId]
        if (d == null) { _message.value = "Store not ready yet. Check your connection to Google Play and try again."; start(); return }
        val paramsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
        // Prefer the free-trial offer when Play returns several for one product.
        d.subscriptionOfferDetails?.let { offers ->
            (offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
                ?: offers.firstOrNull())?.let { paramsBuilder.setOfferToken(it.offerToken) }
        }
        val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(paramsBuilder.build())).build()
        client.launchBillingFlow(activity, flow)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> { purchases?.forEach { if (!it.isAcknowledged) acknowledge(it) }; queryPurchases() }
            BillingClient.BillingResponseCode.USER_CANCELED -> _message.value = "Purchase cancelled. Nothing was charged."
            else -> _message.value = "Purchase did not complete (${result.debugMessage})."
        }
    }

    fun clearMessage() { _message.value = null }
}
