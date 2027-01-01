package com.seedly.app.widget

import com.seedly.app.settings.AppSettings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetSyncTest {

    @Test
    fun startRefreshesOnDistinctChangesAndIgnoresRefreshErrors() = runTest {
        val changes = MutableSharedFlow<Int>(replay = 1)
        var refreshCount = 0
        val sync = WidgetSync(
            changes = changes.distinctUntilChanged().conflate(),
            refresh = {
                refreshCount++
                if (refreshCount == 1) error("transient failure")
            }
        )

        val job = sync.start(this)
        changes.emit(1)
        runCurrent()
        assertEquals(1, refreshCount)

        // Duplicate emission is ignored; collector remains alive after exception
        changes.emit(1)
        runCurrent()
        assertEquals(1, refreshCount)

        changes.emit(2)
        runCurrent()
        assertEquals(2, refreshCount)

        job.cancel()
    }

    @Test
    fun startReturnsSameJobWhileActive() = runTest {
        val changes = MutableStateFlow(0)
        val sync = WidgetSync(changes = changes, refresh = {})

        val first = sync.start(this)
        val second = sync.start(this)

        assertSame(first, second)
        first.cancel()
    }

    @Test
    fun dayChangeFlowEmitsImmediatelyAndAtNextMidnight() = runTest {
        val settings = MutableStateFlow(AppSettings(timeZone = "UTC"))
        val startMillis = LocalDateTime.of(2026, 12, 31, 23, 59, 0)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        var currentMillis = startMillis

        val emitted = mutableListOf<LocalDate>()
        val job = launch {
            dayChangeFlow(settings, nowMillis = { currentMillis })
                .take(2)
                .toList(emitted)
        }

        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 12, 31)), emitted)

        currentMillis = startMillis + 60_000L
        advanceTimeBy(60_000L)
        advanceUntilIdle()

        assertEquals(
            listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)),
            emitted
        )
        job.cancel()
    }

    @Test
    fun resolveSelectedDateKeepsDatesInsideCurrentWeekAndResetsOutsideWeek() {
        val today = LocalDate.of(2026, 12, 31) // Thursday

        assertEquals(
            LocalDate.of(2026, 12, 28),
            resolveSelectedDate("2026-12-28", today, DayOfWeek.MONDAY)
        )
        assertEquals(
            LocalDate.of(2027, 1, 3),
            resolveSelectedDate("2027-01-03", today, DayOfWeek.MONDAY)
        )
        assertNull(resolveSelectedDate("2026-12-27", today, DayOfWeek.MONDAY))
        assertNull(resolveSelectedDate("2027-01-04", today, DayOfWeek.MONDAY))
        assertNull(resolveSelectedDate("invalid-date", today, DayOfWeek.MONDAY))
        assertNull(resolveSelectedDate(null, today, DayOfWeek.MONDAY))
    }
}
