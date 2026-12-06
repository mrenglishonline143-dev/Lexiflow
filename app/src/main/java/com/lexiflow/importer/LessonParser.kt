package com.lexiflow.importer

import com.lexiflow.data.ItemType
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.security.MessageDigest

data class ParsedItem(
    val id: String, val type: String, val headword: String,
    val meaning: String = "", val definition: String = "", val pronunciation: String = "",
    val partOfSpeech: String = "", val examples: List<String> = emptyList(),
    val wordFamily: List<String> = emptyList(), val collocations: List<String> = emptyList(),
    val level: String = "", val body: String = ""
)

data class ParsedLesson(
    val id: String, val topic: String, val title: String, val day: Int?,
    val originalText: String, val items: List<ParsedItem>, val exactDuplicatesInFile: Int
)

data class ParseResult(val lessons: List<ParsedLesson>, val warnings: List<String>, val error: String? = null)

/**
 * Parses LexiFlow JSON (and plain pasted text). Pure Kotlin + org.json: no database, no Android UI.
 * Rule: nothing is silently dropped. Unknown fields go into `body`; unknown lesson keys become
 * UNCATEGORIZED items; anything skipped is reported as a warning.
 */
object LessonParser {
    private val SECTIONS = linkedMapOf(
        "vocabulary" to (ItemType.VOCAB to "word"),
        "phrases" to (ItemType.PHRASE to "phrase"),
        "grammar" to (ItemType.GRAMMAR to "title"),
        "topicNotes" to (ItemType.TOPIC_NOTE to "title"),
        "questions" to (ItemType.QA to "question"),
        "exercises" to (ItemType.EXERCISE to "prompt"),
        "speakingPrompts" to (ItemType.SPEAKING to "prompt"),
        "uncategorized" to (ItemType.UNCATEGORIZED to "title")
    )
    private val LESSON_KEYS = setOf("id", "topic", "title", "day", "originalText") + SECTIONS.keys
    private val ITEM_FIELDS = setOf("meaning", "translation", "definition", "pronunciation",
        "partOfSpeech", "examples", "wordFamily", "collocations", "level")

