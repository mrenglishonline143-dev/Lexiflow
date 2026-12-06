package com.lexiflow

import com.lexiflow.domain.*
import org.junit.Assert.*
import org.junit.Test

class SchedulerTest {
    @Test fun againResetsAndCountsLapse() {
        val s = Scheduler.next(SrsState(2.5, 10, 4, 0), Rating.AGAIN)
        assertEquals(0, s.intervalDays); assertEquals(0, s.repetitions); assertEquals(1, s.lapses)
        assertTrue(s.ease < 2.5)
    }
    @Test fun goodProgression() {
        var s = SrsState()
        s = Scheduler.next(s, Rating.GOOD); assertEquals(1, s.intervalDays)
        s = Scheduler.next(s, Rating.GOOD); assertEquals(3, s.intervalDays)
        val s3 = Scheduler.next(s, Rating.GOOD); assertTrue(s3.intervalDays > 3)
    }
    @Test fun easyBeatsGoodBeatsHard() {
        val base = SrsState(2.5, 6, 3, 0)
        val h = Scheduler.next(base, Rating.HARD).intervalDays
        val g = Scheduler.next(base, Rating.GOOD).intervalDays
        val e = Scheduler.next(base, Rating.EASY).intervalDays
        assertTrue(h < g && g < e)
    }
    @Test fun easeNeverBelowMinimum() {
        var s = SrsState()
        repeat(20) { s = Scheduler.next(s, Rating.AGAIN) }
        assertTrue(s.ease >= Scheduler.MIN_EASE)
    }
    @Test fun againIsDueInTenMinutes() {
        val now = 1_000_000L
        assertEquals(now + 600_000L, Scheduler.dueAt(now, SrsState(), Rating.AGAIN))
    }
}
