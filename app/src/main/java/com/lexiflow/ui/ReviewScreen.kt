package com.lexiflow.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.MainViewModel
import com.lexiflow.ReviewMode
import com.lexiflow.ReviewUi
import com.lexiflow.data.Item
import com.lexiflow.data.ItemType
import com.lexiflow.data.ReviewState
import com.lexiflow.data.Status
import com.lexiflow.domain.Rating
import com.lexiflow.domain.Scheduler
import com.lexiflow.domain.SrsState
import kotlinx.coroutines.delay

@Composable
fun ReviewScreen(vm: MainViewModel, onImport: () -> Unit) {
    val ui by vm.reviewUi.collectAsStateWithLifecycle()
    if (ui.active && !ui.finished) {
        BackHandler { vm.endReview() }
        ReviewCardScreen(vm, ui)
    } else if (ui.active && ui.finished) {
        SessionSummary(ui) { vm.endReview() }
    } else {
        ReviewStart(vm, onImport)
    }
}

@Composable
private fun ReviewStart(vm: MainViewModel, onImport: () -> Unit) {
    val db = vm.db
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(30_000); value = System.currentTimeMillis() } }
    val due by remember(now) { db.reviewDao().observeDueCount(now) }.collectAsStateWithLifecycle(0)
    val newCount by remember { db.reviewDao().observeCountByStatus(Status.NEW) }.collectAsStateWithLifecycle(0)
    val learning by remember { db.reviewDao().observeCountByStatus(Status.LEARNING) }.collectAsStateWithLifecycle(0)
    val learned by remember { db.reviewDao().observeCountByStatus(Status.LEARNED) }.collectAsStateWithLifecycle(0)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TtsBanner(vm, Modifier.padding(bottom = 12.dp))
        if (due + newCount + learning + learned == 0) {
            EmptyState("No review items yet", "Words and phrases from imported lessons appear here for spaced review.")
            Button(onClick = onImport, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Import a lesson") }
            return@Column
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Due now", due.toString(), Modifier.weight(1f))
            StatCard("New", newCount.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Learning", learning.toString(), Modifier.weight(1f))
            StatCard("Learned", learned.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = { vm.startReview(ReviewMode.DUE) }, enabled = due > 0, modifier = Modifier.fillMaxWidth()) {
            Text(if (due > 0) "Review due items ($due)" else "No items are due")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { vm.startReview(ReviewMode.NEW) }, enabled = newCount > 0, modifier = Modifier.fillMaxWidth()) {
            Text(if (newCount > 0) "Learn new items (up to 10)" else "No new items")
        }
        Spacer(Modifier.height(12.dp))
        Text("Rate each card honestly. Again brings it back in 10 minutes; Hard, Good and Easy push it further away. Every rating is saved permanently.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun intervalLabel(s: ReviewState, r: Rating): String {
    if (r == Rating.AGAIN) return "10 min"
    val d = Scheduler.next(SrsState(s.easeFactor, s.intervalDays, s.repetitions, s.lapses), r).intervalDays
    return when {
        d < 30 -> "$d d"
        d < 365 -> "${d / 30} mo"
        else -> "${d / 365} yr"
    }
}

@Composable
private fun ReviewCardScreen(vm: MainViewModel, ui: ReviewUi) {
    val item: Item = ui.queue.first()
    var revealed by remember(item.id, ui.rated) { mutableStateOf(false) }
    val state by produceState<ReviewState?>(null, item.id, ui.rated) { value = vm.db.reviewDao().getState(item.id) }
    val examples = remember(item.id) { jsonList(item.examples) }
    val collocations = remember(item.id) { jsonList(item.collocations) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${ui.queue.size} left  |  ${ui.rated} rated", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.endReview() }) { Text("End session") }
        }
        LinearProgressIndicator(progress = { if (ui.total == 0) 0f else (ui.rated.toFloat() / (ui.rated + ui.queue.size)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth())
        TtsBanner(vm, Modifier.padding(top = 8.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Tag(if (item.type == ItemType.PHRASE) "Phrase" else "Word")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.headword, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f, fill = false))
                        SpeakButton(vm, item.headword)
                        SpeakButton(vm, item.headword, slow = true)
                    }
                    if (item.pronunciation.isNotBlank()) Text(item.pronunciation, style = MaterialTheme.typography.bodyMedium)
                    if (item.partOfSpeech.isNotBlank()) Text(item.partOfSpeech, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (revealed) {
                        HorizontalDivider(Modifier.padding(vertical = 12.dp))
                        if (item.meaning.isNotBlank()) Text(item.meaning, style = MaterialTheme.typography.titleMedium)
                        if (item.definition.isNotBlank()) Text(item.definition, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp))
                        if (item.meaning.isBlank() && item.definition.isBlank() && item.body.isNotBlank())
                            Text(item.body, style = MaterialTheme.typography.bodyMedium)
                        examples.forEach { ex ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("- $ex", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                SpeakButton(vm, ex)
                            }
                        }
                        if (collocations.isNotEmpty()) Text("Collocations: " + collocations.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }

        val st = state
        if (!revealed) {
            Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
        } else if (st != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(Rating.AGAIN to "Again", Rating.HARD to "Hard", Rating.GOOD to "Good", Rating.EASY to "Easy").forEach { (r, label) ->
                    Button(onClick = { vm.rate(r) }, enabled = !ui.busy, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label); Text(intervalLabel(st, r), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Switch(checked = st.markedDifficult, onCheckedChange = { vm.toggleDifficult(item.id, it) })
                Spacer(Modifier.width(8.dp)); Text("Mark as difficult", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SessionSummary(ui: ReviewUi, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (ui.total == 0) {
            Text("Nothing to review right now", style = MaterialTheme.typography.titleLarge)
            Text("Come back when more items are due.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text("Session complete", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text("${ui.rated} ratings saved, ${ui.againCount} marked Again.", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onDone) { Text("Done") }
    }
}
