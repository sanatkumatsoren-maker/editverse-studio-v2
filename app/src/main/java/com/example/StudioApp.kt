package com.example

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ProjectEntity
import com.example.data.StudioType
import com.example.ui.StudioViewModel
import com.example.ui.components.SettingsModalDialog
import com.example.ui.editors.AudioEditorScreen
import com.example.ui.editors.CanvasEditorScreen
import com.example.ui.editors.MotionEditorScreen
import com.example.ui.editors.VideoEditorScreen
import com.example.ui.home.ProjectsScreen
import com.example.ui.home.StudioHubScreen
import com.example.ui.home.TemplatesScreen
import com.example.ui.theme.EditVerseTheme
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.VideoCyan
import kotlinx.coroutines.launch

private enum class HubTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    STUDIO("studio", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    TEMPLATES("templates", Icons.Filled.AutoAwesomeMosaic, Icons.Outlined.AutoAwesomeMosaic),
    PROJECTS("projects", Icons.Filled.Folder, Icons.Outlined.Folder),
}

@Composable
fun EditVerseStudioApp(viewModel: StudioViewModel) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(HubTab.STUDIO) }
    var activeProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    EditVerseTheme(
        darkTheme = prefs.isDark,
        languageCode = prefs.languageCode,
    ) {
        val s = LocalStudioStrings.current

        Crossfade(
            targetState = activeProject,
            animationSpec = tween(220),
            label = "studio_route",
        ) { editing ->
            if (editing != null) {
                val studioType = StudioType.fromId(editing.studioTypeId)
                when (studioType) {
                    StudioType.VIDEO -> VideoEditorScreen(
                        project = editing,
                        defaultExportQuality = prefs.exportQuality,
                        onSaveProject = { viewModel.saveProject(it) },
                        onBack = { activeProject = null },
                    )
                    StudioType.MOTION -> MotionEditorScreen(
                        project = editing,
                        defaultExportQuality = prefs.exportQuality,
                        onSaveProject = { viewModel.saveProject(it) },
                        onBack = { activeProject = null },
                    )
                    StudioType.DESIGN -> CanvasEditorScreen(
                        project = editing,
                        showGridSnap = prefs.showGridSnap,
                        defaultExportQuality = prefs.exportQuality,
                        onSaveProject = { viewModel.saveProject(it) },
                        onBack = { activeProject = null },
                    )
                    StudioType.AUDIO -> AudioEditorScreen(
                        project = editing,
                        defaultExportQuality = prefs.exportQuality,
                        onSaveProject = { viewModel.saveProject(it) },
                        onBack = { activeProject = null },
                    )
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    val useRail = maxWidth >= 600.dp

                    val tabLabel: (HubTab) -> String = { tab ->
                        when (tab) {
                            HubTab.STUDIO -> s.navStudio
                            HubTab.TEMPLATES -> s.navTemplates
                            HubTab.PROJECTS -> s.navProjects
                        }
                    }

                    val contentBody: @Composable (Modifier) -> Unit = { mod ->
                        Box(
                            modifier = mod.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxSize(),
                            ) {
                                when (currentTab) {
                                    HubTab.STUDIO -> StudioHubScreen(
                                        projects = projects,
                                        onLaunchStudio = { type ->
                                            scope.launch {
                                                val id = viewModel.createNewProject(type)
                                                activeProject = viewModel.getProject(id)
                                            }
                                        },
                                        onOpenProject = { activeProject = it },
                                        onSeeAllProjects = { currentTab = HubTab.PROJECTS },
                                        onToggleLanguage = { viewModel.toggleLanguage() },
                                        onOpenSettings = { showSettings = true },
                                    )
                                    HubTab.TEMPLATES -> TemplatesScreen(
                                        onUseTemplate = { tpl ->
                                            scope.launch {
                                                val id = viewModel.createFromTemplate(tpl)
                                                activeProject = viewModel.getProject(id)
                                            }
                                        },
                                    )
                                    HubTab.PROJECTS -> ProjectsScreen(
                                        projects = projects,
                                        onOpenProject = { activeProject = it },
                                        onRenameProject = { id, name -> viewModel.renameProject(id, name) },
                                        onDuplicateProject = { id -> viewModel.duplicateProject(id) },
                                        onDeleteProject = { id -> viewModel.deleteProject(id) },
                                    )
                                }
                            }
                        }
                    }

                    if (useRail) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing),
                        ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                HubTab.entries.forEach { tab ->
                                    val sel = currentTab == tab
                                    NavigationRailItem(
                                        selected = sel,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (sel) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel(tab),
                                            )
                                        },
                                        label = { Text(tabLabel(tab)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = VideoCyan,
                                            selectedTextColor = VideoCyan,
                                            indicatorColor = VideoCyan.copy(alpha = 0.16f),
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.route}"),
                                    )
                                }
                            }
                            contentBody(Modifier.weight(1f))
                        }
                    } else {
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ) {
                                    HubTab.entries.forEach { tab ->
                                        val sel = currentTab == tab
                                        NavigationBarItem(
                                            selected = sel,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (sel) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tabLabel(tab),
                                                )
                                            },
                                            label = { Text(tabLabel(tab)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = VideoCyan,
                                                selectedTextColor = VideoCyan,
                                                indicatorColor = VideoCyan.copy(alpha = 0.16f),
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.route}"),
                                        )
                                    }
                                }
                            },
                        ) { innerPadding ->
                            contentBody(Modifier.padding(innerPadding))
                        }
                    }
                }
            }
        }

        if (showSettings) {
            SettingsModalDialog(
                prefs = prefs,
                onLanguageChange = { viewModel.setLanguage(it) },
                onDarkModeChange = { viewModel.setDarkMode(it) },
                onGridSnapChange = { viewModel.setGridSnap(it) },
                onQualityChange = { viewModel.setExportQuality(it) },
                onDismiss = { showSettings = false },
            )
        }
    }
}
