package local.kinetra.app

import android.content.Context
import android.location.Geocoder
import android.os.Build
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit
import uniffi.kinetra_core.offlineRegionOfferEligible

internal data class OfflineMapOffer(val regionId: String, val name: String, val latitude: Double, val longitude: Double)

/** Local visit ledger. A saved session counts once; no map download is ever implied by geocoding. */
internal object OfflineVisits {
    private val changed = MutableStateFlow(0L)
    val revision = changed.asStateFlow()
    private fun prefs(context: Context) = context.getSharedPreferences("offline-visits", Context.MODE_PRIVATE)
    private fun read(context: Context, session: String): JSONObject? = runCatching {
        prefs(context).getString("session:$session", null)?.let(::JSONObject)
    }.getOrNull()
    private fun write(context: Context, session: String, value: JSONObject) {
        prefs(context).edit().putString("session:$session", value.toString()).commit()
        changed.value += 1
    }

    @Synchronized fun recordStart(context: Context, session: String, latitude: Double, longitude: Double, saved: Boolean = false) {
        if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -85.0..85.0 || longitude !in -180.0..180.0) return
        val old = read(context, session)
        if (old != null) {
            if (saved && !old.optBoolean("saved")) { old.put("saved", true); write(context, session, old) }
            return
        }
        write(context, session, JSONObject().put("latitude", latitude).put("longitude", longitude).put("saved", saved))
        resolveLater(context, session)
    }

    @Synchronized fun saved(context: Context, session: String) {
        val value = read(context, session) ?: return
        if (!value.optBoolean("saved")) { value.put("saved", true); write(context, session, value) }
    }
    @Synchronized fun discarded(context: Context, session: String) {
        prefs(context).edit().remove("session:$session").commit()
        WorkManager.getInstance(context).cancelUniqueWork("offline-region-$session")
        changed.value += 1
    }
    @Synchronized fun unresolved(context: Context, session: String): Pair<Double, Double>? {
        val value = read(context, session) ?: return null
        if (value.has("region")) return null
        return value.getDouble("latitude") to value.getDouble("longitude")
    }
    @Synchronized fun resolved(context: Context, session: String, country: String, admin: String) {
        val value = read(context, session) ?: return
        // Fixed geocoder locale, country + normalized admin name; no approximate grid presented as a province.
        val normalized = Normalizer.normalize(admin, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).replace('đ', 'd')
            .replace(Regex("[^a-z0-9]+"), "-").trim('-')
        if (normalized.isEmpty()) return
        write(context, session, value.put("region", "${country.uppercase(Locale.ROOT)}:$normalized").put("name", admin))
    }

    @Synchronized fun offer(context: Context, session: String): OfflineMapOffer? {
        val value = read(context, session) ?: return null
        val region = value.optString("region").takeIf { it.isNotBlank() } ?: return null
        val decisionRecorded = prefs(context).contains("decision:$region")
        val previous = prefs(context).all.filterKeys { it.startsWith("session:") && it != "session:$session" }.values.count {
            runCatching { val item = JSONObject(it as String); item.optBoolean("saved") && item.optString("region") == region }.getOrDefault(false)
        }
        if (!offlineRegionOfferEligible(previous.toULong(), decisionRecorded)) return null
        return OfflineMapOffer(region, value.getString("name"), value.getDouble("latitude"), value.getDouble("longitude"))
    }
    @Synchronized fun decision(context: Context, region: String, decision: String) {
        prefs(context).edit().putString("decision:$region", decision).commit()
        changed.value += 1
    }

    fun restore(context: Context) {
        prefs(context).all.filterKeys { it.startsWith("session:") }.keys.forEach {
            val session = it.removePrefix("session:")
            if (unresolved(context, session) != null) resolveLater(context, session)
        }
        WorkManager.getInstance(context).enqueueUniqueWork("offline-history-regions", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<OfflineRegionBackfillWorker>().build())
    }
    private fun resolveLater(context: Context, session: String) {
        WorkManager.getInstance(context).enqueueUniqueWork("offline-region-$session", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<OfflineRegionWorker>().setInputData(workDataOf("session" to session))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build())
    }
}

class OfflineRegionWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val session = inputData.getString("session") ?: return@withContext Result.failure()
        val point = OfflineVisits.unresolved(applicationContext, session) ?: return@withContext Result.success()
        if (!Geocoder.isPresent()) return@withContext Result.retry()
        try {
            val geocoder = Geocoder(applicationContext, Locale.forLanguageTag("vi-VN"))
            val addresses = if (Build.VERSION.SDK_INT >= 33) {
                suspendCancellableCoroutine<List<android.location.Address>> { continuation ->
                    geocoder.getFromLocation(point.first, point.second, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (continuation.isActive) continuation.resumeWith(kotlin.Result.success(addresses))
                        }
                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) continuation.resumeWith(kotlin.Result.failure(IllegalStateException("geocoder unavailable")))
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(point.first, point.second, 1).orEmpty()
            }
            val address = addresses.firstOrNull() ?: return@withContext Result.retry()
            val country = address.countryCode?.takeIf { it.isNotBlank() } ?: return@withContext Result.retry()
            val admin = address.adminArea?.takeIf { it.isNotBlank() } ?: return@withContext Result.retry()
            OfflineVisits.resolved(applicationContext, session, country, admin)
            Result.success()
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { Result.retry() }
    }
}

class OfflineRegionBackfillWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val repository = (applicationContext as KinetraApp).repository
        repository.state.first { it.ready }
        return try { repository.syncOfflineVisits(); Result.success() }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { Result.retry() }
    }
}
