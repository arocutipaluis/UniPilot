package com.unipilot.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.unipilot.app.ui.UniPilotViewModel
import com.unipilot.app.ui.courses.CoursesHpTab
import com.unipilot.app.ui.focus.FocusRaidScreen
import com.unipilot.app.ui.missions.MissionsTab
import com.unipilot.app.ui.onboarding.OnboardingScreen
import com.unipilot.app.ui.permissions.PermissionsGuideScreen
import com.unipilot.app.ui.summary.WeeklySummaryTab
import com.unipilot.app.ui.theme.HudColors

@Composable
fun UniPilotRootApp(
    viewModel: UniPilotViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = HudColors.CyanPrimary)
        }
        return
    }

    val navController = rememberNavController()
    val startDestination = remember(uiState.isLoading) {
        if (uiState.preferences.onboardingCompleted && uiState.preferences.hasSupervisorPin) {
            UniPilotRoute.MainShell.route
        } else {
            UniPilotRoute.Onboarding.route
        }
    }

    Scaffold(
        containerColor = HudColors.Background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { outerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            composable(UniPilotRoute.Onboarding.route) {
                OnboardingScreen(
                    onCompleteOnboarding = { pin, blacklist, leadMinutes, openPermissions ->
                        viewModel.completeOnboarding(
                            supervisorPin = pin,
                            blacklistedPackages = blacklist,
                            wakeUpLeadMinutes = leadMinutes
                        ) {
                            navController.navigate(UniPilotRoute.MainShell.route) {
                                popUpTo(UniPilotRoute.Onboarding.route) { inclusive = true }
                            }
                            if (openPermissions) {
                                navController.navigate(UniPilotRoute.PermissionsGuide.route)
                            }
                        }
                    }
                )
            }

            composable(UniPilotRoute.PermissionsGuide.route) {
                PermissionsGuideScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(UniPilotRoute.MainShell.route) {
                MainHudShell(
                    viewModel = viewModel,
                    onOpenPermissions = {
                        navController.navigate(UniPilotRoute.PermissionsGuide.route)
                    }
                )
            }
        }
    }
}

@Composable
private fun MainHudShell(
    viewModel: UniPilotViewModel,
    onOpenPermissions: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableStateOf<UniPilotRoute.MainTab>(UniPilotRoute.MainTab.FocusRaid) }

    Scaffold(
        containerColor = HudColors.Background,
        bottomBar = {
            NavigationBar(
                containerColor = HudColors.Surface
            ) {
                UniPilotRoute.MainTab.all.forEach { tab ->
                    val icon = when (tab) {
                        UniPilotRoute.MainTab.FocusRaid -> Icons.Default.Shield
                        UniPilotRoute.MainTab.CoursesHp -> Icons.Default.Favorite
                        UniPilotRoute.MainTab.Missions -> Icons.AutoMirrored.Filled.Assignment
                        UniPilotRoute.MainTab.WeeklySummary -> Icons.Default.Assessment
                    }
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = HudColors.CyanPrimary,
                            selectedTextColor = HudColors.CyanPrimary,
                            indicatorColor = HudColors.CyanMuted,
                            unselectedIconColor = HudColors.TextSecondary,
                            unselectedTextColor = HudColors.TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                UniPilotRoute.MainTab.FocusRaid -> FocusRaidScreen(
                    state = uiState,
                    onOpenPermissions = onOpenPermissions,
                    onTestMorningAlarm = viewModel::scheduleDemoMorningAlarm,
                    onMarkInboxViewed = viewModel::markPostClassInboxViewed
                )

                UniPilotRoute.MainTab.CoursesHp -> CoursesHpTab(
                    state = uiState,
                    onRecordAttendance = viewModel::recordManualAttendance,
                    onAdjustAbsences = viewModel::adjustAbsences
                )

                UniPilotRoute.MainTab.Missions -> MissionsTab(
                    state = uiState,
                    onCreateMission = viewModel::createMission,
                    onUpdateMissionStatus = viewModel::updateMissionStatus,
                    onDeleteMission = viewModel::deleteMission
                )

                UniPilotRoute.MainTab.WeeklySummary -> WeeklySummaryTab(
                    state = uiState,
                    onToggleMorningAlarm = viewModel::toggleMorningAlarm,
                    onUpdateLeadMinutes = viewModel::updateWakeUpLeadMinutes,
                    onToggleBlacklistedPackage = viewModel::toggleBlacklistedPackage,
                    onReimportDemoSchedule = viewModel::reimportDemoSchedule,
                    onOpenPermissions = onOpenPermissions,
                    onChangeSupervisorPin = viewModel::changeSupervisorPin
                )
            }
        }
    }
}
