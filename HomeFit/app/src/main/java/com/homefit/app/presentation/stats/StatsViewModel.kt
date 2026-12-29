package com.homefit.app.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homefit.app.domain.*
import com.homefit.app.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class Totals(val date: LocalDate, val tonnage: Double, val reps: Int)
data class Stats(
    val days: List<Totals> = emptyList(),
    val trained: Set<LocalDate> = emptySet(),
    val muscles: List<Pair<MuscleGroup, Int>> = emptyList(),
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val users: UserRepository,
    workouts: WorkoutRepository,
    catalog: CatalogRepository,
) : ViewModel() {
    private fun <T> Flow<T>.state(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val stats = combine(workouts.sessions(), workouts.doneSets(), catalog.exercises, catalog.muscles) { sessions, sets, exercises, muscles ->
        val dates = sessions.filter { it.finishedAt != null }.associate { it.id to it.date }
        val byId = exercises.associateBy { it.id }
        val done = sets.filter { it.sessionId in dates }
        val days = done.groupBy { dates.getValue(it.sessionId) }.map { (date, list) ->
            // У упражнений на время в reps лежат секунды, их не считаем
            val counted = list.filter { byId[it.exerciseId]?.isTimed == false }
            Totals(date, counted.sumOf { it.reps * (it.weightKg ?: 0.0) }, counted.sumOf { it.reps })
        }
        val parents = muscles.associate { it.id to it.parentId }
        fun inGroup(muscle: String, group: String) = generateSequence(muscle) { parents[it] }.any { it == group }
        val recent = done.filter { dates.getValue(it.sessionId) > LocalDate.now().minusDays(28) }
        val load = muscles.filter { it.parentId in setOf("lower", "upper") || it.id == "core" }.map { g ->
            g to recent.count { set -> byId[set.exerciseId]?.primaryMuscles?.any { inGroup(it, g.id) } == true }
        }.sortedByDescending { it.second }
        unlock(dates.values.toList(), days.sumOf { it.tonnage })
        Stats(days, dates.values.toSet(), load)
    }.state(Stats())

    val weights = users.weights().state(emptyList())
    val achievements = users.achievements().state(emptyList())

    private suspend fun unlock(dates: List<LocalDate>, tonnage: Double) {
        val weeks = dates.map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.toSet()
        val fourInRow = weeks.any { w -> (1L..3L).all { w.plusWeeks(it) in weeks } }
        listOf(
            "a_first" to dates.isNotEmpty(), "a_ten" to (dates.size >= 10), "a_fifty" to (dates.size >= 50),
            "a_weeks" to fourInRow, "a_ton" to (tonnage >= 10_000),
        ).filter { it.second }.forEach { users.unlock(Achievement(it.first, System.currentTimeMillis())) }
    }

    fun saveWeight(entry: WeightEntry) = viewModelScope.launch { users.saveWeight(entry) }
}
