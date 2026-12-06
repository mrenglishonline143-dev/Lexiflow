package com.lexiflow.domain

import com.lexiflow.data.Status
import kotlin.math.max
import kotlin.math.roundToInt

enum class Rating(val value: Int) { AGAIN(1), HARD(2), GOOD(3), EASY(4);
    companion object { fun from(v: Int) = entries.first { it.value == v } } }

data class SrsState(val ease: Double = 2.5, val intervalDays: Int = 0, val repetitions: Int = 0, val lapses: Int = 0)

/** SM-2 style scheduler. Pure functions, no I/O, fully unit-testable. */
object Scheduler {
    const val MIN_EASE = 1.3
    const val LEARNED_THRESHOLD_DAYS = 21
    const val AGAIN_DELAY_MS = 10 * 60 * 1000L
    const val DAY_MS = 24 * 60 * 60 * 1000L

    fun next(s: SrsState, r: Rating): SrsState = when (r) {
        Rating.AGAIN -> s.copy(ease = max(MIN_EASE, s.ease - 0.20), intervalDays = 0, repetitions = 0, lapses = s.lapses + 1)
        Rating.HARD -> s.copy(
            ease = max(MIN_EASE, s.ease - 0.15),
            intervalDays = if (s.repetitions == 0) 1 else max(s.intervalDays + 1, (s.intervalDays * 1.2).roundToInt()),
            repetitions = s.repetitions + 1)
        Rating.GOOD -> s.copy(
            intervalDays = when (s.repetitions) { 0 -> 1; 1 -> 3; else -> max(s.intervalDays + 1, (s.intervalDays * s.ease).roundToInt()) },
            repetitions = s.repetitions + 1)
        Rating.EASY -> s.copy(
            ease = s.ease + 0.15,
            intervalDays = when (s.repetitions) { 0 -> 4; 1 -> 7; else -> max(s.intervalDays + 2, (s.intervalDays * s.ease * 1.3).roundToInt()) },
            repetitions = s.repetitions + 1)
    }

    fun dueAt(now: Long, next: SrsState, r: Rating): Long =
        if (r == Rating.AGAIN) now + AGAIN_DELAY_MS else now + next.intervalDays * DAY_MS

    /** Status only changes through ratings. Opening an item never calls this. */
    fun status(s: SrsState, everReviewed: Boolean): String = when {
        !everReviewed -> Status.NEW
        s.intervalDays >= LEARNED_THRESHOLD_DAYS -> Status.LEARNED
        else -> Status.LEARNING
    }
}
