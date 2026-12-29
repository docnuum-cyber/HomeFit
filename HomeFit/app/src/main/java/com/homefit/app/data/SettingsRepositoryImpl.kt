package com.homefit.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.homefit.app.domain.AppSettings
import com.homefit.app.domain.PlanPrefs
import com.homefit.app.domain.SettingsRepository
import com.homefit.app.domain.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {
    private val themeKey = stringPreferencesKey("theme")
    private val disclaimerKey = booleanPreferencesKey("disclaimer_accepted")
    private val imperialKey = booleanPreferencesKey("imperial")
    private val remindersKey = booleanPreferencesKey("reminders")
    private val minuteKey = intPreferencesKey("reminder_minute")
    private val progressionKey = booleanPreferencesKey("progression")
    private val musclesKey = stringSetPreferencesKey("plan_muscles")
    private val daysKey = stringSetPreferencesKey("plan_days")
    private val planMinuteKey = intPreferencesKey("plan_minute")
    private val durationKey = intPreferencesKey("plan_duration")
    private val countKey = intPreferencesKey("plan_count")
    private val noProgressionKey = stringSetPreferencesKey("no_progression")

    override val settings = context.dataStore.data
        // Ошибка чтения файла не должна ронять приложение
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            AppSettings(
                plan = PlanPrefs(
                    muscles = prefs[musclesKey] ?: emptySet(),
                    days = prefs[daysKey]?.map { it.toInt() }?.toSet() ?: setOf(1, 3, 5),
                    minute = prefs[planMinuteKey] ?: (18 * 60),
                    durationMin = prefs[durationKey] ?: 0,
                    exerciseCount = prefs[countKey] ?: 5,
                ),
                themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[themeKey] }
                    ?: ThemeMode.SYSTEM,
                disclaimerAccepted = prefs[disclaimerKey] ?: false,
                imperialUnits = prefs[imperialKey] ?: false,
                remindersOn = prefs[remindersKey] ?: false,
                reminderMinute = prefs[minuteKey] ?: (18 * 60),
                progressionOn = prefs[progressionKey] ?: true,
                noProgression = prefs[noProgressionKey] ?: emptySet(),
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    override suspend fun acceptDisclaimer() {
        context.dataStore.edit { it[disclaimerKey] = true }
    }

    override suspend fun setImperialUnits(value: Boolean) {
        context.dataStore.edit { it[imperialKey] = value }
    }

    override suspend fun setReminder(on: Boolean, minute: Int) {
        context.dataStore.edit { it[remindersKey] = on; it[minuteKey] = minute }
    }

    override suspend fun setProgression(on: Boolean) {
        context.dataStore.edit { it[progressionKey] = on }
    }

    override suspend fun savePlan(plan: PlanPrefs) {
        context.dataStore.edit {
            it[musclesKey] = plan.muscles
            it[daysKey] = plan.days.map(Int::toString).toSet()
            it[planMinuteKey] = plan.minute
            it[durationKey] = plan.durationMin
            it[countKey] = plan.exerciseCount
        }
    }

    override suspend fun disableProgression(exerciseId: String) {
        context.dataStore.edit { it[noProgressionKey] = it[noProgressionKey].orEmpty() + exerciseId }
    }
}
