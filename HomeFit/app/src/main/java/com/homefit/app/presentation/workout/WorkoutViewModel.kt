@file:OptIn(ExperimentalCoroutinesApi::class)

package com.homefit.app.presentation.workout

import android.os.SystemClock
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

data class ActiveWorkout(val session: WorkoutSession, val sets: List<SetLog>, val entries: List<ExerciseEntry>)

@HiltViewModel
class WorkoutViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val users: UserRepository,
    private val catalog: CatalogRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private fun <T> Flow<T>.state(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    // База — единственный источник правды: тренировка переживает закрытие приложения
    val active = workouts.activeSession().flatMapLatest { s ->
        if (s == null) flowOf(null)
        else combine(workouts.sets(s.id), workouts.entries(s.templateId ?: 0)) { sets, entries ->
            ActiveWorkout(s, sets, entries)
        }
    }.state(null)
    val today = workouts.templates(LocalDate.now(), LocalDate.now()).map { list ->
        list.firstOrNull { it.status == WorkoutStatus.PLANNED || it.status == WorkoutStatus.MOVED }
    }.state(null)
    val exercises = catalog.exercises.state(emptyList())

    /** Момент окончания таймера по часам с момента загрузки, 0 — таймер выключен. */
    val timerEnd = MutableStateFlow(0L)
    private var busy = false

    fun startTimer(seconds: Int) {
        timerEnd.value = if (seconds > 0) SystemClock.elapsedRealtime() + seconds * 1000L else 0
    }

    fun start(template: WorkoutTemplate) = viewModelScope.launch {
        if (busy) return@launch
        busy = true
        try {
            if (workouts.activeSession().first() != null) return@launch
            val entries = workouts.entries(template.id).first()
            val id = workouts.saveSession(
                WorkoutSession(date = LocalDate.now(), startedAt = System.currentTimeMillis(), templateId = template.id),
            )
            entries.forEach { e ->
                val weight = workouts.lastWeight(e.exerciseId)
                // Достигнутые повторы переносятся, если прошлый раз закрыт полностью
                val last = Progression.sessions(workouts.history(e.exerciseId)).firstOrNull()
                val planned = e.reps ?: e.durationSec ?: 0
                val target = if (last != null && last.all { it.done }) maxOf(planned, last.minOf { it.reps }) else planned
                repeat(e.sets) { i ->
                    workouts.saveSet(SetLog(sessionId = id, exerciseId = e.exerciseId, exercisePosition = e.position,
                        setIndex = i, reps = target, weightKg = weight))
                }
            }
        } finally {
            busy = false
        }
    }

    /** Нужно ли предложить повышение нагрузки для упражнения. */
    suspend fun ready(exerciseId: String, planned: Int): Boolean {
        val prefs = settings.settings.first()
        return prefs.progressionOn && exerciseId !in prefs.noProgression &&
            Progression.ready(Progression.sessions(workouts.history(exerciseId)), planned)
    }

    fun disable(exerciseId: String) = viewModelScope.launch { settings.disableProgression(exerciseId) }

    fun increase(sets: List<SetLog>, weighted: Boolean, timed: Boolean): Map<Long, SetLog> {
        val updated = sets.map {
            val heavy = it.exerciseId.startsWith("bb_") && listOf("squat", "deadlift", "hip", "rdl").any(it.exerciseId::contains)
            val kg = it.weightKg
            if (weighted && kg != null) it.copy(weightKg = kg + if (heavy) 5.0 else 2.5)
            else it.copy(reps = it.reps + if (timed) 5 else 2)
        }
        viewModelScope.launch { updated.forEach { workouts.saveSet(it) } }
        return updated.associateBy { it.id }
    }

    fun save(set: SetLog) = viewModelScope.launch { workouts.saveSet(set) }

    suspend fun alternatives(exerciseId: String, used: Set<String>): List<Exercise> {
        val profile = users.profile().first() ?: return emptyList()
        val owned = catalog.equipment.first().filter { it.isOwned }.map { it.id }.toSet()
        val all = catalog.exercises.first()
        val old = all.firstOrNull { it.id == exerciseId } ?: return emptyList()
        return all.filter { e ->
            e.id !in used && e.suits(profile, owned) && e.isTimed == old.isTimed &&
                e.primaryMuscles.any { it in old.primaryMuscles }
        }.take(8)
    }

    fun replace(sets: List<SetLog>, exercise: Exercise) = viewModelScope.launch {
        val weight = workouts.lastWeight(exercise.id)
        sets.forEach { workouts.saveSet(it.copy(exerciseId = exercise.id, weightKg = weight)) }
    }

    fun finish(a: ActiveWorkout) = viewModelScope.launch {
        startTimer(0)
        // Пустую тренировку не сохраняем в историю
        if (a.sets.none { it.done }) return@launch workouts.deleteSession(a.session)
        val now = System.currentTimeMillis()
        workouts.saveSession(a.session.copy(finishedAt = now,
            durationMin = ((now - a.session.startedAt) / 60_000).toInt()))
        workouts.templates(LocalDate.ofEpochDay(0), a.session.date.plusYears(1)).first()
            .firstOrNull { it.id == a.session.templateId }
            ?.let { workouts.updateTemplate(it.copy(status = WorkoutStatus.DONE)) }
    }
}
