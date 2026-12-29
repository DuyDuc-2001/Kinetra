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
    val offers: List<StoreOffer> = emptyList(), val access: Map<*, *>? = null, val error: Int? = null)

/** Prices and eligibility come from Play. A purchase callback alone never unlocks Premium. */
internal class PlayStore(private val activity: ComponentActivity, private val accounts: AccountStore,
    private val repository: ActivityRepository) : PurchasesUpdatedListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow(StoreState())
    val state = mutable.asStateFlow()
    private var closed = false
    private var verifying = 0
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
    fun buy(offer: StoreOffer) {
        val uid = accounts.state.value.uid ?: return
        if (!client.isReady || state.value.busy || state.value.access == null || state.value.access?.get("active") == true) return
        val accountId = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val details = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(offer.product)
        offer.token?.let { details.setOfferToken(it) }
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder()
            .setObfuscatedAccountId(accountId).setProductDetailsParamsList(listOf(details.build())).build())
        if (result.responseCode == BillingClient.BillingResponseCode.OK) mutable.value = mutable.value.copy(busy = true)
        else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) fail()
    }
    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (closed) return
        mutable.value = mutable.value.copy(busy = verifying > 0)
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach(::verify)
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> restore()
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> fail()
        }
    }
    private fun verify(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            mutable.value = mutable.value.copy(error = R.string.membership_pending); return
        }
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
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
    fun restore() {
        if (!client.isReady) { connect(); return }
        listOf(BillingClient.ProductType.SUBS, BillingClient.ProductType.INAPP).forEach { type ->
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, purchases ->
                if (closed) return@queryPurchasesAsync
                if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases.forEach(::verify) else fail()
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
        val until = (access["leaseUntil"] as? Number)?.toLong() ?: 0L
        val serverNow = (access["serverNow"] as? Number)?.toLong() ?: return
        repository.submit {
            if (accounts.state.value.uid == uid) applyVerifiedMembership(if (access["active"] == true) until else 0L, serverNow)
        }
    }
    fun close() { closed = true; client.endConnection(); scope.cancel() }
    private fun fail() { mutable.value = mutable.value.copy(error = R.string.membership_error) }
}
