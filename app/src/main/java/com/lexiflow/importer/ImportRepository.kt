package com.lexiflow.importer

import androidx.room.withTransaction
import com.lexiflow.data.*

data class LessonPlan(
    val lesson: ParsedLesson,
    val alreadyImported: Boolean,
    val newItems: List<ParsedItem>,
    val existingItemCount: Int
)

data class ImportPlan(val lessons: List<LessonPlan>, val warnings: List<String>) {
    val newLessonCount get() = lessons.count { !it.alreadyImported }
    val duplicateLessonCount get() = lessons.count { it.alreadyImported }
    val newItemCount get() = lessons.sumOf { it.newItems.size }
    fun newItemsOfType(t: String) = lessons.sumOf { lp -> lp.newItems.count { it.type == t } }
    val nothingToAdd get() = newItemCount == 0 && newLessonCount == 0
}

data class ImportResult(val lessonsAdded: Int, val itemsAdded: Int, val lessonsSkippedAsDuplicate: Int)

/**
 * ADDITIVE ONLY. Existing lessons/items are never updated, replaced or deleted.
 * Re-importing a lesson adds only items whose stable IDs are not already stored.
 */
class ImportRepository(private val db: AppDatabase) {
    suspend fun plan(parsed: ParseResult): ImportPlan {
        val knownLessons = db.lessonDao().allIds().toHashSet()
        val plans = parsed.lessons.map { l ->
            val exists = l.id in knownLessons
            val existing = if (exists) db.itemDao().idsForLesson(l.id).toHashSet() else emptySet()
            LessonPlan(l, exists, l.items.filter { it.id !in existing }, existing.size)
        }
        return ImportPlan(plans, parsed.warnings)
    }

    suspend fun commit(plan: ImportPlan, now: Long = System.currentTimeMillis()): ImportResult = db.withTransaction {
        val batch = "B-$now"
        var lessonsAdded = 0; var itemsAdded = 0
        for (lp in plan.lessons) {
            val l = lp.lesson
            if (db.lessonDao().insert(Lesson(l.id, l.topic, l.title, l.day, l.originalText, now, batch)) != -1L) lessonsAdded++
            for (p in lp.newItems) {
                val inserted = db.itemDao().insert(Item(
                    id = p.id, lessonId = l.id, type = p.type, headword = p.headword, meaning = p.meaning,
                    definition = p.definition, pronunciation = p.pronunciation, partOfSpeech = p.partOfSpeech,
                    examples = org.json.JSONArray(p.examples).toString(),
                    wordFamily = org.json.JSONArray(p.wordFamily).toString(),
                    collocations = org.json.JSONArray(p.collocations).toString(),
                    level = p.level, body = p.body, createdAt = now))
                if (inserted != -1L) {
                    itemsAdded++
                    if (p.type in ItemType.REVIEWABLE) db.reviewDao().insertState(ReviewState(itemId = p.id))
                }
            }
        }
        ImportResult(lessonsAdded, itemsAdded, plan.duplicateLessonCount)
    }
}
