package com.lexiflow.data

import androidx.room.*

object ItemType {
    const val VOCAB = "VOCAB"
    const val PHRASE = "PHRASE"
    const val GRAMMAR = "GRAMMAR"
    const val TOPIC_NOTE = "TOPIC_NOTE"
    const val QA = "QA"
    const val EXERCISE = "EXERCISE"
    const val SPEAKING = "SPEAKING"
    const val UNCATEGORIZED = "UNCATEGORIZED"
    /** Only these get a review schedule. */
    val REVIEWABLE = setOf(VOCAB, PHRASE)
}

object Status { const val NEW = "NEW"; const val LEARNING = "LEARNING"; const val LEARNED = "LEARNED" }

@Entity(tableName = "lessons")
data class Lesson(
    @PrimaryKey val id: String,          // stable: supplied by JSON, or hash(topic|title|day)
    val topic: String,
    val title: String,
    val day: Int?,
    val originalText: String,            // full original lesson, never modified
    val importedAt: Long,
    val importBatchId: String
)

// onDelete = NO_ACTION: the database itself refuses to delete a lesson that still has items.
@Entity(
    tableName = "items",
    indices = [Index("lessonId"), Index("type")],
    foreignKeys = [ForeignKey(entity = Lesson::class, parentColumns = ["id"],
        childColumns = ["lessonId"], onDelete = ForeignKey.NO_ACTION)]
)
data class Item(
    @PrimaryKey val id: String,          // stable: lessonId + ":" + hash(type|headword)
    val lessonId: String,
    val type: String,                    // see ItemType
    val headword: String,                // word / phrase / title / question / prompt
    val meaning: String = "",
    val definition: String = "",
    val pronunciation: String = "",
    val partOfSpeech: String = "",
    val examples: String = "[]",         // JSON array of strings
    val wordFamily: String = "[]",       // JSON array of strings
    val collocations: String = "[]",     // JSON array of strings
    val level: String = "",
    val body: String = "",               // every other supplied field, as "key: value" lines
    val userNotes: String = "",          // personal notes: only the user edits this
    val createdAt: Long
)

@Entity(
    tableName = "review_states",
    foreignKeys = [ForeignKey(entity = Item::class, parentColumns = ["id"],
        childColumns = ["itemId"], onDelete = ForeignKey.NO_ACTION)]
)
data class ReviewState(
    @PrimaryKey val itemId: String,
    val status: String = Status.NEW,
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val dueAt: Long? = null,             // null = never reviewed yet
    val lastReviewedAt: Long? = null,
    val markedDifficult: Boolean = false
)

@Entity(
    tableName = "review_logs",
    indices = [Index(value = ["itemId", "reviewedAt"], unique = true)]
)
data class ReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: String,
    val reviewedAt: Long,
    val rating: Int,                     // 1 Again, 2 Hard, 3 Good, 4 Easy
    val intervalBefore: Int,
    val intervalAfter: Int,
    val easeAfter: Double
)

@Entity(tableName = "quiz_results", indices = [Index(value = ["takenAt", "quizType"], unique = true)])
data class QuizResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val takenAt: Long,
    val quizType: String,
    val total: Int,
    val correct: Int,
    val detailsJson: String = "[]"       // per-question record for corrections / retry
)
