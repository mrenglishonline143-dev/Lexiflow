package com.lexiflow.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.BackupUi
import com.lexiflow.MainViewModel
import com.lexiflow.backup.BackupPreview
import com.lexiflow.backup.MergeReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(vm: MainViewModel) {
    val db = vm.db
    val ui by vm.backupUi.collectAsStateWithLifecycle()
    val lessons by remember { db.lessonDao().observeCount() }.collectAsStateWithLifecycle(0)
    val items by remember { db.itemDao().observeCount() }.collectAsStateWithLifecycle(0)
    val logs by remember { db.reviewDao().observeLogCount() }.collectAsStateWithLifecycle(0)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.previewBackup(uri)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        when (val s = ui) {
            is BackupUi.Idle -> {
                Text("Backup and restore", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Currently stored on this phone", style = MaterialTheme.typography.titleSmall)
                        Text("$lessons lessons  |  $items items  |  $logs review ratings", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                SectionTitle("Export a backup")
                Text("Saves everything (lessons, items, notes, review schedules and full review history) to one file that you choose where to keep. Copy it to cloud storage or a computer for safety.",
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    exportLauncher.launch("lexiflow-backup-$stamp.json")
                }, enabled = lessons > 0) { Text("Export backup") }
                if (lessons == 0) Text("There is nothing to export yet.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SectionTitle("Restore (merge) from a backup")
                Text("Adds whatever is missing from a LexiFlow backup file. It never deletes or overwrites your existing lessons, items, notes or review history. If the backup holds a newer review of the same item, that newer schedule is used and both histories are kept.",
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text("Choose backup file") }
            }
            is BackupUi.Working -> {
                Text("Working...", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            is BackupUi.Exported -> {
                Text(if (s.verified) "Backup saved and verified" else "Backup saved", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("${s.lessons} lessons, ${s.items} items, ${s.reviewLogs} review ratings.", style = MaterialTheme.typography.bodyLarge)
                Text(if (s.verified) "The file was read back and matches what was exported."
                     else "The file was written, but this device would not let LexiFlow read it back to double-check it. Keep a second copy and test the restore on a spare device when you can.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))
                Button(onClick = { vm.resetBackup() }) { Text("Done") }
            }
            is BackupUi.MergePreview -> {
                MergePreviewPanel(s.preview, onConfirm = { vm.confirmMerge() }, onCancel = { vm.resetBackup() })
            }
            is BackupUi.Merged -> {
                MergedPanel(s.report) { vm.resetBackup() }
            }
            is BackupUi.Failed -> {
                Text("This could not be completed", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(6.dp))
                Text(s.message, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { vm.resetBackup() }) { Text("Back") }
            }
        }
    }
}

@Composable
private fun MergePreviewPanel(p: BackupPreview, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Text("Backup preview", style = MaterialTheme.typography.titleLarge)
    val at = p.exportedAt
    if (at != null) Text("Created ${formatDateTime(at)}", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(10.dp))
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text("Lessons: ${p.lessonsNew} new, ${p.lessonsAlreadyPresent} already here", style = MaterialTheme.typography.bodyMedium)
            Text("Items: ${p.itemsNew} new, ${p.itemsAlreadyPresent} already here", style = MaterialTheme.typography.bodyMedium)
            Text("Review ratings in file: ${p.reviewLogsInFile}", style = MaterialTheme.typography.bodyMedium)
            Text("Quiz results in file: ${p.quizResultsInFile}", style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("Merging only adds missing data. Nothing on this phone is deleted. Review ratings already stored are skipped, not duplicated.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onConfirm) { Text("Confirm merge") }
        OutlinedButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
private fun MergedPanel(r: MergeReport, onDone: () -> Unit) {
    Text("Merge complete", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    Text("Lessons added: ${r.lessonsAdded} (already present: ${r.lessonsAlreadyPresent})", style = MaterialTheme.typography.bodyMedium)
    Text("Items added: ${r.itemsAdded} (already present: ${r.itemsAlreadyPresent})", style = MaterialTheme.typography.bodyMedium)
    Text("Review schedules added: ${r.reviewStatesAdded}", style = MaterialTheme.typography.bodyMedium)
    if (r.reviewStatesAdvancedFromBackup > 0)
        Text("Review schedules updated from a newer review in the backup: ${r.reviewStatesAdvancedFromBackup}", style = MaterialTheme.typography.bodyMedium)
    Text("Review ratings added: ${r.logsAdded}", style = MaterialTheme.typography.bodyMedium)
    Text("Quiz results added: ${r.quizResultsAdded}", style = MaterialTheme.typography.bodyMedium)
    if (r.skippedOrphans > 0)
        Text("${r.skippedOrphans} record(s) were skipped because the lesson or item they belong to is not in the file.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(12.dp))
    Button(onClick = onDone) { Text("Done") }
}
