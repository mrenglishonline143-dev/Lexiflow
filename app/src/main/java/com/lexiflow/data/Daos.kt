package com.lexiflow.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// There is deliberately NO @Insert(REPLACE) anywhere: every insert is IGNORE (additive only).
@Dao
interface LessonDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(l: Lesson): Long
    @Query("SELECT id FROM lessons") suspend fun allIds(): List<String>
    @Query("SELECT * FROM lessons") suspend fun getAll(): List<Lesson>
    @Query("SELECT * FROM lessons WHERE id = :id") suspend fun get(id: String): Lesson?
    @Query("SELECT * FROM lessons ORDER BY importedAt DESC") fun observeAll(): Flow<List<Lesson>>
    @Query("""SELECT * FROM lessons WHERE title LIKE '%' || :q || '%' OR topic LIKE '%' || :q || '%'
              OR originalText LIKE '%' || :q || '%' ORDER BY importedAt DESC""")
    fun search(q: String): Flow<List<Lesson>>
    // Stage 2 read-only queries (no schema change).
    @Query("SELECT * FROM lessons WHERE id = :id") fun observe(id: String): Flow<Lesson?>
    @Query("SELECT COUNT(*) FROM lessons") fun observeCount(): Flow<Int>
}

/** Result row for "how many items does each lesson have". */
data class LessonItemCount(val lessonId: String, val count: Int)

@Dao
interface ItemDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(i: Item): Long
    @Query("SELECT id FROM items WHERE lessonId = :lessonId") suspend fun idsForLesson(lessonId: String): List<String>
    @Query("SELECT id FROM items") suspend fun allIds(): List<String>
    @Query("SELECT * FROM items") suspend fun getAll(): List<Item>
    @Query("SELECT * FROM items WHERE id = :id") suspend fun get(id: String): Item?
    @Query("SELECT * FROM items WHERE lessonId = :lessonId ORDER BY type, headword") fun observeByLesson(lessonId: String): Flow<List<Item>>
    @Query("SELECT * FROM items WHERE type = :type ORDER BY headword COLLATE NOCASE") fun observeByType(type: String): Flow<List<Item>>
    @Query("""SELECT * FROM items WHERE type = :type AND (headword LIKE '%' || :q || '%' OR meaning LIKE '%' || :q || '%')
              ORDER BY headword COLLATE NOCASE""")
    fun search(type: String, q: String): Flow<List<Item>>
    @Query("UPDATE items SET userNotes = :notes WHERE id = :id") suspend fun updateNotes(id: String, notes: String)
    // Stage 2 read-only queries (no schema change).
    @Query("SELECT * FROM items WHERE id = :id") fun observe(id: String): Flow<Item?>
    @Query("SELECT COUNT(*) FROM items") fun observeCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM items WHERE type = :type") fun observeCountByType(type: String): Flow<Int>
    @Query("SELECT lessonId AS lessonId, COUNT(*) AS count FROM items GROUP BY lessonId")
    fun observeCountsPerLesson(): Flow<List<LessonItemCount>>
}

@Dao
interface ReviewDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertState(s: ReviewState): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertLog(l: ReviewLog): Long
    @Update suspend fun updateState(s: ReviewState)
    @Query("SELECT * FROM review_states WHERE itemId = :id") suspend fun getState(id: String): ReviewState?
    @Query("SELECT * FROM review_states") suspend fun getAllStates(): List<ReviewState>
    @Query("SELECT * FROM review_logs ORDER BY reviewedAt") suspend fun getAllLogs(): List<ReviewLog>
    @Query("UPDATE review_states SET markedDifficult = :flag WHERE itemId = :id") suspend fun setDifficult(id: String, flag: Boolean)

    @Query("""SELECT i.* FROM items i JOIN review_states s ON s.itemId = i.id
              WHERE s.dueAt IS NOT NULL AND s.dueAt <= :now ORDER BY s.dueAt LIMIT :limit""")
    suspend fun dueItems(now: Long, limit: Int): List<Item>
    @Query("SELECT COUNT(*) FROM review_states WHERE dueAt IS NOT NULL AND dueAt <= :now")
    fun observeDueCount(now: Long): Flow<Int>
    @Query("""SELECT i.* FROM items i JOIN review_states s ON s.itemId = i.id
              WHERE s.status = 'NEW' ORDER BY i.createdAt LIMIT :limit""")
    suspend fun newItems(limit: Int): List<Item>
    @Query("SELECT COUNT(*) FROM review_states WHERE status = :status") fun observeCountByStatus(status: String): Flow<Int>
    @Query("SELECT COUNT(*) FROM review_logs WHERE reviewedAt >= :since") fun observeReviewsSince(since: Long): Flow<Int>
    // Stage 2 read-only queries (no schema change).
    @Query("SELECT * FROM review_states WHERE itemId = :id") fun observeState(id: String): Flow<ReviewState?>
    @Query("SELECT * FROM review_states") fun observeAllStates(): Flow<List<ReviewState>>
    @Query("SELECT COUNT(*) FROM review_logs") fun observeLogCount(): Flow<Int>
}

@Dao
interface QuizDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(r: QuizResult): Long
    @Query("SELECT * FROM quiz_results ORDER BY takenAt") suspend fun getAll(): List<QuizResult>
    @Query("SELECT * FROM quiz_results ORDER BY takenAt DESC") fun observeAll(): Flow<List<QuizResult>>
}
