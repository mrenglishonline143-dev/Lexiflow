package com.lexiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.MainViewModel
import com.lexiflow.data.Item
import com.lexiflow.data.ItemType

@Composable
fun LessonsScreen(vm: MainViewModel, onOpenLesson: (String) -> Unit, onImport: () -> Unit) {
    val db = vm.db
    var query by rememberSaveable { mutableStateOf("") }
    val lessons by remember(query) { db.lessonDao().search(query.trim()) }.collectAsStateWithLifecycle(emptyList())
    val counts by remember { db.itemDao().observeCountsPerLesson() }.collectAsStateWithLifecycle(emptyList())
    val countMap = remember(counts) { counts.associate { it.lessonId to it.count } }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 4.dp),
            label = { Text("Search lessons") }, singleLine = true)
        if (lessons.isEmpty()) {
            if (query.isBlank()) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    EmptyState("No lessons yet", "Import a lesson to see it here.")
                    Button(onClick = onImport) { Text("Import a lesson") }
                }
            } else EmptyState("No matches", "No lesson matches \"$query\".")
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(lessons, key = { it.id }) { l ->
                    ElevatedCard(onClick = { onOpenLesson(l.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(l.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text(buildString {
                                append(l.topic)
                                if (l.day != null) append("  |  Day ${l.day}")
                                append("  |  ${countMap[l.id] ?: 0} items")
                            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Imported ${formatDate(l.importedAt)}", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonDetailScreen(vm: MainViewModel, lessonId: String, onOpenItem: (String) -> Unit) {
    val db = vm.db
    val lesson by remember(lessonId) { db.lessonDao().observe(lessonId) }.collectAsStateWithLifecycle(null)
    val items by remember(lessonId) { db.itemDao().observeByLesson(lessonId) }.collectAsStateWithLifecycle(emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val l = lesson
    if (l == null) { EmptyState("Lesson not found", "This lesson is not in the library."); return }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp)) {
            Text(l.title, style = MaterialTheme.typography.titleLarge)
            Text(buildString {
                append(l.topic)
                if (l.day != null) append("  |  Day ${l.day}")
                append("  |  Imported ${formatDate(l.importedAt)}")
            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Items (${items.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Original text") })
        }
        if (tab == 0) {
            if (items.isEmpty()) EmptyState("No items", "This lesson has no extracted items. The original text is kept in the other tab.")
            else {
                val grouped = items.groupBy { it.type }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    for (type in TYPE_ORDER) {
                        val group = grouped[type] ?: continue
                        item(key = "h-$type") { SectionTitle("${typeLabel(type)} (${group.size})") }
                        items(group, key = { it.id }) { it2 -> ItemRow(vm, it2, onOpenItem) }
                    }
                }
            }
        } else {
            SelectionContainer {
                Text(l.originalText, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ItemRow(vm: MainViewModel, item: Item, onOpen: (String) -> Unit) {
    val speakable = item.type == ItemType.VOCAB || item.type == ItemType.PHRASE
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Card(onClick = { onOpen(item.id) }, modifier = Modifier.weight(1f)) {
            Column(Modifier.padding(12.dp)) {
                Text(item.headword, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = item.meaning.ifBlank { item.definition }.ifBlank { item.body.lineSequence().firstOrNull().orEmpty() }
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (speakable) SpeakButton(vm, item.headword)
    }
}