    fun norm(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
    fun hash(s: String): String = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
        .joinToString("") { "%02x".format(it) }.take(16)

    fun parse(text: String): ParseResult {
        val warnings = mutableListOf<String>()
        val root = try { JSONTokener(text.trim()).nextValue() } catch (e: JSONException) {
            return ParseResult(emptyList(), emptyList(), "This is not valid JSON: ${e.message}")
        }
        val lessonObjs: List<JSONObject> = when {
            root is JSONArray -> (0 until root.length()).mapNotNull { root.optJSONObject(it) }
            root is JSONObject -> {
                if (root.optBoolean("_template", false))
                    return ParseResult(emptyList(), emptyList(), "This is the blank template. Fill it with a real lesson first.")
                val arr = root.optJSONArray("lessons")
                if (arr != null) (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                else if (root.has("title")) listOf(root)
                else return ParseResult(emptyList(), emptyList(), "No \"lessons\" array found.")
            }
            else -> return ParseResult(emptyList(), emptyList(), "Unrecognized JSON structure.")
        }
        val lessons = lessonObjs.mapIndexedNotNull { idx, o -> parseLesson(o, idx + 1, warnings) }
        if (lessons.isEmpty()) return ParseResult(emptyList(), warnings, "No importable lessons were found.")
        return ParseResult(lessons, warnings)
    }

    /** Plain pasted text: the full text is kept as the lesson and as one Uncategorized item. */
    fun parsePlainText(text: String, topic: String, title: String, day: Int?): ParsedLesson {
        val lessonId = "L-" + hash(norm(topic) + "|" + norm(title) + "|" + (day ?: "") + "|" + hash(text))
        val item = ParsedItem(id = "$lessonId:" + hash("U|" + norm(text)), type = ItemType.UNCATEGORIZED,
            headword = "Pasted lesson text", body = text)
        return ParsedLesson(lessonId, topic, title, day, text, listOf(item), 0)
    }

    private fun parseLesson(o: JSONObject, n: Int, warnings: MutableList<String>): ParsedLesson? {
        val title = o.optString("title").trim()
        if (title.isEmpty()) { warnings += "Lesson #$n was skipped: it has no \"title\"."; return null }
        var topic = o.optString("topic").trim()
        if (topic.isEmpty()) { topic = "General"; warnings += "Lesson \"$title\": no topic given, using \"General\"." }
        val day = when (val d = o.opt("day")) { is Number -> d.toInt(); is String -> d.trim().toIntOrNull(); else -> null }
        val id = o.optString("id").trim().ifEmpty { "L-" + hash(norm(topic) + "|" + norm(title) + "|" + (day ?: "")) }
        var original = o.optString("originalText")
        if (original.isBlank()) {
            original = o.toString(2)
            warnings += "Lesson \"$title\": no originalText supplied, the full JSON was stored as the original."
        }

        val seen = HashSet<String>(); val seenFull = HashSet<String>(); var dup = 0; val items = mutableListOf<ParsedItem>()
        fun add(type: String, head: String, build: (String) -> ParsedItem, full: String) {
            // An entry whose type, headword AND content are identical to an earlier one is an exact duplicate: drop it.
            val fullHash = hash(type + "|" + norm(head) + "|" + norm(full))
            if (!seenFull.add(fullHash)) { dup++; return }
            // Same headword but different content: keep both, the later one gets the content-based id (id format unchanged).
            var key = "$id:" + hash(type + "|" + norm(head.ifBlank { full }))
            if (key in seen) key = "$id:" + fullHash
            if (!seen.add(key)) { dup++; return }
            items += build(key)
        }

        for ((section, meta) in SECTIONS) {
            val arr = o.optJSONArray(section) ?: continue
            val (type, headKey) = meta
            for (i in 0 until arr.length()) {
                val v = arr.opt(i)
                if (v is JSONObject) {
                    val head = v.optString(headKey).trim().ifEmpty { v.optString("title").trim() }
                    val rest = StringBuilder()
                    v.keys().forEach { k ->
                        if (k != headKey && k !in ITEM_FIELDS && !(k == "title" && head == v.optString("title").trim()))
                            rest.appendLine("$k: ${v.opt(k)}")
                    }
                    val meaning = v.optString("meaning").ifEmpty { v.optString("translation") }
                    val pi = ParsedItem("", type, head.ifEmpty { "(untitled)" }, meaning.trim(),
                        v.optString("definition").trim(), v.optString("pronunciation").trim(),
                        v.optString("partOfSpeech").trim(), strList(v, "examples"), strList(v, "wordFamily"),
                        strList(v, "collocations"), v.optString("level").trim(), rest.toString().trim())
                    add(type, head, { pi.copy(id = it) }, v.toString())
                } else if (v != null && v != JSONObject.NULL) {
                    val s = v.toString()
                    add(type, s, { ParsedItem(it, type, s) }, s)
                }
            }
        }
        for (k in o.keys()) if (k !in LESSON_KEYS) {
            val body = o.opt(k).toString()
            add(ItemType.UNCATEGORIZED, k, { ParsedItem(it, ItemType.UNCATEGORIZED, k, body = body) }, body)
            warnings += "Lesson \"$title\": unknown field \"$k\" was kept under Uncategorized."
        }
        return ParsedLesson(id, topic, title, day, original, items, dup)
    }

    private fun strList(o: JSONObject, key: String): List<String> = when (val v = o.opt(key)) {
        is JSONArray -> (0 until v.length()).map { v.opt(it).toString().trim() }.filter { it.isNotEmpty() }
        is String -> if (v.isBlank()) emptyList() else listOf(v.trim())
        else -> emptyList()
    }
}
