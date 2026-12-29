package com.homefit.app.domain

import kotlinx.coroutines.flow.Flow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class PlanPrefs(
    val muscles: Set<String> = emptySet(),
    val days: Set<Int> = setOf(1, 3, 5), // 1 — понедельник
    val minute: Int = 18 * 60,
    val durationMin: Int = 0, // 0 — подобрать по цели
    val exerciseCount: Int = 5,
)

data class AppSettings(
    val plan: PlanPrefs = PlanPrefs(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val disclaimerAccepted: Boolean = false,
    val imperialUnits: Boolean = false,
    val remindersOn: Boolean = false,
    val reminderMinute: Int = 18 * 60,
    val progressionOn: Boolean = true,
    val noProgression: Set<String> = emptySet(),
)

/** Интерфейс позволяет позже добавить облачную синхронизацию без правок UI. */
interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun acceptDisclaimer()
    suspend fun savePlan(plan: PlanPrefs)
    suspend fun setImperialUnits(value: Boolean)
    suspend fun setReminder(on: Boolean, minute: Int)
    suspend fun setProgression(on: Boolean)
    suspend fun disableProgression(exerciseId: String)
}
