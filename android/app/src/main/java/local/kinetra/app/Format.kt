package local.kinetra.app

import uniffi.kinetra_core.*
import java.util.Locale
import kotlin.math.roundToInt

fun Sport.label() = when (this) { Sport.RUNNING -> "Chạy bộ"; Sport.WALKING -> "Đi bộ"; Sport.CYCLING -> "Đạp xe" }
fun Phase.label() = when (this) {
    Phase.RECORDING -> "Đang ghi"; Phase.AUTO_PAUSED -> "Tự động tạm dừng"
    Phase.MANUAL_PAUSED -> "Đã tạm dừng"; Phase.SAVED -> "Đã lưu"; Phase.DISCARDED -> "Đã bỏ"
}
fun GpsQuality.label() = when (this) {
    GpsQuality.ACQUIRING -> "Đang tìm GPS"; GpsQuality.GOOD -> "GPS tốt"
    GpsQuality.WEAK -> "GPS yếu"; GpsQuality.LOST -> "Mất tín hiệu GPS"
}
fun formatDecimal(value: Double, places: Int = 2): String = String.format(Locale.forLanguageTag("vi-VN"), "%.${places}f", value)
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
