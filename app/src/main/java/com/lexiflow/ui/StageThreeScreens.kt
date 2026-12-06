package com.lexiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Quizzes and Progress are Stage 3. These screens are honest "not built yet" pages:
 * they show no sample data and no buttons that pretend to work.
 */
@Composable
fun QuizzesScreen(onOpenReview: () -> Unit) = NotBuiltYet(
    title = "Quizzes are not available yet",
    body = "Quizzes are planned for Stage 3 and have not been built. In the meantime, Smart Review is fully working.",
    actionLabel = "Go to Smart Review", onAction = onOpenReview)

@Composable
fun ProgressScreen(onOpenHome: () -> Unit) = NotBuiltYet(
    title = "Progress is not available yet",
    body = "Progress tracking is planned for Stage 3 and has not been built. Your review history is already being saved permanently, so it will appear here when this section is built. Today's counts are on the Home screen.",
    actionLabel = "Go to Home", onAction = onOpenHome)

@Composable
private fun NotBuiltYet(title: String, body: String, actionLabel: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onAction) { Text(actionLabel) }
    }
}
