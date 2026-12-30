package local.kinetra.app.ui

import java.time.LocalDate
import java.time.YearMonth

internal fun calendarCells(month: YearMonth): List<LocalDate?> {
    val offset = month.atDay(1).dayOfWeek.value - 1
    val count = ((offset + month.lengthOfMonth() + 6) / 7) * 7
    return List(count) { index -> (index - offset + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay) }
}

/** Presentation dates only; timezone grouping, cover choice and totals stay in Rust. */
internal fun calendarWeekCells(anchor: LocalDate): List<LocalDate> {
    val monday = anchor.minusDays(anchor.dayOfWeek.value.toLong() - 1)
    return List(7) { monday.plusDays(it.toLong()) }
}
