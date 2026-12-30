package com.unipilot.app.ui.navigation

sealed class UniPilotRoute(val route: String) {
    data object Onboarding : UniPilotRoute("onboarding")
    data object PermissionsGuide : UniPilotRoute("permissions_guide")
    data object MainShell : UniPilotRoute("main_shell")

    sealed class MainTab(val route: String, val label: String) {
        data object FocusRaid : MainTab("tab_focus_raid", "Modo Clase")
        data object CoursesHp : MainTab("tab_courses_hp", "Cursos HP")
        data object Missions : MainTab("tab_missions", "Misiones")
        data object WeeklySummary : MainTab("tab_weekly_summary", "Resumen")

        companion object {
            val all: List<MainTab> = listOf(FocusRaid, CoursesHp, Missions, WeeklySummary)
        }
    }
}
