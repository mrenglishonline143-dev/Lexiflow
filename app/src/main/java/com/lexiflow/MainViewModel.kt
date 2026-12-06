package com.lexiflow

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lexiflow.backup.BackupManager
import com.lexiflow.backup.BackupPreview
import com.lexiflow.backup.MergeReport
import com.lexiflow.data.AppDatabase
import com.lexiflow.data.Item
import com.lexiflow.domain.Rating
import com.lexiflow.domain.ReviewRepository
import com.lexiflow.importer.ImportPlan
import com.lexiflow.importer.ImportRepository
import com.lexiflow.importer.ImportResult
import com.lexiflow.importer.LessonParser
import com.lexiflow.importer.ParseResult
import com.lexiflow.tts.Speaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

sealed interface ImportUi {
    data object Idle : ImportUi
    data object Working : ImportUi
    /** Text was not JSON: ask for topic/title so it can be stored as a plain-text lesson. */
    data class NeedsPlainTextDetails(val text: String, val note: String) : ImportUi
    data class Preview(val plan: ImportPlan, val source: String) : ImportUi
    data class Failed(val message: String, val rawText: String, val offerPlainText: Boolean) : ImportUi
    data class Done(val result: ImportResult) : ImportUi
}

sealed interface BackupUi {
    data object Idle : BackupUi
    data object Working : BackupUi
    data class Exported(val lessons: Int, val items: Int, val reviewLogs: Int, val verified: Boolean) : BackupUi
    data class MergePreview(val json: String, val preview: BackupPreview) : BackupUi
    data class Merged(val report: MergeReport) : BackupUi
    data class Failed(val message: String) : BackupUi
}

enum class ReviewMode { DUE, NEW }

