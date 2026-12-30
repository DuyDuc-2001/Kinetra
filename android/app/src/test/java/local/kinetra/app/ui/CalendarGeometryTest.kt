package local.kinetra.app.ui

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class CalendarGeometryTest {
    @Test fun weekRunsMondayThroughSundayFromEitherEndpoint() {
        val monday = LocalDate.of(2026, 12, 28)
        val days = calendarWeekCells(monday)
        assertEquals(days, calendarWeekCells(monday.plusDays(6)))
        assertEquals(monday, days.first())
        assertEquals(LocalDate.of(2027, 1, 3), days.last())
        assertEquals(7, days.distinct().size)
    }

    @Test fun crossMonthWeekIncludesBothMonthsWithoutPaddingCells() {
        val days = calendarWeekCells(LocalDate.of(2026, 4, 1))
        assertEquals(LocalDate.of(2026, 3, 30), days.first())
        assertEquals(LocalDate.of(2026, 4, 5), days.last())
        assertEquals(setOf(YearMonth.of(2026, 3), YearMonth.of(2026, 4)), days.map(YearMonth::from).toSet())
    }

    @Test fun leapDayStaysInItsWeekOnce() {
        val leapDay = LocalDate.of(2028, 2, 29)
        val days = calendarWeekCells(leapDay)
        assertEquals(1, days.count { it.isEqual(leapDay) })
        assertEquals(LocalDate.of(2028, 2, 28), days.first())
        assertEquals(LocalDate.of(2028, 3, 5), days.last())
    }

    @Test fun adjacentWeeksAreContiguousAndDoNotRepeatDates() {
        val anchor = LocalDate.of(2026, 12, 30)
        val current = calendarWeekCells(anchor)
        val next = calendarWeekCells(anchor.plusWeeks(1))
        assertEquals(current.last().plusDays(1), next.first())
        assertTrue(current.toSet().intersect(next.toSet()).isEmpty())
        assertEquals(current, calendarWeekCells(anchor.plusWeeks(1).minusWeeks(1)))
    }

    @Test fun monthViewRetainsMondayAlignmentAndLeapFebruary() {
        val cells = calendarCells(YearMonth.of(2028, 2))
        assertEquals(35, cells.size)
        assertNull(cells.first())
        assertEquals(LocalDate.of(2028, 2, 1), cells[1])
        assertEquals(29, cells.filterNotNull().distinct().size)
    }

    @Test fun sundayMonthStartStillHasSixLeadingCells() {
        val cells = calendarCells(YearMonth.of(2026, 3))
        assertTrue(cells.take(6).all { it == null })
        assertEquals(42, cells.size)
        assertEquals(31, cells.filterNotNull().distinct().size)
    }
}
