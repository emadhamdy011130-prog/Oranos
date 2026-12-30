package com.oranos.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.oranos.app.AppContainer
import com.oranos.app.R
import com.oranos.app.ui.assistant.AssistantScreen
import com.oranos.app.ui.dashboard.DashboardScreen
import com.oranos.app.ui.files.FilesScreen
import com.oranos.app.ui.finance.FinanceScreen
import com.oranos.app.ui.habits.HabitsScreen
import com.oranos.app.ui.memory.MemoryScreen
import com.oranos.app.ui.models.ModelsScreen
import com.oranos.app.ui.notes.NoteEditorScreen
import com.oranos.app.ui.notes.NotesScreen
import com.oranos.app.ui.projects.ProjectDetailScreen
import com.oranos.app.ui.projects.ProjectsScreen
import com.oranos.app.ui.reports.ReportsScreen
import com.oranos.app.ui.settings.SettingsScreen
import com.oranos.app.ui.tasks.TasksScreen

object Routes {
    const val HOME = "home"
    const val TASKS = "tasks"
    const val ASSISTANT = "assistant"
    const val SPACES = "spaces"
    const val SETTINGS = "settings"
    const val NOTES = "notes"
    const val MEMORY = "memory"
    const val HABITS = "habits"
    const val FINANCE = "finance"
    const val FILES = "files"
    const val REPORTS = "reports"
    const val MODELS = "models"
    const val NOTE_EDITOR = "note/{noteId}"
    const val PROJECT_DETAIL = "project/{projectId}"

    fun noteEditor(noteId: Long = 0): String = "note/$noteId"
    fun projectDetail(projectId: Long): String = "project/$projectId"
}

private data class BottomItem(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector
)

private val bottomItems = listOf(
    BottomItem(Routes.HOME, R.string.nav_home, Icons.Rounded.Home),
    BottomItem(Routes.TASKS, R.string.nav_tasks, Icons.Rounded.TaskAlt),
    BottomItem(Routes.ASSISTANT, R.string.nav_assistant, Icons.Rounded.AutoAwesome),
    BottomItem(Routes.SPACES, R.string.nav_spaces, Icons.Rounded.FolderOpen),
    BottomItem(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings)
)

@Composable
fun AppRoot(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = bottomItems.any { it.route == currentRoute }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    bottomItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = stringResource(item.label)) },
                            label = { Text(stringResource(item.label)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                DashboardScreen(
                    container = container,
                    onOpenTasks = { navController.navigate(Routes.TASKS) },
                    onOpenAssistant = { navController.navigate(Routes.ASSISTANT) },
                    onOpenNotes = { navController.navigate(Routes.NOTES) },
                    onOpenMemory = { navController.navigate(Routes.MEMORY) },
                    onOpenProjects = { navController.navigate(Routes.SPACES) },
                    onNewTask = { navController.navigate(Routes.TASKS) },
                    onNewNote = { navController.navigate(Routes.noteEditor(0)) },
                    onOpenProject = { id -> navController.navigate(Routes.projectDetail(id)) },
                    onOpenHabits = { navController.navigate(Routes.HABITS) },
                    onOpenFinance = { navController.navigate(Routes.FINANCE) },
                    onOpenFiles = { navController.navigate(Routes.FILES) },
                    onOpenReports = { navController.navigate(Routes.REPORTS) }
                )
            }
            composable(Routes.TASKS) {
                TasksScreen(container = container)
            }
            composable(Routes.ASSISTANT) {
                AssistantScreen(
                    container = container,
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
            composable(Routes.SPACES) {
                ProjectsScreen(
                    container = container,
                    onOpenProject = { id -> navController.navigate(Routes.projectDetail(id)) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    container = container,
                    onOpenMemory = { navController.navigate(Routes.MEMORY) },
                    onOpenNotes = { navController.navigate(Routes.NOTES) },
                    onOpenHabits = { navController.navigate(Routes.HABITS) },
                    onOpenFinance = { navController.navigate(Routes.FINANCE) },
                    onOpenFiles = { navController.navigate(Routes.FILES) },
                    onOpenReports = { navController.navigate(Routes.REPORTS) },
                    onOpenModels = { navController.navigate(Routes.MODELS) }
                )
            }
            composable(Routes.MODELS) {
                ModelsScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.NOTES) {
                NotesScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenNote = { id -> navController.navigate(Routes.noteEditor(id)) }
                )
            }
            composable(
                route = Routes.NOTE_EDITOR,
                arguments = listOf(navArgument("noteId") { type = NavType.LongType })
            ) { entry ->
                val noteId = entry.arguments?.getLong("noteId") ?: 0L
                NoteEditorScreen(
                    container = container,
                    noteId = noteId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.MEMORY) {
                MemoryScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.HABITS) {
                HabitsScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.FINANCE) {
                FinanceScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.FILES) {
                FilesScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.REPORTS) {
                ReportsScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.PROJECT_DETAIL,
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val projectId = entry.arguments?.getLong("projectId") ?: 0L
                ProjectDetailScreen(
                    container = container,
                    projectId = projectId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
