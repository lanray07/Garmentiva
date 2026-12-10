package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test

class ReminderTest {
    @Test fun configuredDurationIsUsed() { assertEquals(2_800_000L, Reminder(30).start(1_000_000L).endsAt) }
    @Test fun pausedReminderSurvivesTimePassing() {
        val paused = Reminder(1).start(1000).pause(11000)
        assertEquals(50_000L, paused.remaining(900_000))
        assertNull(paused.endsAt)
        assertEquals(950_000L, paused.resume(900_000).endsAt)
    }
    @Test fun runningExtensionUsesRemainingTime() { assertEquals(181_000L, Reminder(1).start(1000).extend(31_000, 2).endsAt) }
    @Test fun pausedExtensionDoesNotStartClock() { val result = Reminder(1).start(1000).pause(11000).extend(999000, 1); assertEquals(110_000L, result.pausedRemaining); assertEquals(ReminderStatus.PAUSED, result.status) }
    @Test fun expiryDoesNotCompleteLoad() { val reminder = Reminder(1).start(1000); assertEquals(0L, reminder.remaining(999999)); assertEquals(ReminderStatus.RUNNING, reminder.status); assertFalse(reminder.completed) }
    @Test fun cancellationClearsTimerAndRejectsRestart() { val cancelled = Reminder().start(1000).cancel(); assertNull(cancelled.endsAt); assertEquals(ReminderStatus.CANCELLED, cancelled.status); assertThrows(IllegalArgumentException::class.java) { cancelled.start(2000) } }
    @Test fun completedReminderCannotResume() { val done = Reminder().start(1000).pause(2000).complete(); assertEquals(ReminderStatus.COMPLETED, done.status); assertThrows(IllegalArgumentException::class.java) { done.resume(3000) } }
    @Test fun plannedLoadCannotBeMarkedCompleted() { assertThrows(IllegalArgumentException::class.java) { Reminder().complete() } }
    @Test fun durationAndExtensionBoundsAreEnforced() {
        listOf(0, -1, 1441).forEach { duration -> assertThrows(IllegalArgumentException::class.java) { Reminder(duration) } }
        assertThrows(IllegalArgumentException::class.java) { Reminder(1440).start(1000).extend(1000, 1) }
        assertThrows(IllegalArgumentException::class.java) { Reminder().start(1000).extend(1000, 0) }
    }
    @Test fun dueReminderCanBeExtendedButNotPaused() { val due = Reminder(1).start(1000); assertThrows(IllegalArgumentException::class.java) { due.pause(999999) }; assertEquals(1_059_999L, due.extend(999999, 1).endsAt) }
    @Test fun doubleStartAndDoublePauseAreRejected() {
        val running = Reminder().start(1000)
        assertThrows(IllegalArgumentException::class.java) { running.start(2000) }
        assertThrows(IllegalArgumentException::class.java) { running.pause(2000).pause(3000) }
    }
    @Test fun timestampOverflowIsRejected() { assertThrows(ArithmeticException::class.java) { Reminder().start(Long.MAX_VALUE) } }
    @Test fun stricterLabelsInvalidateSavedPlan() {
        val candidate = Candidate("a", Care(Wash.MACHINE, 30, Cycle.GENTLE, confirmed = true), "dark", "cotton", false)
        assertFalse(LaundrySafety.reviewPlan(listOf(candidate), 40, Cycle.NORMAL).allowed)
        assertTrue(LaundrySafety.reviewPlan(listOf(candidate), 20, Cycle.VERY_GENTLE).allowed)
    }
}
