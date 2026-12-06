package com.lexiflow.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.ImportUi
import com.lexiflow.MainViewModel
import com.lexiflow.importer.ImportPlan

@Composable
fun ImportScreen(vm: MainViewModel, onViewLessons: () -> Unit) {
    val ui by vm.importUi.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var name = "Selected file"
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0 && c.moveToFirst()) name = c.getString(i) ?: name
                }
            } catch (e: Exception) { /* name is cosmetic */ }
            vm.analyzeFile(uri, name)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        when (val s = ui) {
            is ImportUi.Idle -> ImportInput(vm, text, { text = it }, onPick = { picker.launch(arrayOf("*/*")) })
            is ImportUi.Working -> {
                Text("Reading lesson...", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            is ImportUi.Failed -> {
                Text("This lesson cannot be imported", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(6.dp))
                Text(s.message, style = MaterialTheme.typography.bodyMedium)
                Text("Nothing was changed in your library.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.resetImport() }) { Text("Back") }
                    if (s.offerPlainText && s.rawText.isNotBlank())
                        OutlinedButton(onClick = { vm.forcePlainText(s.rawText) }) { Text("Import as plain text") }
                }
            }
            is ImportUi.NeedsPlainTextDetails -> PlainTextForm(s.text, s.note,
                onPreview = { topic, title, day -> vm.analyzePlainText(s.text, topic, title, day) },
                onCancel = { vm.resetImport() })
            is ImportUi.Preview -> ImportPreviewPanel(s.plan, s.source,
                onConfirm = { vm.confirmImport() }, onCancel = { vm.resetImport() })
            is ImportUi.Done -> {
                Text("Import complete", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("${s.result.lessonsAdded} lesson(s) added", style = MaterialTheme.typography.bodyLarge)
                Text("${s.result.itemsAdded} item(s) added", style = MaterialTheme.typography.bodyLarge)
                if (s.result.lessonsSkippedAsDuplicate > 0)
                    Text("${s.result.lessonsSkippedAsDuplicate} lesson(s) were already in your library; only their new items were added.",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                Text("Existing lessons, notes and review history were not touched.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { text = ""; vm.resetImport(); onViewLessons() }) { Text("View lessons") }
                    OutlinedButton(onClick = { text = ""; vm.resetImport() }) { Text("Import another") }
                }
            }
        }
    }
}

@Composable
private fun ImportInput(vm: MainViewModel, text: String, onText: (String) -> Unit, onPick: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf("") }
    Text("Import a lesson", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(6.dp))
    Text("Paste LexiFlow JSON or plain lesson text, or choose a .json / .txt file. You will see exactly what will be added and must confirm before anything is saved.",
        style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(text, onText, Modifier.fillMaxWidth(), minLines = 8, maxLines = 14, label = { Text("Lesson JSON or text") })
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { vm.analyzeText(text) }, enabled = text.isNotBlank()) { Text("Preview import") }
        OutlinedButton(onClick = onPick) { Text("Choose file") }
        if (text.isNotEmpty()) TextButton(onClick = { onText("") }) { Text("Clear") }
    }
    SectionTitle("Need JSON?")
    Text("Use the conversion prompt with any AI assistant to turn a lesson into LexiFlow JSON, or start from the blank template.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            try {
                val raw = vm.readAsset("chatgpt-conversion-prompt.md")
                val parts = raw.split("\n---\n")
                clipboard.setText(AnnotatedString(if (parts.size >= 2) parts[1].trim() else raw))
                copied = "Conversion prompt copied."
            } catch (e: Exception) { copied = "Could not copy: ${e.message}" }
        }) { Text("Copy prompt") }
        OutlinedButton(onClick = {
            try {
                clipboard.setText(AnnotatedString(vm.readAsset("lexiflow-import-TEMPLATE.json")))
                copied = "Blank template copied."
            } catch (e: Exception) { copied = "Could not copy: ${e.message}" }
        }) { Text("Copy template") }
    }
    if (copied.isNotEmpty()) Text(copied, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun PlainTextForm(text: String, note: String, onPreview: (String, String, String) -> Unit, onCancel: () -> Unit) {
    var topic by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf("") }
    Text("Save as a plain-text lesson", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(6.dp))
    Text(note, style = MaterialTheme.typography.bodyMedium)
    Text("${text.length} characters. The full text is stored unchanged as one Uncategorized item.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Lesson title (required)") }, singleLine = true)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(topic, { topic = it }, Modifier.fillMaxWidth(), label = { Text("Topic (optional)") }, singleLine = true)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(day, { day = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Day number (optional)") }, singleLine = true)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onPreview(topic, title, day) }, enabled = title.isNotBlank()) { Text("Preview import") }
        OutlinedButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
private fun ImportPreviewPanel(plan: ImportPlan, source: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Text("Import preview", style = MaterialTheme.typography.titleLarge)
    Text("Source: $source", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(10.dp))
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text("${plan.newLessonCount} new lesson(s)", style = MaterialTheme.typography.titleMedium)
            Text("${plan.duplicateLessonCount} lesson(s) already in your library", style = MaterialTheme.typography.bodyMedium)
            Text("${plan.newItemCount} new item(s) will be added", style = MaterialTheme.typography.bodyMedium)
            val byType = TYPE_ORDER.map { it to plan.newItemsOfType(it) }.filter { it.second > 0 }
            if (byType.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                byType.forEach { (t, n) -> Text("$n  ${typeLabel(t)}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
    if (plan.nothingToAdd) {
        Spacer(Modifier.height(10.dp))
        Text("Everything in this file is already in your library. There is nothing to add.", style = MaterialTheme.typography.bodyMedium)
    }
    if (plan.warnings.isNotEmpty()) {
        SectionTitle("Notes (${plan.warnings.size})")
        plan.warnings.forEach { Text("- $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 2.dp)) }
    }
    SectionTitle("Lessons")
    plan.lessons.forEach { lp ->
        val l = lp.lesson
        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text(l.title, style = MaterialTheme.typography.titleSmall)
                Text(buildString {
                    append(l.topic); if (l.day != null) append("  |  Day ${l.day}")
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                if (lp.alreadyImported) {
                    Tag("Already imported", container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text("${lp.existingItemCount} existing item(s) kept unchanged; ${lp.newItems.size} new item(s) to add.",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Tag("New lesson")
                    Text("${lp.newItems.size} item(s) to add.", style = MaterialTheme.typography.bodySmall)
                }
                if (l.exactDuplicatesInFile > 0) Text("${l.exactDuplicatesInFile} exact duplicate(s) inside the file were ignored.",
                    style = MaterialTheme.typography.bodySmall)
                if (lp.newItems.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    val sample = lp.newItems.take(6).joinToString(", ") { it.headword }
                    Text(sample + if (lp.newItems.size > 6) ", and ${lp.newItems.size - 6} more" else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("Importing only adds. Nothing already in your library is changed or deleted.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onConfirm, enabled = !plan.nothingToAdd) { Text("Confirm import") }
        OutlinedButton(onClick = onCancel) { Text("Cancel") }
    }
}
