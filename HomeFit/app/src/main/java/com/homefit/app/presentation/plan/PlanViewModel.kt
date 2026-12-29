@file:OptIn(ExperimentalCoroutinesApi::class)

package com.homefit.app.presentation.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homefit.app.domain.*
import com.homefit.app.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@HiltViewModel
class PlanViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val users: UserRepository,
    private val settings: SettingsRepository,
    private val catalog: CatalogRepository,
    private val generator: PlanGenerator,
) : ViewModel() {
    val selected = MutableStateFlow(LocalDate.now())
    val failed = MutableStateFlow(false)
    private var busy = false

    private fun load(from: LocalDate, to: LocalDate): Flow<List<Workout>> =
        workouts.templates(from, to).flatMapLatest { list ->
            if (list.isEmpty()) flowOf(emptyList())
            else combine(list.map { t -> workouts.entries(t.id).map { Workout(t, it) } }) { it.toList() }
        }

    val plan = selected.flatMapLatest { load(it.withDayOfMonth(1).minusDays(7), it.plusMonths(1).withDayOfMonth(7)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val exercises = catalog.exercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun generate(split: SplitChoice) = viewModelScope.launch {
        if (busy) return@launch
        busy = true
        try {
            val profile = users.profile().first() ?: return@launch
            val prefs = settings.settings.first().plan
            val start = LocalDate.now()
            val end = start.plusDays(6)
            // Выполненные, пропущенные и перенесённые тренировки не перезаписываются
            val kept = workouts.templates(start, end).first().filter { it.status != WorkoutStatus.PLANNED }.map { it.date }
            val dates = (0L..6L).map(start::plusDays).filter { it.dayOfWeek.value in prefs.days && it !in kept }
            val recent = load(start.minusDays(14), start.minusDays(1)).first()
                .map { w -> w.entries.filter { it.note.isEmpty() }.map { it.exerciseId }.toSet() }
            val result = generator.generate(
                profile, prefs, catalog.exercises.first(), catalog.muscles.first(),
                catalog.equipment.first().filter { it.isOwned }.map { it.id }.toSet(), dates, recent, split,
            )
            failed.value = result.isEmpty() && dates.isNotEmpty()
            if (!failed.value) {
                workouts.deletePlanned(start, end)
                result.forEach { workouts.createPlan(it.template, it.entries) }
                selected.value = start
            }
        } finally {
            busy = false
        }
    }

    fun update(t: WorkoutTemplate) = viewModelScope.launch { workouts.updateTemplate(t) }
}
