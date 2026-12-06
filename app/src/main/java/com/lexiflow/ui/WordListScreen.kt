package com.lexiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.MainViewModel
import com.lexiflow.data.Item
import com.lexiflow.data.ReviewState
import com.lexiflow.data.Status
import kotlinx.coroutines.flow.combine

private data class WordRow(val item: Item, val state: ReviewState?)

/** One screen used for both Vocabulary and Phrases. */
@Composable
fun WordListScreen(vm: MainViewModel, type: String, noun: String, onOpenItem: (String) -> Unit, onImport: () -> Unit) {
    val db = vm.db
    var query by rememberSaveable(type) { mutableStateOf("") }
    var filter by rememberSaveable(type) { mutableStateOf("ALL") }
    val flow = remember(type, query) {
        combine(db.itemDao().search(type, query.trim()), db.reviewDao().observeAllStates()) { items, states ->
            val byId = states.associateBy { it.itemId }
            items.map { WordRow(it, byId[it.id]) }
        }
    }
    val all by flow.collectAsStateWithLifecycle(emptyList())
    val rows = remember(all, filter) {
        when (filter) {
            "NEW", "LEARNING", "LEARNED" -> all.filter { it.state?.status == filter }
            "DIFFICULT" -> all.filter { it.state?.markedDifficult == true }
            else -> all
        }
    }

    Column(Modifier.fillMaxSize()) {
        TtsBanner(vm, Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(16.dp, 8.dp, 16.dp, 0.dp),
            label = { Text("Search $noun") }, singleLine = true)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All", Status.NEW to "New", Status.LEARNING to "Learning",
                Status.LEARNED to "Learned", "DIFFICULT" to "Difficult").forEach { (key, label) ->
                FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
            }
        }
        Text("${rows.size} $noun", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (rows.isEmpty()) {
            if (all.isEmpty() && query.isBlank()) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState("Nothing here yet", "Import a lesson that contains $noun.")
                    Button(onClick = onImport) { Text("Import a lesson") }
                }
            } else EmptyState("No matches", "Nothing matches the current search and filter.")
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { it.item.id }) { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Card(onClick = { onOpenItem(r.item.id) }, modifier = Modifier.weight(1f)) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(r.item.headword, style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    if (r.item.partOfSpeech.isNotBlank()) Tag(r.item.partOfSpeech)
                                }
                                val sub = r.item.meaning.ifBlank { r.item.definition }
                                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Tag(statusLabel(r.state?.status))
                                    if (r.state?.markedDifficult == true) Tag("Difficult",
                                        container = MaterialTheme.colorScheme.tertiaryContainer,
                                        content = MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                            }
                        }
                        SpeakButton(vm, r.item.headword)
                    }
                }
            }
        }
    }
}
