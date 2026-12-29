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
    private var voiceLanguage = AppLanguage.locale(appContext).toLanguageTag()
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
        val language = engine.setLanguage(AppLanguage.locale(appContext))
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
        val selectedLanguage = AppLanguage.locale(appContext).toLanguageTag()
        if (ready && selectedLanguage != voiceLanguage) {
            textToSpeech?.stop()
            pending.clear()
            val status = textToSpeech?.setLanguage(AppLanguage.locale(appContext))
            if (status == TextToSpeech.LANG_MISSING_DATA || status == TextToSpeech.LANG_NOT_SUPPORTED) { close(); return }
            voiceLanguage = selectedLanguage
        }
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
                Sport.RUNNING -> tq(R.plurals.audio_run_distance, kilometre, kilometre)
                Sport.WALKING -> tq(R.plurals.audio_walk_distance, kilometre, kilometre)
                Sport.CYCLING -> tq(R.plurals.audio_cycle_distance, kilometre, kilometre)
            }
            val speed = snapshot.speedMps?.takeIf { it.isFinite() && it >= 0.5 }
            return if (snapshot.sport == Sport.CYCLING) {
                val kilometresPerHour = speed?.times(3.6)
                if (kilometresPerHour == null) tr(R.string.ui_your_current_speed_is_unavailable_d8c5bf, intro)
                else tr(R.string.ui_your_current_speed_is_kilometres_per_hour_03da08, intro, spokenDecimal(kilometresPerHour))
            } else {
                val secondsPerKilometre = speed?.let { 1_000.0 / it }
                if (secondsPerKilometre == null) tr(R.string.ui_your_current_pace_is_unavailable_1fe07d, intro)
                else tr(R.string.ui_your_current_pace_is_per_kilometre_000834, intro, spokenPace(secondsPerKilometre))
            }
        }

        internal fun preview(context: Context) {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val language = engine?.setLanguage(AppLanguage.locale(context))
                    if (language != TextToSpeech.LANG_MISSING_DATA && language != TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine?.speak(
                            tr(R.string.ui_audio_coach_is_ready_you_have_covered_1_kilometr_c93cd3),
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
            val minuteText = tq(R.plurals.duration_minutes, minutes, minutes)
            return if (seconds == 0) minuteText else "$minuteText ${tq(R.plurals.duration_seconds, seconds, seconds)}"
        }

        private fun spokenDecimal(value: Double): String {
            val rounded = (value * 10).roundToInt()
            val whole = rounded / 10
            val decimal = rounded % 10
            return if (decimal == 0) whole.toString() else tr(R.string.ui_point_00ec0a, whole, decimal)
        }
    }
}
