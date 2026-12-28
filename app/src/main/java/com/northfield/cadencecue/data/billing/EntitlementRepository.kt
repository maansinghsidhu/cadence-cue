package com.northfield.cadencecue.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.northfield.cadencecue.BuildConfig
import com.northfield.cadencecue.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTier {
    FREE,
    PRO,
}

enum class BillingPlanId(
    val productId: String,
    val isSubscription: Boolean,
    val fallbackPrice: String,
) {
    MONTHLY("cadencecue_pro_monthly", true, "$4.99/mo"),
    YEARLY("cadencecue_pro_yearly", true, "$27.99/yr"),
    LIFETIME("cadencecue_pro_lifetime", false, "$49.99"),
}

data class PlanOfferUi(
    val plan: BillingPlanId,
    val formattedPrice: String,
    val isAvailableFromStore: Boolean,
)

data class EntitlementState(
    val tier: AppTier = AppTier.FREE,
    val isBillingReady: Boolean = false,
    val hasPendingPurchase: Boolean = false,
    val debugPreviewEnabled: Boolean = false,
    val statusNotice: String? = null,
    val offers: List<PlanOfferUi> = BillingPlanId.entries.map {
        PlanOfferUi(plan = it, formattedPrice = it.fallbackPrice, isAvailableFromStore = false)
    },
)

class EntitlementRepository(
    context: Context,
    private val prefsRepo: UserPreferencesRepository,
    private val scope: CoroutineScope,
) : PurchasesUpdatedListener {

    private val _state = MutableStateFlow(EntitlementState())
    val state: StateFlow<EntitlementState> = _state.asStateFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()
    private var hasActiveSubscription = false
    private var hasLifetimePurchase = false
    private var debugPreviewFlag = false

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build(),
        )
        .enableAutoServiceReconnection()
        .build()

    init {
        scope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                debugPreviewFlag = BuildConfig.DEBUG && prefs.debugProPreview
                recomputeTier()
            }
        }
        connectBilling()
    }

    fun connectBilling() {
        if (billingClient.isReady) {
            queryCatalogAndPurchases()
            return
        }
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingResponseCode.OK) {
                        _state.update { it.copy(isBillingReady = true) }
                        queryCatalogAndPurchases()
                    } else {
                        _state.update { it.copy(isBillingReady = false) }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.update { it.copy(isBillingReady = false) }
                }
            },
        )
    }

    fun refreshPurchasesOnResume() {
        if (billingClient.isReady) {
            queryOwnedPurchases(ProductType.SUBS)
            queryOwnedPurchases(ProductType.INAPP)
        } else {
            connectBilling()
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            _state.update { it.copy(statusNotice = "store_unavailable") }
            connectBilling()
            return
        }
        queryOwnedPurchases(ProductType.SUBS)
        queryOwnedPurchases(ProductType.INAPP)
        _state.update { it.copy(statusNotice = "restore_checked") }
    }

    fun launchPurchase(activity: Activity, plan: BillingPlanId) {
        val details = productDetailsMap[plan.productId]
        if (!billingClient.isReady || details == null) {
            _state.update { it.copy(statusNotice = "product_unavailable") }
            connectBilling()
            return
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (plan.isSubscription) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken.isNullOrBlank()) {
                _state.update { it.copy(statusNotice = "product_unavailable") }
                return
            }
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        billingClient.launchBillingFlow(activity, flowParams)
    }

    fun setDebugProPreview(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        scope.launch {
            prefsRepo.setDebugProPreview(enabled)
        }
    }

    fun clearStatusNotice() {
        _state.update { it.copy(statusNotice = null) }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> {
                val list = purchases.orEmpty()
                handlePurchaseList(list, fromSubscriptions = null)
            }
            BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(statusNotice = "purchase_canceled") }
            }
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                refreshPurchasesOnResume()
            }
            else -> {
                _state.update { it.copy(statusNotice = "purchase_error") }
            }
        }
    }

    private fun queryCatalogAndPurchases() {
        queryProductsForType(
            ids = BillingPlanId.entries.filter { it.isSubscription }.map { it.productId },
            productType = ProductType.SUBS,
        )
        queryProductsForType(
            ids = BillingPlanId.entries.filter { !it.isSubscription }.map { it.productId },
            productType = ProductType.INAPP,
        )
        queryOwnedPurchases(ProductType.SUBS)
        queryOwnedPurchases(ProductType.INAPP)
    }

    private fun queryProductsForType(ids: List<String>, productType: String) {
        if (ids.isEmpty()) return
        val products = ids.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(productType)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        billingClient.queryProductDetailsAsync(params) { billingResult, queryResult ->
            if (billingResult.responseCode == BillingResponseCode.OK) {
                queryResult.productDetailsList.forEach { details ->
                    productDetailsMap[details.productId] = details
                }
                refreshOfferDisplay()
            }
        }
    }

    private fun queryOwnedPurchases(productType: String) {
        val params = QueryPurchasesParams.newBuilder().setProductType(productType).build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingResponseCode.OK) {
                handlePurchaseList(purchases, fromSubscriptions = (productType == ProductType.SUBS))
            }
        }
    }

    private fun handlePurchaseList(purchases: List<Purchase>, fromSubscriptions: Boolean?) {
        var foundPending = false
        var activeSubFound = false
        var activeLifetimeFound = false

        for (purchase in purchases) {
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PENDING -> foundPending = true
                Purchase.PurchaseState.PURCHASED -> {
                    acknowledgeIfNeeded(purchase)
                    if (purchase.products.any { it == BillingPlanId.LIFETIME.productId }) {
                        activeLifetimeFound = true
                    } else {
                        activeSubFound = true
                    }
                }
            }
        }

        when (fromSubscriptions) {
            true -> hasActiveSubscription = activeSubFound
            false -> hasLifetimePurchase = activeLifetimeFound
            null -> {
                if (activeSubFound) hasActiveSubscription = true
                if (activeLifetimeFound) hasLifetimePurchase = true
            }
        }
        _state.update { it.copy(hasPendingPurchase = foundPending) }
        recomputeTier()
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { _ -> }
    }

    private fun refreshOfferDisplay() {
        val updated = BillingPlanId.entries.map { plan ->
            val details = productDetailsMap[plan.productId]
            val price = if (plan.isSubscription) {
                details?.subscriptionOfferDetails
                    ?.firstOrNull()
                    ?.pricingPhases
                    ?.pricingPhaseList
                    ?.firstOrNull()
                    ?.formattedPrice
            } else {
                details?.oneTimePurchaseOfferDetails?.formattedPrice
            }
            PlanOfferUi(
                plan = plan,
                formattedPrice = price ?: plan.fallbackPrice,
                isAvailableFromStore = details != null,
            )
        }
        _state.update { it.copy(offers = updated) }
    }

    private fun recomputeTier() {
        val entitled = hasActiveSubscription || hasLifetimePurchase || debugPreviewFlag
        _state.update {
            it.copy(
                tier = if (entitled) AppTier.PRO else AppTier.FREE,
                debugPreviewEnabled = debugPreviewFlag,
            )
        }
    }
}
