package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppLanguage
import com.example.core.stringsFor
import com.example.data.StudioDomain

private data class TopTab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun ItachiShell(
    vm: ItachiViewModel,
    initialLaunchRoute: String? = null,
    onSignedOut: () -> Unit
) {
    val navController = rememberNavController()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val banner by vm.bannerMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = stringsFor(AppLanguage.fromCode(prefs.languageCode))

    LaunchedEffect(banner) {
        if (!banner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(banner.orEmpty())
            vm.clearBanner()
        }
    }

    LaunchedEffect(initialLaunchRoute) {
        if (!initialLaunchRoute.isNullOrBlank()) {
            navController.navigate(initialLaunchRoute) { launchSingleTop = true }
        }
    }

    val tabs = listOf(
        TopTab(Routes.DASHBOARD, strings.navHome, Icons.Rounded.Dashboard),
        TopTab(Routes.CHAT, strings.navChat, Icons.Rounded.AutoAwesome),
        TopTab(Routes.VISION, strings.navVision, Icons.Rounded.CenterFocusStrong),
        TopTab(Routes.TASKS, strings.navWork, Icons.Rounded.TaskAlt),
        TopTab(Routes.SETTINGS + "_hub", strings.navSystem, Icons.Rounded.Settings)
    )

    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: Routes.DASHBOARD

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isExpanded && currentRoute != Routes.ONBOARDING) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isExpanded && currentRoute != Routes.ONBOARDING) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = if (prefs.onboardingDone) Routes.DASHBOARD else Routes.ONBOARDING
                    ) {
                        composable(Routes.ONBOARDING) {
                            OnboardingScreen(vm) {
                                navController.navigate(Routes.DASHBOARD) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            }
                        }
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(vm, onNavigate = { navController.navigate(it) })
                        }
                        composable(Routes.CHAT) {
                            ChatScreen(
                                vm,
                                onOpenVoice = { navController.navigate(Routes.VOICE) },
                                onOpenAgents = { navController.navigate(Routes.AGENTS) }
                            )
                        }
                        composable(Routes.VOICE) {
                            VoiceScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.VISION) { VisionScreen(vm) }
                        composable(Routes.CONTROL) {
                            ControlScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.AVIE) {
                            AvieScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.MEMORY) {
                            MemoryScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.AGENTS) {
                            AgentsScreen(
                                vm,
                                onBack = { navController.popBackStack() },
                                onOpenChat = { navigateTab(Routes.CHAT) }
                            )
                        }
                        composable(Routes.TASKS) {
                            TasksWorkflowsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.MCP_SKILLS) {
                            McpSkillsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SCHEDULE) {
                            ScheduleScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.RESEARCH) {
                            ResearchScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.CREATOR) {
                            StudioWorkspaceScreen(vm, StudioDomain.CREATOR, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.DEVELOPER) {
                            StudioWorkspaceScreen(vm, StudioDomain.DEVELOPER, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SETTINGS + "_hub") {
                            SystemHubScreen(vm, onNavigate = { navController.navigate(it) })
                        }
                        composable(Routes.PERMISSIONS) {
                            PermissionsSetupScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.NEXUS) {
                            NexusProvidersScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PROVIDER_SETUP) {
                            NexusProvidersScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.CLOUD) {
                            CloudSettingsScreen(vm, onBack = { navController.popBackStack() }, onSignedOut = onSignedOut)
                        }
                        composable(Routes.ROOT_CAPS) {
                            RootCapabilitiesScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.GUARDIAN) {
                            GuardianScreen(
                                vm,
                                onBack = { navController.popBackStack() },
                                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) }
                            )
                        }
                        composable(Routes.USAGE) {
                            UsageResourceScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.HISTORY) {
                            ActivityHistoryScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.ABOUT) {
                            AboutDiagnosticsScreen(vm, onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