data class ReviewUi(
    val active: Boolean = false,
    val mode: ReviewMode = ReviewMode.DUE,
    val queue: List<Item> = emptyList(),
    val total: Int = 0,
    val rated: Int = 0,
    val againCount: Int = 0,
    val busy: Boolean = false,
    val finished: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val db: AppDatabase = AppDatabase.get(app)
    private val importRepo = ImportRepository(db)
    private val reviewRepo = ReviewRepository(db)
    private val backup = BackupManager(db)
    val speaker = Speaker(app)

    private val resolver get() = getApplication<Application>().contentResolver

    // ---------------------------------------------------------------- lesson import
    private val _import = MutableStateFlow<ImportUi>(ImportUi.Idle)
    val importUi: StateFlow<ImportUi> = _import

    fun resetImport() { _import.value = ImportUi.Idle }

    fun analyzeText(text: String, source: String = "Pasted text") {
        if (text.isBlank()) {
            _import.value = ImportUi.Failed("There is nothing to import. Paste lesson text or choose a file first.", text, false)
            return
        }
        viewModelScope.launch {
            _import.value = ImportUi.Working
            try {
                val parsed = withContext(Dispatchers.Default) { LessonParser.parse(text) }
                val err = parsed.error
                if (err != null) {
                    val t = text.trimStart()
                    val looksJson = t.startsWith("{") || t.startsWith("[")
                    _import.value = if (looksJson) {
                        ImportUi.Failed(err, text, offerPlainText = !err.startsWith("This is the blank template"))
                    } else {
                        ImportUi.NeedsPlainTextDetails(text, "This text is not LexiFlow JSON, so it can be saved as a plain-text lesson.")
                    }
                } else {
                    _import.value = ImportUi.Preview(importRepo.plan(parsed), source)
                }
            } catch (e: Exception) {
                _import.value = ImportUi.Failed("Could not read the lesson: ${e.message}", text, false)
            }
        }
    }

    fun analyzeFile(uri: Uri, displayName: String = "Selected file") {
        viewModelScope.launch {
            _import.value = ImportUi.Working
            try {
                val text = readText(uri)
                analyzeText(text, displayName)
            } catch (e: Exception) {
                _import.value = ImportUi.Failed("Could not read the file: ${e.message}", "", false)
            }
        }
    }

    fun forcePlainText(text: String) {
        _import.value = ImportUi.NeedsPlainTextDetails(text, "The lesson will be stored exactly as pasted. Nothing is changed or dropped.")
    }

    fun analyzePlainText(text: String, topic: String, title: String, day: String) {
        if (title.isBlank()) {
            _import.value = ImportUi.NeedsPlainTextDetails(text, "Please enter a lesson title.")
            return
        }
        viewModelScope.launch {
            _import.value = ImportUi.Working
            try {
                val lesson = LessonParser.parsePlainText(text, topic.trim().ifEmpty { "General" }, title.trim(), day.trim().toIntOrNull())
                _import.value = ImportUi.Preview(importRepo.plan(ParseResult(listOf(lesson), emptyList())), "Plain text")
            } catch (e: Exception) {
                _import.value = ImportUi.Failed("Could not prepare the lesson: ${e.message}", text, false)
            }
        }
    }

    fun confirmImport() {
        val current = _import.value as? ImportUi.Preview ?: return
        viewModelScope.launch {
            _import.value = ImportUi.Working
            try {
                _import.value = ImportUi.Done(importRepo.commit(current.plan))
            } catch (e: Exception) {
                // The commit runs in one transaction, so a failure leaves the database untouched.
                _import.value = ImportUi.Failed("Import failed and nothing was changed: ${e.message}", "", false)
            }
        }
    }

    /** Reads a bundled helper file (conversion prompt / blank template) for the copy buttons. */
    fun readAsset(name: String): String =
        getApplication<Application>().assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    // ---------------------------------------------------------------- backup
    private val _backup = MutableStateFlow<BackupUi>(BackupUi.Idle)
    val backupUi: StateFlow<BackupUi> = _backup

    fun resetBackup() { _backup.value = BackupUi.Idle }

    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            _backup.value = BackupUi.Working
            try {
                val json = backup.export()
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: throw IOException("Could not open the destination file.")
                }
                // Read the file back and compare, so a "success" message is never shown for a bad file.
                val readBack = withContext(Dispatchers.IO) {
                    try { resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } } catch (e: Exception) { null }
                }
                val root = JSONObject(json)
                _backup.value = BackupUi.Exported(
                    lessons = root.getJSONArray("lessons").length(),
                    items = root.getJSONArray("items").length(),
                    reviewLogs = root.getJSONArray("reviewLogs").length(),
                    verified = readBack == json)
            } catch (e: Exception) {
                _backup.value = BackupUi.Failed("Export failed: ${e.message}")
            }
        }
    }

    fun previewBackup(uri: Uri) {
        viewModelScope.launch {
            _backup.value = BackupUi.Working
            try {
                val json = readText(uri)
                val preview = backup.preview(json)
                _backup.value = if (preview.error != null) BackupUi.Failed(preview.error) else BackupUi.MergePreview(json, preview)
            } catch (e: Exception) {
                _backup.value = BackupUi.Failed("Could not read the backup file: ${e.message}")
            }
        }
    }

    fun confirmMerge() {
        val current = _backup.value as? BackupUi.MergePreview ?: return
        viewModelScope.launch {
            _backup.value = BackupUi.Working
            try {
                val report = backup.mergeFrom(current.json)
                _backup.value = if (report.error != null) BackupUi.Failed(report.error) else BackupUi.Merged(report)
            } catch (e: Exception) {
                // mergeFrom runs in one transaction: a damaged file rolls back and changes nothing.
                _backup.value = BackupUi.Failed("The backup could not be merged and nothing was changed: ${e.message}")
            }
        }
    }

    // ---------------------------------------------------------------- review session
    private val _review = MutableStateFlow(ReviewUi())
    val reviewUi: StateFlow<ReviewUi> = _review

    fun startReview(mode: ReviewMode) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val items = when (mode) {
                ReviewMode.DUE -> db.reviewDao().dueItems(now, 50)
                ReviewMode.NEW -> db.reviewDao().newItems(10)
            }
            _review.value = ReviewUi(active = true, mode = mode, queue = items, total = items.size, finished = items.isEmpty())
        }
    }

    fun rate(rating: Rating) {
        val ui = _review.value
        val current = ui.queue.firstOrNull() ?: return
        if (ui.busy) return
        _review.value = ui.copy(busy = true)
        viewModelScope.launch {
            try {
                reviewRepo.rate(current.id, rating)
                val rest = ui.queue.drop(1)
                // "Again" puts the card at the back of this session; its stored due time is 10 minutes.
                val next = if (rating == Rating.AGAIN) rest + current else rest
                _review.value = ui.copy(queue = next, rated = ui.rated + 1,
                    againCount = ui.againCount + if (rating == Rating.AGAIN) 1 else 0,
                    busy = false, finished = next.isEmpty())
            } catch (e: Exception) {
                _review.value = ui.copy(busy = false)
            }
        }
    }

    fun endReview() { _review.value = ReviewUi() }

    // ---------------------------------------------------------------- item edits
    fun toggleDifficult(itemId: String, flag: Boolean) {
        viewModelScope.launch { db.reviewDao().setDifficult(itemId, flag) }
    }

    fun saveNotes(itemId: String, notes: String) {
        viewModelScope.launch { db.itemDao().updateNotes(itemId, notes) }
    }

    // ---------------------------------------------------------------- helpers
    private suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("Could not open the file.")
        String(bytes, Charsets.UTF_8).removePrefix("﻿")
    }

    override fun onCleared() {
        speaker.shutdown()
        super.onCleared()
    }
}
