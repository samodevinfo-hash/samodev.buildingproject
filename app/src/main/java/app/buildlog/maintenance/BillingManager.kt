package app.buildlog.maintenance

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/**
 * One subscription product ("buildlog_pro") with two base plans: "monthly" and "yearly".
 * Create exactly these IDs in Play Console > Monetize > Subscriptions.
 * The yearly base plan should have a 7-day free-trial offer.
 *
 * NOTE: entitlement is checked on-device. For v1 that is acceptable; if fraud ever matters,
 * add server-side verification with the Play Developer API.
 */
class BillingManager(context: Context) : PurchasesUpdatedListener {

    companion object {
        const val PRODUCT_ID = "buildlog_pro"
        const val PLAN_MONTHLY = "monthly"
        const val PLAN_YEARLY = "yearly"
    }

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("billing", Context.MODE_PRIVATE)

    /** Cached so Pro users are not shown ads while offline / before Play responds. */
    var isPro by mutableStateOf(prefs.getBoolean("pro", false))
        private set
    var product by mutableStateOf<ProductDetails?>(null)
        private set

    private val client: BillingClient = BillingClient.newBuilder(app)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    fun connect() {
        if (client.isReady) {
            refresh()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    loadProduct()
                    refresh()
                }
            }

            override fun onBillingServiceDisconnected() {
                // Reconnected on the next connect() call (onResume).
            }
        })
    }

    private fun loadProduct() {
        val p = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUCT_ID)
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        client.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(listOf(p)).build()
        ) { _, result ->
            product = result.productDetailsList.firstOrNull()
        }
    }

    /** Re-checks active subscriptions (also serves as "Restore purchases"). */
    fun refresh() {
        if (!client.isReady) return
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) handle(purchases)
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            handle(purchases)
        }
    }

    private fun handle(purchases: List<Purchase>) {
        var pro = false
        for (p in purchases) {
            if (p.purchaseState == Purchase.PurchaseState.PURCHASED && p.products.contains(PRODUCT_ID)) {
                pro = true
                if (!p.isAcknowledged) {
                    client.acknowledgePurchase(
                        AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
                    ) { }
                }
            }
        }
        isPro = pro
        prefs.edit().putBoolean("pro", pro).apply()
    }

    private fun offersFor(plan: String) =
        product?.subscriptionOfferDetails?.filter { it.basePlanId == plan }.orEmpty()

    /** Recurring price text, e.g. "$19.99". Null until Play answers. */
    fun price(plan: String): String? =
        offersFor(plan).firstOrNull()?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice

    fun hasTrial(plan: String): Boolean =
        offersFor(plan).any { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }

    fun launch(activity: Activity, plan: String) {
        val pd = product ?: return
        val offers = offersFor(plan)
        // Prefer the offer that contains a free trial, otherwise the plain base plan.
        val offer = offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
            ?: offers.firstOrNull() ?: return
        val params = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(pd)
            .setOfferToken(offer.offerToken)
            .build()
        client.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).build()
        )
    }
}
