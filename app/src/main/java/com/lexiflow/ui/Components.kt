package com.lexiflow.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexiflow.MainViewModel
import com.lexiflow.data.ItemType
import com.lexiflow.tts.TtsState
import org.json.JSONArray
import java.text.DateFormat
import java.util.Date

fun typeLabel(type: String): String = when (type) {
    ItemType.VOCAB -> "Vocabulary"
    ItemType.PHRASE -> "Phrases"
    ItemType.GRAMMAR -> "Grammar"
    ItemType.TOPIC_NOTE -> "Topic notes"
    ItemType.QA -> "Questions and answers"
    ItemType.EXERCISE -> "Exercises"
    ItemType.SPEAKING -> "Speaking prompts"
    else -> "Uncategorized"
}

fun typeLabelSingular(type: String): String = when (type) {
    ItemType.VOCAB -> "Word"
    ItemType.PHRASE -> "Phrase"
    ItemType.GRAMMAR -> "Grammar"
    ItemType.TOPIC_NOTE -> "Topic note"
    ItemType.QA -> "Question"
    ItemType.EXERCISE -> "Exercise"
    ItemType.SPEAKING -> "Speaking prompt"
    else -> "Note"
}

val TYPE_ORDER = listOf(ItemType.VOCAB, ItemType.PHRASE, ItemType.GRAMMAR, ItemType.TOPIC_NOTE,
    ItemType.QA, ItemType.EXERCISE, ItemType.SPEAKING, ItemType.UNCATEGORIZED)

/** Items store lists as JSON arrays in text columns. */
fun jsonList(s: String): List<String> = try {
    val a = JSONArray(s)
    (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
} catch (e: Exception) { emptyList() }

fun statusLabel(status: String?): String = when (status) {
    "LEARNED" -> "Learned"
    "LEARNING" -> "Learning"
    "NEW" -> "New"
    else -> "Not scheduled"
}

fun formatDate(ms: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))
fun formatDateTime(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

@Composable
fun Tag(text: String, modifier: Modifier = Modifier,
        container: Color = MaterialTheme.colorScheme.secondaryContainer,
        content: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.small, color = container) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall, color = content)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 16.dp, bottom = 6.dp),
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (onClick != null) {
        ElevatedCard(onClick = onClick, modifier = modifier) { inner() }
    } else {
        ElevatedCard(modifier = modifier) { inner() }
    }
}

/** Speaker button. Disabled (not hidden) until an offline American English voice is ready. */
@Composable
fun SpeakButton(vm: MainViewModel, text: String, modifier: Modifier = Modifier, slow: Boolean = false) {
    val state by vm.speaker.state.collectAsStateWithLifecycle()
    IconButton(onClick = { vm.speaker.speak(text, slow) }, enabled = state == TtsState.Ready && text.isNotBlank(), modifier = modifier) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = if (slow) "Listen slowly" else "Listen")
    }
}

/** Explains missing offline speech data and how to fix it. Shown only when speech is unavailable. */
@Composable
fun TtsBanner(vm: MainViewModel, modifier: Modifier = Modifier) {
    val state by vm.speaker.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val message = when (state) {
        TtsState.MissingVoice ->
            "No offline American English voice is installed. Open your phone's text-to-speech settings, download the English (United States) voice, then tap Check again."
        TtsState.Unavailable ->
            "No text-to-speech engine is available on this device. Install or enable one in your phone's settings, then tap Check again."
        else -> return
    }
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(12.dp)) {
            Text("Pronunciation is turned off", style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    try {
                        context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                    } catch (e: Exception) {
                        try { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (e2: Exception) { /* no settings app */ }
                    }
                }) { Text("Open voice settings") }
                Button(onClick = { vm.speaker.restart() }) { Text("Check again") }
            }
        }
    }
}
