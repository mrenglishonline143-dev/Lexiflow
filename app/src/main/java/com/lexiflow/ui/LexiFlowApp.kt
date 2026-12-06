package com.lexiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lexiflow.MainViewModel
import com.lexiflow.data.ItemType
import kotlinx.coroutines.launch

/**
 * The seven MAIN sections, in order. Must match Routes.MAIN.
 * Settings (and Import / Backup inside it) are intentionally not part of this list.
 */
enum class Section(val route: String, val label: String, val icon: ImageVector) {
    HOME(Routes.HOME, "Home", Icons.Filled.Home),
    MY_LESSONS(Routes.LESSONS, "My Lessons", Icons.AutoMirrored.Filled.MenuBook),
    VOCABULARY(Routes.VOCABULARY, "Vocabulary", Icons.Filled.Translate),
    PHRASES(Routes.PHRASES, "Phrases", Icons.Filled.ChatBubble),
    SMART_REVIEW(Routes.REVIEW, "Smart Review", Icons.Filled.Style),
    QUIZZES(Routes.QUIZZES, "Quizzes", Icons.Filled.Quiz),
    PROGRESS(Routes.PROGRESS, "Progress", Icons.AutoMirrored.Filled.TrendingUp)
}

private val SETTINGS_ROUTES = setOf(Routes.SETTINGS, Routes.IMPORT, Routes.BACKUP)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LexiFlowApp(vm: MainViewModel) {
    val nav = rememberNavController()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val section = Section.entries.firstOrNull { it.route == route }

    /** Main sections replace each other; every other screen (Settings, Import, Backup) stacks, so Back returns. */
    fun go(r: String) {
        if (r in Routes.MAIN) {
            nav.navigate(r) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            nav.navigate(r) { launchSingleTop = true }
        }
    }

    val title = section?.label ?: when (route) {
        Routes.SETTINGS -> "Settings"
        Routes.IMPORT -> "Import lessons"
        Routes.BACKUP -> "Backup and restore"
        Routes.LESSON -> "Lesson"
        Routes.ITEM -> "Details"
        else -> "LexiFlow"
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = section != null,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.padding(horizontal = 28.dp, vertical = 20.dp)) {
                    Text("LexiFlow", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Learn. Remember. Improve.", style = MaterialTheme.typography.bodySmall)
                }
                Section.entries.forEach { sec ->
                    NavigationDrawerItem(
                        label = { Text(sec.label) },
                        icon = { Icon(sec.icon, contentDescription = null) },
                        selected = sec == section,
                        onClick = { scope.launch { drawer.close() }; go(sec.route) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
                // Settings is separate from the seven main sections.
                NavigationDrawerItem(
                    label = { Text("Settings") },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    selected = route in SETTINGS_ROUTES,
                    onClick = { scope.launch { drawer.close() }; go(Routes.SETTINGS) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        if (section != null) {
                            IconButton(onClick = { scope.launch { drawer.open() } }) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open menu")
                            }
                        } else {
                            IconButton(onClick = { nav.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        if (section != null) {
                            IconButton(onClick = { go(Routes.SETTINGS) }) {
                                Icon(Icons.Filled.Settings, contentDescription = "Settings")
                            }
                        }
                    }
                )
            }
        ) { padding ->
            NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding)) {
                composable(Routes.HOME) { HomeScreen(vm) { go(it) } }
                composable(Routes.LESSONS) {
                    LessonsScreen(vm, onOpenLesson = { nav.navigate(Routes.lesson(it)) }, onImport = { go(Routes.IMPORT) })
                }
                composable(Routes.VOCABULARY) {
                    WordListScreen(vm, ItemType.VOCAB, "words", onOpenItem = { nav.navigate(Routes.item(it)) }, onImport = { go(Routes.IMPORT) })
                }
                composable(Routes.PHRASES) {
                    WordListScreen(vm, ItemType.PHRASE, "phrases", onOpenItem = { nav.navigate(Routes.item(it)) }, onImport = { go(Routes.IMPORT) })
                }
                composable(Routes.REVIEW) { ReviewScreen(vm, onImport = { go(Routes.IMPORT) }) }
                composable(Routes.QUIZZES) { QuizzesScreen(onOpenReview = { go(Routes.REVIEW) }) }
                composable(Routes.PROGRESS) { ProgressScreen(onOpenHome = { go(Routes.HOME) }) }
                composable(Routes.SETTINGS) {
                    SettingsScreen(vm, onImport = { go(Routes.IMPORT) }, onBackup = { go(Routes.BACKUP) })
                }
                composable(Routes.IMPORT) { ImportScreen(vm, onViewLessons = { go(Routes.LESSONS) }) }
                composable(Routes.BACKUP) { BackupScreen(vm) }
                composable(Routes.LESSON, arguments = listOf(navArgument("id") { type = NavType.StringType })) { be ->
                    LessonDetailScreen(vm, Routes.dec(be.arguments?.getString("id").orEmpty()),
                        onOpenItem = { nav.navigate(Routes.item(it)) })
                }
                composable(Routes.ITEM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { be ->
                    ItemDetailScreen(vm, Routes.dec(be.arguments?.getString("id").orEmpty()),
                        onOpenLesson = { nav.navigate(Routes.lesson(it)) })
                }
            }
        }
    }
}
