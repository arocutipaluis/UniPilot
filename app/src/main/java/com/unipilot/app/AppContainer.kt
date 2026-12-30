package com.unipilot.app

import android.content.Context
import com.unipilot.app.data.importer.ScheduleImporter
import com.unipilot.app.data.local.AppDatabase
import com.unipilot.app.data.preferences.UserPreferencesRepository
import com.unipilot.app.data.repository.UniPilotRepository
import com.unipilot.app.domain.usecase.ScheduleNextAlarmUseCase
import com.unipilot.app.domain.usecase.SortMissionsUseCase
import com.unipilot.app.service.alarm.AssessmentReminderScheduler
import com.unipilot.app.service.alarm.MorningAlarmScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val scheduleImporter: ScheduleImporter by lazy {
        ScheduleImporter(
            context = appContext,
            database = database,
            preferencesRepository = preferences
        )
    }
    val repository: UniPilotRepository by lazy {
        UniPilotRepository(
            database = database,
            preferences = preferences,
            scheduleImporter = scheduleImporter
        )
    }
    val scheduleNextAlarmUseCase: ScheduleNextAlarmUseCase by lazy { ScheduleNextAlarmUseCase() }
    val sortMissionsUseCase: SortMissionsUseCase by lazy { SortMissionsUseCase() }
    val morningAlarmScheduler: MorningAlarmScheduler by lazy {
        MorningAlarmScheduler(
            context = appContext,
            repository = repository,
            scheduleNextAlarmUseCase = scheduleNextAlarmUseCase
        )
    }
    val assessmentReminderScheduler: AssessmentReminderScheduler by lazy {
        AssessmentReminderScheduler(
            context = appContext,
            sortMissionsUseCase = sortMissionsUseCase
        )
    }
}
