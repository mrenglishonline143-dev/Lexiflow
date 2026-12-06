package com.lexiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.MainViewModel
import com.lexiflow.data.ItemType
import com.lexiflow.data.Status
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun HomeScreen(vm: MainViewModel, onNavigate: (String) -> Unit) {
    val db = vm.db
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(30_000); value = System.currentTimeMillis() }
    }
    val startOfDay = remember(now / 3_600_000L) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val due by remember(now) { db.reviewDao().observeDueCount(now) }.collectAsStateWithLifecycle(0)
    val newCount by remember { db.reviewDao().observeCountByStatus(Status.NEW) }.collectAsStateWithLifecycle(0)
    val learning by remember { db.reviewDao().observeCountByStatus(Status.LEARNING) }.collectAsStateWithLifecycle(0)
    val learned by remember { db.reviewDao().observeCountByStatus(Status.LEARNED) }.collectAsStateWithLifecycle(0)
    val reviewedToday by remember(startOfDay) { db.reviewDao().observeReviewsSince(startOfDay) }.collectAsStateWithLifecycle(0)
    val lessons by remember { db.lessonDao().observeCount() }.collectAsStateWithLifecycle(0)
    val words by remember { db.itemDao().observeCountByType(ItemType.VOCAB) }.collectAsStateWithLifecycle(0)
    val phrases by remember { db.itemDao().observeCountByType(ItemType.PHRASE) }.collectAsStateWithLifecycle(0)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Learn. Remember. Improve.", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))

        if (lessons == 0) {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Welcome to LexiFlow", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("Your library is empty. Import your first lesson to start studying. Everything stays on this phone.",
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { onNavigate(Routes.IMPORT) }) { Text("Import a lesson") }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { onNavigate(Routes.BACKUP) }) { Text("Restore from a backup") }
                }
            }
        } else {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Today", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("$due due for review  |  $newCount new  |  $reviewedToday reviewed today",
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { onNavigate(Routes.REVIEW) }, enabled = due > 0 || newCount > 0) {
                        Text(if (due > 0) "Start review" else if (newCount > 0) "Learn new items" else "Nothing to review")
                    }
                }
            }
        }

        SectionTitle("Your library")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Lessons", lessons.toString(), Modifier.weight(1f)) { onNavigate(Routes.LESSONS) }
            StatCard("Words", words.toString(), Modifier.weight(1f)) { onNavigate(Routes.VOCABULARY) }
            StatCard("Phrases", phrases.toString(), Modifier.weight(1f)) { onNavigate(Routes.PHRASES) }
        }
        SectionTitle("Study status")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("New", newCount.toString(), Modifier.weight(1f))
            StatCard("Learning", learning.toString(), Modifier.weight(1f))
            StatCard("Learned", learned.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text("An item becomes Learned when its review interval reaches 21 days. Opening an item never changes its status; only your review ratings do.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
