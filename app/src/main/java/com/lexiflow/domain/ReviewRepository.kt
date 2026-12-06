package com.lexiflow.domain

import androidx.room.withTransaction
import com.lexiflow.data.AppDatabase
import com.lexiflow.data.ReviewLog
import com.lexiflow.data.ReviewState

class ReviewRepository(private val db: AppDatabase) {
    private val dao = db.reviewDao()

    /** Applies a rating atomically: updates the schedule AND appends a permanent log row. */
    suspend fun rate(itemId: String, rating: Rating, now: Long = System.currentTimeMillis()): ReviewState? =
        db.withTransaction {
            val st = dao.getState(itemId) ?: return@withTransaction null
            val next = Scheduler.next(SrsState(st.easeFactor, st.intervalDays, st.repetitions, st.lapses), rating)
            val updated = st.copy(
                easeFactor = next.ease, intervalDays = next.intervalDays, repetitions = next.repetitions,
                lapses = next.lapses, dueAt = Scheduler.dueAt(now, next, rating), lastReviewedAt = now,
                status = Scheduler.status(next, true))
            dao.updateState(updated)
            dao.insertLog(ReviewLog(itemId = itemId, reviewedAt = now, rating = rating.value,
                intervalBefore = st.intervalDays, intervalAfter = next.intervalDays, easeAfter = next.ease))
            updated
        }
}
