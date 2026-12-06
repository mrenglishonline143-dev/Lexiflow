package com.lexiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.MainViewModel
import com.lexiflow.data.ItemType
import com.lexiflow.domain.Scheduler

@Composable
fun ItemDetailScreen(vm: MainViewModel, itemId: String, onOpenLesson: (String) -> Unit) {
    val db = vm.db
    val item by remember(itemId) { db.itemDao().observe(itemId) }.collectAsStateWithLifecycle(null)
    val state by remember(itemId) { db.reviewDao().observeState(itemId) }.collectAsStateWithLifecycle(null)
    val it0 = item
    if (it0 == null) { EmptyState("Item not found", "This item is not in the library."); return }

    var notes by remember(it0.id) { mutableStateOf(it0.userNotes) }
    val examples = remember(it0.examples) { jsonList(it0.examples) }
    val family = remember(it0.wordFamily) { jsonList(it0.wordFamily) }
    val collocations = remember(it0.collocations) { jsonList(it0.collocations) }
    val speakable = it0.type == ItemType.VOCAB || it0.type == ItemType.PHRASE

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TtsBanner(vm, Modifier.padding(bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(typeLabelSingular(it0.type))
            if (it0.level.isNotBlank()) Tag("Level: ${it0.level}")
            if (it0.partOfSpeech.isNotBlank()) Tag(it0.partOfSpeech)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionContainer(Modifier.weight(1f, fill = false)) {
                Text(it0.headword, style = MaterialTheme.typography.headlineSmall)
            }
            if (speakable) {
                SpeakButton(vm, it0.headword)
                SpeakButton(vm, it0.headword, slow = true)
            }
        }
        if (speakable) Text("Speaker: normal speed. Second speaker: slow.", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (it0.pronunciation.isNotBlank()) Text("Pronunciation: ${it0.pronunciation}", style = MaterialTheme.typography.bodyMedium)

        if (it0.meaning.isNotBlank()) { SectionTitle("Meaning"); SelectionContainer { Text(it0.meaning, style = MaterialTheme.typography.bodyLarge) } }
        if (it0.definition.isNotBlank()) { SectionTitle("Definition"); SelectionContainer { Text(it0.definition, style = MaterialTheme.typography.bodyLarge) } }
        if (examples.isNotEmpty()) {
            SectionTitle("Examples")
            examples.forEach { ex ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelectionContainer(Modifier.weight(1f)) { Text(ex, style = MaterialTheme.typography.bodyMedium) }
                    SpeakButton(vm, ex)
                }
            }
        }
        if (family.isNotEmpty()) { SectionTitle("Word family"); Text(family.joinToString(", "), style = MaterialTheme.typography.bodyMedium) }
        if (collocations.isNotEmpty()) { SectionTitle("Collocations"); collocations.forEach { Text("- $it", style = MaterialTheme.typography.bodyMedium) } }
        if (it0.body.isNotBlank()) { SectionTitle("Details"); SelectionContainer { Text(it0.body, style = MaterialTheme.typography.bodyMedium) } }

        val st = state
        if (st != null) {
            SectionTitle("Review status")
            Text("${statusLabel(st.status)}  |  interval ${st.intervalDays} day(s)  |  ${st.lapses} lapse(s)",
                style = MaterialTheme.typography.bodyMedium)
            val due = st.dueAt
            Text(if (due == null) "Not reviewed yet" else "Next review: ${formatDateTime(due)}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Switch(checked = st.markedDifficult, onCheckedChange = { vm.toggleDifficult(it0.id, it) })
                Spacer(Modifier.width(8.dp))
                Text("Mark as difficult")
            }
            Text("Reaching ${Scheduler.LEARNED_THRESHOLD_DAYS} days between reviews marks an item as Learned.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionTitle("My notes")
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("Personal notes") })
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.saveNotes(it0.id, notes) }, enabled = notes != it0.userNotes) { Text("Save notes") }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { onOpenLesson(it0.lessonId) }) { Text("Open source lesson") }
    }
}
