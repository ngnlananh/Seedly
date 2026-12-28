package com.seedly.app.data.xp

import com.seedly.app.domain.xp.DueHabit
import com.seedly.app.domain.xp.HabitXpSource
import com.seedly.app.domain.xp.XpLedger
import com.seedly.app.domain.xp.XpSource
import com.seedly.app.domain.xp.XpTransaction
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class XpAwarderTest {

    private class FakeXpLedger : XpLedger {
        val inserted = mutableListOf<XpTransaction>()
        override suspend fun insertIfAbsent(tx: XpTransaction): Boolean {
            inserted.add(tx)
            return true
        }

        override suspend fun sumFor(source: XpSource, date: LocalDate): Int =
            inserted.filter { it.source == source && it.date == date }.sumOf { it.amount }

        override val total: Flow<Int> = MutableStateFlow(0)
    }

    private class FakeHabitXpSource : HabitXpSource {
        override suspend fun dueOn(date: LocalDate): List<DueHabit> = emptyList()
        override suspend fun currentStreak(habitId: String, today: LocalDate): Int = 0
    }

    @Test
    fun taskCompletedInPastDoesNotAwardXp() = runTest {
        val ledger = FakeXpLedger()
        val awarder = XpAwarder(ledger, FakeHabitXpSource())
        val today = LocalDate.of(2026, 3, 30)
        val pastDate = LocalDate.of(2026, 3, 29)

        awarder.onTaskCompleted("task-1", pastDate, today)

        assertEquals(0, ledger.inserted.size)
    }

    @Test
    fun taskCompletedTodayAwardsXp() = runTest {
        val ledger = FakeXpLedger()
        val awarder = XpAwarder(ledger, FakeHabitXpSource())
        val today = LocalDate.of(2026, 3, 30)

        awarder.onTaskCompleted("task-1", today, today)

        assertEquals(1, ledger.inserted.size)
        assertEquals("task:task-1", ledger.inserted[0].id)
        assertEquals(XpSource.TASK, ledger.inserted[0].source)
    }
}
