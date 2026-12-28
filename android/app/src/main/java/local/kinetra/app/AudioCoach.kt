package local.kinetra.app

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import uniffi.kinetra_core.ActivitySnapshot
import uniffi.kinetra_core.Phase
import uniffi.kinetra_core.Sport
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

internal object AudioCoachPreferences {
    private const val PREFERENCES = "settings"
    private const val ENABLED = "audioCoachEnabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit().putBoolean(ENABLED, enabled).apply()
    }
}

/** Announces each newly crossed whole-kilometre boundary for the active session. */
internal class KilometerAudioCoach(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var textToSpeech: TextToSpeech? = TextToSpeech(appContext, this)
    private var ready = false
    private var closed = false
    private var sessionId: String? = null
    private var lastAnnouncedKilometre = 0
    private val pending = ArrayDeque<String>()

    override fun onInit(status: Int) {
        if (closed || status != TextToSpeech.SUCCESS) {
            close()
            return
        }
        val engine = textToSpeech ?: return
        val language = engine.setLanguage(Locale("vi", "VN"))
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            close()
            return
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        ready = true
        flushPending()
    }

    fun onSnapshot(snapshot: ActivitySnapshot) {
        if (snapshot.sessionId != sessionId) {
            sessionId = snapshot.sessionId
            // On service recovery, do not repeat milestones announced before the restart.
            lastAnnouncedKilometre = floor(snapshot.distanceM / 1_000.0).toInt()
        }
        if (snapshot.phase != Phase.RECORDING) return
        val reached = floor(snapshot.distanceM / 1_000.0).toInt()
        while (lastAnnouncedKilometre < reached) {
            lastAnnouncedKilometre += 1
            enqueue(milestoneMessage(lastAnnouncedKilometre, snapshot))
        }
    }

    fun close() {
        if (closed) return
        closed = true
        ready = false
        pending.clear()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
    }

    private fun enqueue(message: String) {
        if (!ready) {
            pending.addLast(message)
            return
        }
        speak(message)
    }

    private fun flushPending() {
        while (pending.isNotEmpty()) speak(pending.removeFirst())
    }

    private fun speak(message: String) {
        textToSpeech?.speak(
            message,
            TextToSpeech.QUEUE_ADD,
            Bundle(),
            "kinetra-km-${sessionId.orEmpty()}-$lastAnnouncedKilometre",
        )
    }

    companion object {
        internal fun milestoneMessage(kilometre: Int, snapshot: ActivitySnapshot): String {
            val intro = when (snapshot.sport) {
                Sport.RUNNING -> "Bạn đã chạy được $kilometre ki lô mét."
                Sport.WALKING -> "Bạn đã đi bộ được $kilometre ki lô mét."
                Sport.CYCLING -> "Bạn đã đạp xe được $kilometre ki lô mét."
            }
            val speed = snapshot.speedMps?.takeIf { it.isFinite() && it >= 0.5 }
            return if (snapshot.sport == Sport.CYCLING) {
                val kilometresPerHour = speed?.times(3.6)
                if (kilometresPerHour == null) "$intro Tốc độ hiện tại chưa xác định."
                else "$intro Tốc độ hiện tại ${spokenDecimal(kilometresPerHour)} ki lô mét một giờ."
            } else {
                val secondsPerKilometre = speed?.let { 1_000.0 / it }
                if (secondsPerKilometre == null) "$intro Pace hiện tại chưa xác định."
                else "$intro Pace hiện tại ${spokenPace(secondsPerKilometre)} mỗi ki lô mét."
            }
        }

        internal fun preview(context: Context) {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val language = engine?.setLanguage(Locale("vi", "VN"))
                    if (language != TextToSpeech.LANG_MISSING_DATA && language != TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine?.speak(
                            "Audio Coach đã sẵn sàng. Bạn đã đi được 1 ki lô mét. Pace hiện tại 6 phút mỗi ki lô mét.",
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "kinetra-audio-preview",
                        )
                    }
                }
                Handler(Looper.getMainLooper()).postDelayed({
                    engine?.stop()
                    engine?.shutdown()
                    engine = null
                }, 8_000)
            }
        }

        private fun spokenPace(value: Double): String {
            val totalSeconds = value.coerceIn(1.0, 3_599.0).roundToInt()
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return if (seconds == 0) "$minutes phút" else "$minutes phút $seconds giây"
        }

        private fun spokenDecimal(value: Double): String {
            val rounded = (value * 10).roundToInt()
            val whole = rounded / 10
            val decimal = rounded % 10
            return if (decimal == 0) whole.toString() else "$whole phẩy $decimal"
        }
    }
}
