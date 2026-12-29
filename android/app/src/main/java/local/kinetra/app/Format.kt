package local.kinetra.app

import uniffi.kinetra_core.*
import java.util.Locale
import kotlin.math.roundToInt

fun Sport.label() = when (this) { Sport.RUNNING -> tr(R.string.ui_running_ffa34d); Sport.WALKING -> tr(R.string.ui_walking_4b0917); Sport.CYCLING -> tr(R.string.ui_cycling_2626d2) }
fun Phase.label() = when (this) {
    Phase.RECORDING -> tr(R.string.ui_recording_113f17); Phase.AUTO_PAUSED -> tr(R.string.ui_auto_paused_3f90ac)
    Phase.MANUAL_PAUSED -> tr(R.string.ui_paused_fefc79); Phase.SAVED -> tr(R.string.ui_saved_589858); Phase.DISCARDED -> tr(R.string.ui_discarded_c1d14d)
}
fun GpsQuality.label() = when (this) {
    GpsQuality.ACQUIRING -> tr(R.string.ui_acquiring_gps_76bbe8); GpsQuality.GOOD -> tr(R.string.ui_good_gps_06030d)
    GpsQuality.WEAK -> tr(R.string.ui_weak_gps_4ace74); GpsQuality.LOST -> tr(R.string.ui_gps_signal_lost_188ddf)
}
fun formatDecimal(value: Double, places: Int = 2): String = String.format(AppLanguage.locale(), "%.${places}f", value)
fun formatDuration(ms: Long): String {
    val seconds = ms / 1000
    return "%02d:%02d:%02d".format(Locale.ROOT, seconds/3600, seconds/60%60, seconds%60)
}
fun formatActiveDuration(s: ActivitySnapshot): String = s.activeMs?.let(::formatDuration) ?: "—"
fun formatPace(value: Double?): String {
    if (value == null || !value.isFinite() || value <= 0) return "—"
    val seconds = value.roundToInt()
    return "%d:%02d".format(Locale.ROOT, seconds/60, seconds%60)
}

internal fun weekdayLabel(day: java.time.DayOfWeek): String = tr(when (day) {
    java.time.DayOfWeek.MONDAY -> R.string.weekday_mon
    java.time.DayOfWeek.TUESDAY -> R.string.weekday_tue
    java.time.DayOfWeek.WEDNESDAY -> R.string.weekday_wed
    java.time.DayOfWeek.THURSDAY -> R.string.weekday_thu
    java.time.DayOfWeek.FRIDAY -> R.string.weekday_fri
    java.time.DayOfWeek.SATURDAY -> R.string.weekday_sat
    java.time.DayOfWeek.SUNDAY -> R.string.weekday_sun
})
internal fun monthLabel(month: java.time.YearMonth): String = month.format(
    java.time.format.DateTimeFormatter.ofPattern("MMMM uuuu", AppLanguage.locale()))
