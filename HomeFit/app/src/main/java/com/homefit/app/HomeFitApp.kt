package com.homefit.app

import android.app.Application
import androidx.glance.appwidget.updateAll
import com.homefit.app.domain.SettingsRepository
import com.homefit.app.domain.WorkoutRepository
import com.homefit.app.notifications.Reminder
import com.homefit.app.widget.HomeFitWidget
import java.time.LocalDate
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.homefit.app.data.seed.DatabaseSeeder
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class HomeFitApp : Application() {
    @Inject lateinit var seeder: DatabaseSeeder

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var workouts: WorkoutRepository

    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob())
        scope.launch { seeder.seed() }
        scope.launch {
            settings.settings.map { Triple(it.remindersOn, it.reminderMinute, it.plan.days) }
                .distinctUntilChanged().collect { Reminder.schedule(this@HomeFitApp, it.first, it.second, it.third) }
        }
        scope.launch {
            val today = LocalDate.now()
            combine(workouts.templates(today.minusDays(60), today.plusDays(14)), workouts.sessions()) { a, b -> a to b }
                .collect { HomeFitWidget().updateAll(this@HomeFitApp) }
        }
    }
}
