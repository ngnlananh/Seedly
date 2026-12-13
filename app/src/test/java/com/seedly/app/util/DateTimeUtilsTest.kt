package com.seedly.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DateTimeUtilsTest {

    private val vietnam = ZoneId.of("Asia/Ho_Chi_Minh")
    private val utc = ZoneId.of("UTC")
    private val newYork = ZoneId.of("America/New_York")

    private fun vn(text: String): Instant = LocalDateTime.parse(text).atZone(vietnam).toInstant()

    @Test
    fun startAndEndOfDay() {
        val date = LocalDate.of(2026, 12, 12)
        assertEquals(
            Instant.parse("2026-12-11T17:00:00Z"),
            DateTimeUtils.startOfDay(date, vietnam).toInstant()
        )
        assertEquals(
            LocalDateTime.parse("2026-12-12T23:59:59.999999999"),
            DateTimeUtils.endOfDay(date, vietnam).toLocalDateTime()
        )
    }

    @Test
    fun dayWithDstChangeHas23Hours() {
        val date = LocalDate.of(2026, 3, 8)
        val length = Duration.between(
            DateTimeUtils.startOfDay(date, newYork),
            DateTimeUtils.startOfDay(date.plusDays(1), newYork)
        )
        assertEquals(23, length.toHours())
    }

    @Test
    fun weekCrossingYearBoundary() {
        val date = LocalDate.of(2027, 1, 1) // thứ Sáu
        assertEquals(
            LocalDate.of(2026, 12, 28),
            DateTimeUtils.startOfWeek(date, vietnam).toLocalDate()
        )
        assertEquals(
            LocalDate.of(2027, 1, 3),
            DateTimeUtils.endOfWeek(date, vietnam).toLocalDate()
        )
    }

    @Test
    fun weekCanStartOnSunday() {
        val start = DateTimeUtils.startOfWeek(LocalDate.of(2026, 12, 12), vietnam, DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 12, 6), start.toLocalDate())
    }

    @Test
    fun startAndEndOfMonthInLeapYear() {
        val date = LocalDate.of(2028, 2, 15)
        assertEquals(1, DateTimeUtils.startOfMonth(date, vietnam).dayOfMonth)
        assertEquals(29, DateTimeUtils.endOfMonth(date, vietnam).dayOfMonth)
    }

    @Test
    fun sameDayDependsOnZone() {
        val a = Instant.parse("2026-12-11T16:00:00Z")
        val b = Instant.parse("2026-12-11T18:00:00Z")
        assertTrue(DateTimeUtils.isSameDay(a, b, utc))
        assertFalse(DateTimeUtils.isSameDay(a, b, vietnam))
        assertTrue(DateTimeUtils.compareDates(a, b, vietnam) < 0)
    }

    @Test
    fun sameWeekAndMonth() {
        val monday = vn("2026-12-07T00:00:00")
        val sunday = vn("2026-12-13T23:00:00")
        assertTrue(DateTimeUtils.isSameWeek(monday, sunday, vietnam))
        assertTrue(DateTimeUtils.isSameMonth(monday, sunday, vietnam))
        assertFalse(DateTimeUtils.isSameMonth(monday, vn("2027-12-07T00:00:00"), vietnam))
    }

    @Test
    fun daysBetweenCountsCalendarDays() {
        val from = vn("2026-12-12T23:59:00")
        val to = vn("2026-12-13T00:01:00")
        assertEquals(1L, DateTimeUtils.daysBetween(from, to, vietnam))
        assertEquals(-1L, DateTimeUtils.daysBetween(to, from, vietnam))
    }

    @Test
    fun convertsBetweenZones() {
        val result = DateTimeUtils.convertZone(
            LocalDateTime.parse("2026-12-12T08:00:00"), vietnam, newYork
        )
        assertEquals(LocalDateTime.parse("2026-12-11T20:00:00"), result)
    }

    @Test
    fun formatsForDisplay() {
        val instant = vn("2026-12-05T09:07:00")
        assertEquals("05/12/2026", DateTimeUtils.formatDate(instant, vietnam))
        assertEquals("09:07", DateTimeUtils.formatTime(instant, vietnam))
        assertEquals("05/12/2026 09:07", DateTimeUtils.formatDateTime(instant, vietnam))
    }

    @Test
    fun formatsRelativeToFixedClock() {
        val clock = Clock.fixed(vn("2026-12-12T10:00:00"), vietnam)
        fun relative(text: String) = DateTimeUtils.formatRelative(vn(text), clock)

        assertEquals("Hôm nay, 14:30", relative("2026-12-12T14:30:00"))
        assertEquals("Hôm qua, 23:00", relative("2026-12-11T23:00:00"))
        assertEquals("Ngày mai, 00:00", relative("2026-12-13T00:00:00"))
        assertEquals("10/12/2026 08:00", relative("2026-12-10T08:00:00"))
        assertTrue(DateTimeUtils.isToday(vn("2026-12-12T00:00:00"), clock))
    }

    @Test
    fun parsesOnlyValidDates() {
        assertEquals(LocalDate.of(2026, 12, 12), DateTimeUtils.parseDate(" 12/12/2026 "))
        assertNull(DateTimeUtils.parseDate("31/02/2026"))
        assertNull(DateTimeUtils.parseDate("abc"))
    }
}
