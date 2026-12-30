package com.unipilot.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.uniPilotDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "unipilot_preferences"
)

data class DistractionAppOption(
    val packageName: String,
    val displayName: String,
    val defaultBlocked: Boolean = true
)

data class UserPreferencesSnapshot(
    val onboardingCompleted: Boolean = false,
    val hasSupervisorPin: Boolean = false,
    val supervisorPinHash: String = "",
    val wakeUpLeadMinutes: Int = DEFAULT_WAKE_UP_LEAD_MINUTES,
    val blacklistedPackages: Set<String> = DEFAULT_BLACKLISTED_PACKAGES,
    val morningAlarmEnabled: Boolean = true,
    val lastMorningCheckInDate: String? = null,
    val activeFocusSessionId: Long? = null,
    val currentTerm: String = "2027-Verano"
) {
    companion object {
        const val DEFAULT_WAKE_UP_LEAD_MINUTES = 75

        val DEFAULT_DISTRACTION_CATALOG: List<DistractionAppOption> = listOf(
            DistractionAppOption("com.discord", "Discord"),
            DistractionAppOption("com.google.android.youtube", "YouTube"),
            DistractionAppOption("com.instagram.android", "Instagram"),
            DistractionAppOption("com.zhiliaoapp.musically", "TikTok"),
            DistractionAppOption("com.ss.android.ugc.trill", "TikTok (Global)"),
            DistractionAppOption("tv.twitch.android.app", "Twitch")
        )

        val DEFAULT_BLACKLISTED_PACKAGES: Set<String> =
            DEFAULT_DISTRACTION_CATALOG.map { it.packageName }.toSet()
    }
}

class UserPreferencesRepository(context: Context) {

    private val dataStore: DataStore<Preferences> = context.applicationContext.uniPilotDataStore

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SUPERVISOR_PIN_HASH = stringPreferencesKey("supervisor_pin_hash")
        val WAKE_UP_LEAD_MINUTES = intPreferencesKey("wake_up_lead_minutes")
        val BLACKLISTED_PACKAGES = stringSetPreferencesKey("blacklisted_packages")
        val MORNING_ALARM_ENABLED = booleanPreferencesKey("morning_alarm_enabled")
        val LAST_MORNING_CHECKIN_DATE = stringPreferencesKey("last_morning_checkin_date")
        val ACTIVE_FOCUS_SESSION_ID = longPreferencesKey("active_focus_session_id")
        val CURRENT_TERM = stringPreferencesKey("current_term")
    }

    val preferencesFlow: Flow<UserPreferencesSnapshot> = dataStore.data.map { prefs ->
        val pinHash = prefs[Keys.SUPERVISOR_PIN_HASH].orEmpty()
        UserPreferencesSnapshot(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            hasSupervisorPin = pinHash.isNotBlank(),
            supervisorPinHash = pinHash,
            wakeUpLeadMinutes = prefs[Keys.WAKE_UP_LEAD_MINUTES]
                ?: UserPreferencesSnapshot.DEFAULT_WAKE_UP_LEAD_MINUTES,
            blacklistedPackages = prefs[Keys.BLACKLISTED_PACKAGES]
                ?: UserPreferencesSnapshot.DEFAULT_BLACKLISTED_PACKAGES,
            morningAlarmEnabled = prefs[Keys.MORNING_ALARM_ENABLED] ?: true,
            lastMorningCheckInDate = prefs[Keys.LAST_MORNING_CHECKIN_DATE],
            activeFocusSessionId = prefs[Keys.ACTIVE_FOCUS_SESSION_ID]?.takeIf { it > 0L },
            currentTerm = prefs[Keys.CURRENT_TERM] ?: "2027-Verano"
        )
    }

    suspend fun getSnapshot(): UserPreferencesSnapshot = preferencesFlow.first()

    suspend fun saveSupervisorPin(rawPin: String): String {
        val saltedHash = PinHasher.hashPin(rawPin)
        dataStore.edit { prefs ->
            prefs[Keys.SUPERVISOR_PIN_HASH] = saltedHash
        }
        return saltedHash
    }

    suspend fun verifySupervisorPin(rawPin: String): Boolean {
        val storedHash = getSnapshot().supervisorPinHash
        return PinHasher.verifyPin(rawPin, storedHash)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setWakeUpLeadMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(15, 180)
        dataStore.edit { prefs ->
            prefs[Keys.WAKE_UP_LEAD_MINUTES] = clamped
        }
    }

    suspend fun setBlacklistedPackages(packages: Set<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.BLACKLISTED_PACKAGES] = packages
        }
    }

    suspend fun toggleBlacklistedPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.BLACKLISTED_PACKAGES]
                ?: UserPreferencesSnapshot.DEFAULT_BLACKLISTED_PACKAGES
            prefs[Keys.BLACKLISTED_PACKAGES] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    suspend fun setMorningAlarmEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MORNING_ALARM_ENABLED] = enabled
        }
    }

    suspend fun setLastMorningCheckInDate(isoDate: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_MORNING_CHECKIN_DATE] = isoDate
        }
    }

    suspend fun setActiveFocusSessionId(sessionId: Long?) {
        dataStore.edit { prefs ->
            if (sessionId == null || sessionId <= 0L) {
                prefs.remove(Keys.ACTIVE_FOCUS_SESSION_ID)
            } else {
                prefs[Keys.ACTIVE_FOCUS_SESSION_ID] = sessionId
            }
        }
    }

    suspend fun setCurrentTerm(term: String) {
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_TERM] = term
        }
    }
}
