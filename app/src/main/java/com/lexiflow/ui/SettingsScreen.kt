package com.lexiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lexiflow.MainViewModel
import com.lexiflow.tts.TtsState

@Composable
fun SettingsScreen(vm: MainViewModel, onImport: () -> Unit, onBackup: () -> Unit) {
    val tts by vm.speaker.state.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        SectionTitle("Data")
        ElevatedCard(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Import lessons", style = MaterialTheme.typography.titleMedium)
                Text("Add lessons from pasted text or a file. Preview first, then confirm.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        ElevatedCard(onClick = onBackup, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Backup and restore", style = MaterialTheme.typography.titleMedium)
                Text("Export everything to a file, or merge a backup into this phone. Nothing is ever deleted.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        SectionTitle("Pronunciation")
        Text(when (tts) {
            TtsState.Ready -> "Offline American English voice is ready."
            TtsState.Initializing -> "Checking the text-to-speech engine..."
            TtsState.MissingVoice -> "No offline American English voice is installed."
            TtsState.Unavailable -> "No text-to-speech engine is available."
        }, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SpeakButton(vm, "Hello. Welcome to LexiFlow.")
            Text("Play a test sentence", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(12.dp))
            OutlinedButton(onClick = { vm.speaker.restart() }) { Text("Check again") }
        }
        TtsBanner(vm, Modifier.padding(top = 8.dp))

        SectionTitle("About")
        Text("LexiFlow 0.2.1", style = MaterialTheme.typography.bodyMedium)
        Text("Fully offline: the app has no internet permission. All data stays on this phone.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
