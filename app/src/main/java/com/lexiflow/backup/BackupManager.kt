package com.lexiflow.backup

import androidx.room.withTransaction
import com.lexiflow.data.*
import org.json.JSONArray
import org.json.JSONObject

data class MergeReport(
    val lessonsAdded: Int, val lessonsAlreadyPresent: Int,
    val itemsAdded: Int, val itemsAlreadyPresent: Int,
    val reviewStatesAdded: Int, val reviewStatesAdvancedFromBackup: Int,
    val logsAdded: Int, val quizResultsAdded: Int,
    val skippedOrphans: Int, val error: String? = null
)

/** What a backup file would add, computed WITHOUT touching the database. */
data class BackupPreview(
    val exportedAt: Long?,
    val lessonsNew: Int, val lessonsAlreadyPresent: Int,
    val itemsNew: Int, val itemsAlreadyPresent: Int,
    val reviewLogsInFile: Int, val quizResultsInFile: Int,
    val error: String? = null
)

/**
 * Export = full JSON snapshot of all five tables.
 * Import = MERGE. Existing rows are never deleted or overwritten. The one exception is a review
 * schedule: if the backup holds a strictly more recent review of the same item, that schedule is
 * adopted (both histories are kept in review_logs) and the count is reported.
 */
class BackupManager(private val db: AppDatabase) {
    companion object { const val FORMAT = "lexiflow-backup"; const val VERSION = 1 }

    suspend fun export(now: Long = System.currentTimeMillis()): String = db.withTransaction {
        JSONObject().apply {
            put("format", FORMAT); put("version", VERSION); put("exportedAt", now)
            put("lessons", arr(db.lessonDao().getAll()) { l -> JSONObject().put("id", l.id).put("topic", l.topic)
                .put("title", l.title).put("day", l.day ?: JSONObject.NULL).put("originalText", l.originalText)
                .put("importedAt", l.importedAt).put("importBatchId", l.importBatchId) })
            put("items", arr(db.itemDao().getAll()) { i -> JSONObject().put("id", i.id).put("lessonId", i.lessonId)
                .put("type", i.type).put("headword", i.headword).put("meaning", i.meaning)
                .put("definition", i.definition).put("pronunciation", i.pronunciation)
                .put("partOfSpeech", i.partOfSpeech).put("examples", i.examples).put("wordFamily", i.wordFamily)
                .put("collocations", i.collocations).put("level", i.level).put("body", i.body)
                .put("userNotes", i.userNotes).put("createdAt", i.createdAt) })
            put("reviewStates", arr(db.reviewDao().getAllStates()) { s -> JSONObject().put("itemId", s.itemId)
                .put("status", s.status).put("easeFactor", s.easeFactor).put("intervalDays", s.intervalDays)
                .put("repetitions", s.repetitions).put("lapses", s.lapses).put("dueAt", s.dueAt ?: JSONObject.NULL)
                .put("lastReviewedAt", s.lastReviewedAt ?: JSONObject.NULL).put("markedDifficult", s.markedDifficult) })
            put("reviewLogs", arr(db.reviewDao().getAllLogs()) { g -> JSONObject().put("itemId", g.itemId)
                .put("reviewedAt", g.reviewedAt).put("rating", g.rating).put("intervalBefore", g.intervalBefore)
                .put("intervalAfter", g.intervalAfter).put("easeAfter", g.easeAfter) })
            put("quizResults", arr(db.quizDao().getAll()) { q -> JSONObject().put("takenAt", q.takenAt)
                .put("quizType", q.quizType).put("total", q.total).put("correct", q.correct)
                .put("detailsJson", q.detailsJson) })
        }.toString(2)
    }

