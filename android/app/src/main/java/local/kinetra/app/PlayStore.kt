package local.kinetra.app

import androidx.activity.ComponentActivity
import com.android.billingclient.api.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

internal data class StoreOffer(val product: ProductDetails, val token: String?, val price: String,
    val period: String?, val family: Boolean)
internal data class StoreState(val ready: Boolean = false, val busy: Boolean = false,
    val offers: List<StoreOffer> = emptyList(), val pending: Boolean = false, val access: Map<*, *>? = null, val error: Int? = null)

/** Prices and eligibility come from Play. A purchase callback alone never unlocks Premium. */
internal class PlayStore(private val activity: ComponentActivity, private val accounts: AccountStore,
    private val repository: ActivityRepository) : PurchasesUpdatedListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow(StoreState())
    val state = mutable.asStateFlow()
    private var closed = false
    private var verifying = 0
    private val pendingProducts = mutableSetOf<String>()
    private val owned = linkedMapOf<String, Purchase>()
    private var productsPending = 0
    private val products = linkedMapOf<String, List<StoreOffer>>()
    private val client = BillingClient.newBuilder(activity).setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().enablePrepaidPlans().build())
        .enableAutoServiceReconnection().build()
    init { connect() }
    private fun connect() {
        if (closed || client.isReady) return
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (closed) return
                if (result.responseCode != BillingClient.BillingResponseCode.OK) { fail(); return }
                mutable.value = mutable.value.copy(ready = true, error = null)
                loadProducts()
                restore()
            }
            override fun onBillingServiceDisconnected() { mutable.value = mutable.value.copy(ready = false) }
        })
    }
    private fun loadProducts() {
        if (productsPending > 0) return
        productsPending = 2
        products.clear()
        mapOf(BillingClient.ProductType.SUBS to listOf("kinetra_monthly", "kinetra_yearly", "kinetra_family_yearly"),
            BillingClient.ProductType.INAPP to listOf("kinetra_lifetime", "kinetra_family_lifetime")).forEach { (type, ids) ->
            val params = QueryProductDetailsParams.newBuilder().setProductList(ids.map {
                QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(type).build()
            }).build()
            client.queryProductDetailsAsync(params) { result, response ->
                scope.launch {
                    if (closed) return@launch
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        response.productDetailsList.forEach { product ->
                            // Only plain base plans; do not silently enrol users into trial/intro offers.
                            val offers = if (type == BillingClient.ProductType.SUBS) product.subscriptionOfferDetails.orEmpty()
                                .filter { it.offerId == null }.mapNotNull { offer ->
                                    val phase = offer.pricingPhases.pricingPhaseList.singleOrNull() ?: return@mapNotNull null
                                    StoreOffer(product, offer.offerToken, phase.formattedPrice, phase.billingPeriod, product.productId.contains("family"))
                                } else product.oneTimePurchaseOfferDetails?.let {
                                    listOf(StoreOffer(product, null, it.formattedPrice, null, product.productId.contains("family")))
                                }.orEmpty()
                            products[product.productId] = offers
                        }
                    } else fail()
                    productsPending--
                    mutable.value = mutable.value.copy(offers = products.values.flatten())
                }
            }
        }
    }
    fun canBuy(offer: StoreOffer): Boolean {
        if (!state.value.ready || state.value.busy || accounts.state.value.busy || pendingProducts.isNotEmpty() || state.value.access == null) return false
        val current = state.value.access?.get("productId") as? String
        if (current == offer.product.productId || current == "kinetra_family_lifetime") return false
        if (state.value.access?.get("source") == "family") return false
        if (current == "kinetra_lifetime") return offer.product.productId == "kinetra_family_lifetime"
        if (current != null && offer.product.productType == BillingClient.ProductType.SUBS)
            return owned[current]?.purchaseState == Purchase.PurchaseState.PURCHASED
        return true
    }
    @Suppress("DEPRECATION")
    fun buy(offer: StoreOffer) {
        val uid = accounts.state.value.uid ?: return
        if (!client.isReady || !canBuy(offer)) return
        val accountId = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val details = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(offer.product)
        offer.token?.let { details.setOfferToken(it) }
        val flow = BillingFlowParams.newBuilder().setObfuscatedAccountId(accountId)
            .setProductDetailsParamsList(listOf(details.build()))
        val current = state.value.access?.get("productId") as? String
        val previous = current?.let(owned::get)
        if (previous != null && offer.product.productType == BillingClient.ProductType.SUBS) {
            val immediateUpgrade = !current.orEmpty().contains("family") && offer.family
            flow.setSubscriptionUpdateParams(BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                .setOldPurchaseToken(previous.purchaseToken)
                .setSubscriptionReplacementMode(if (immediateUpgrade) BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.CHARGE_FULL_PRICE
                    else BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.DEFERRED).build())
        }
        val result = client.launchBillingFlow(activity, flow.build())
        if (result.responseCode == BillingClient.BillingResponseCode.OK) mutable.value = mutable.value.copy(busy = true)
        else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) fail(result.responseCode)
    }
    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (closed) return
        mutable.value = mutable.value.copy(busy = verifying > 0)
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach(::verify)
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> restore()
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> fail(result.responseCode)
        }
    }
    private fun verify(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            pendingProducts.addAll(purchase.products)
            mutable.value = mutable.value.copy(pending = true, error = R.string.membership_pending); return
        }
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        pendingProducts.removeAll(purchase.products.toSet())
        mutable.value = mutable.value.copy(pending = pendingProducts.isNotEmpty())
        purchase.products.forEach { owned[it] = purchase }
        val uid = accounts.state.value.uid ?: return
        scope.launch {
            verifying++
            mutable.value = mutable.value.copy(busy = true, error = null)
            try {
                for (id in purchase.products) {
                    val access = accounts.call("verifyPlayPurchase", mapOf("productId" to id, "purchaseToken" to purchase.purchaseToken))
                    if (accounts.state.value.uid == uid) applyAccess(access, uid)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { fail() }
            finally { verifying--; mutable.value = mutable.value.copy(busy = verifying > 0) }
        }
    }
    fun resume() {
        // Recover a payment sheet abandoned in an external wallet without a callback.
        mutable.value = mutable.value.copy(busy = verifying > 0)
        restore()
    }
    fun restore() {
        if (!client.isReady) { connect(); return }
        listOf(BillingClient.ProductType.SUBS, BillingClient.ProductType.INAPP).forEach { type ->
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, purchases ->
                if (closed) return@queryPurchasesAsync
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val isLifetime = type == BillingClient.ProductType.INAPP
                    owned.keys.removeAll { it.contains("lifetime") == isLifetime }
                    pendingProducts.removeAll { it.contains("lifetime") == isLifetime }
                    purchases.forEach(::verify)
                    mutable.value = mutable.value.copy(pending = pendingProducts.isNotEmpty())
                } else fail(result.responseCode)
            }
        }
        refreshAccess()
    }
    fun refreshAccess() {
        val uid = accounts.state.value.uid ?: return
        scope.launch {
            try {
                val access = accounts.call("getAccess")
                if (accounts.state.value.uid == uid) applyAccess(access, uid)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { fail() }
        }
    }
    private fun applyAccess(access: Map<*, *>, uid: String) {
        val previousTime = (state.value.access?.get("serverNow") as? Number)?.toLong() ?: 0L
        if (((access["serverNow"] as? Number)?.toLong() ?: 0L) < previousTime) return
        mutable.value = mutable.value.copy(access = access, error = null)
        if (access["serverNow"] !is Number) return
        repository.submit {
            if (accounts.state.value.uid == uid) applyServerAccess(access)
        }
    }
    fun close() { closed = true; client.endConnection(); scope.cancel() }
    private fun fail(code: Int? = null) {
        mutable.value = mutable.value.copy(error = when (code) {
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE, BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED -> R.string.membership_store_unavailable
            BillingClient.BillingResponseCode.NETWORK_ERROR, BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE -> R.string.membership_network_error
            else -> R.string.membership_error
        })
    }
}