    suspend fun mergeFrom(json: String): MergeReport {
        val root = try { JSONObject(json) } catch (e: Exception) { return empty("Not a valid backup file.") }
        if (root.optString("format") != FORMAT) return empty("This file is not a LexiFlow backup.")
        if (root.optInt("version", 0) > VERSION) return empty("This backup was made by a newer version of LexiFlow.")

        return db.withTransaction {
            var la = 0; var lp = 0; var ia = 0; var ip = 0; var sa = 0; var sadv = 0; var ga = 0; var qa = 0; var orphans = 0
            for (o in objs(root, "lessons")) {
                val ok = db.lessonDao().insert(Lesson(o.getString("id"), o.getString("topic"), o.getString("title"),
                    if (o.isNull("day")) null else o.getInt("day"), o.getString("originalText"),
                    o.getLong("importedAt"), o.optString("importBatchId", "backup")))
                if (ok != -1L) la++ else lp++
            }
            val lessonIds = db.lessonDao().allIds().toHashSet()
            for (o in objs(root, "items")) {
                if (o.getString("lessonId") !in lessonIds) { orphans++; continue }
                val ok = db.itemDao().insert(Item(o.getString("id"), o.getString("lessonId"), o.getString("type"),
                    o.getString("headword"), o.optString("meaning"), o.optString("definition"),
                    o.optString("pronunciation"), o.optString("partOfSpeech"), o.optString("examples", "[]"),
                    o.optString("wordFamily", "[]"), o.optString("collocations", "[]"), o.optString("level"),
                    o.optString("body"), o.optString("userNotes"), o.getLong("createdAt")))
                if (ok != -1L) ia++ else ip++
            }
            val itemIds = db.itemDao().allIds().toHashSet()
            for (o in objs(root, "reviewStates")) {
                val id = o.getString("itemId")
                if (id !in itemIds) { orphans++; continue }
                val incoming = ReviewState(id, o.getString("status"), o.getDouble("easeFactor"), o.getInt("intervalDays"),
                    o.getInt("repetitions"), o.getInt("lapses"), if (o.isNull("dueAt")) null else o.getLong("dueAt"),
                    if (o.isNull("lastReviewedAt")) null else o.getLong("lastReviewedAt"), o.optBoolean("markedDifficult"))
                val local = db.reviewDao().getState(id)
                if (local == null) { db.reviewDao().insertState(incoming); sa++ }
                else if ((incoming.lastReviewedAt ?: 0L) > (local.lastReviewedAt ?: 0L)) {
                    db.reviewDao().updateState(incoming.copy(markedDifficult = local.markedDifficult || incoming.markedDifficult)); sadv++
                }
            }
            for (o in objs(root, "reviewLogs")) {
                if (o.getString("itemId") !in itemIds) { orphans++; continue }
                if (db.reviewDao().insertLog(ReviewLog(0, o.getString("itemId"), o.getLong("reviewedAt"), o.getInt("rating"),
                        o.getInt("intervalBefore"), o.getInt("intervalAfter"), o.getDouble("easeAfter"))) != -1L) ga++
            }
            for (o in objs(root, "quizResults")) {
                if (db.quizDao().insert(QuizResult(0, o.getLong("takenAt"), o.getString("quizType"),
                        o.getInt("total"), o.getInt("correct"), o.optString("detailsJson", "[]"))) != -1L) qa++
            }
            MergeReport(la, lp, ia, ip, sa, sadv, ga, qa, orphans)
        }
    }

    /** Read-only look at a backup file so the user can confirm before anything is merged. */
    suspend fun preview(json: String): BackupPreview {
        fun fail(m: String) = BackupPreview(null, 0, 0, 0, 0, 0, 0, m)
        val root = try { JSONObject(json) } catch (e: Exception) { return fail("Not a valid backup file.") }
        if (root.optString("format") != FORMAT) return fail("This file is not a LexiFlow backup.")
        if (root.optInt("version", 0) > VERSION) return fail("This backup was made by a newer version of LexiFlow.")
        return try {
            val knownLessons = db.lessonDao().allIds().toHashSet()
            val knownItems = db.itemDao().allIds().toHashSet()
            val lessonIds = objs(root, "lessons").map { it.getString("id") }
            val itemIds = objs(root, "items").map { it.getString("id") }
            BackupPreview(
                exportedAt = if (root.has("exportedAt")) root.optLong("exportedAt") else null,
                lessonsNew = lessonIds.count { it !in knownLessons }, lessonsAlreadyPresent = lessonIds.count { it in knownLessons },
                itemsNew = itemIds.count { it !in knownItems }, itemsAlreadyPresent = itemIds.count { it in knownItems },
                reviewLogsInFile = root.optJSONArray("reviewLogs")?.length() ?: 0,
                quizResultsInFile = root.optJSONArray("quizResults")?.length() ?: 0)
        } catch (e: Exception) { fail("The backup file is damaged: ${e.message}") }
    }

    private fun empty(err: String) = MergeReport(0, 0, 0, 0, 0, 0, 0, 0, 0, err)
    private fun objs(root: JSONObject, key: String): List<JSONObject> =
        root.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()
    private fun <T> arr(list: List<T>, f: (T) -> JSONObject) = JSONArray().also { a -> list.forEach { a.put(f(it)) } }
}
