@file:OptIn(ExperimentalLayoutApi::class)

package com.homefit.app.presentation.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homefit.app.R
import com.homefit.app.domain.SplitChoice
import com.homefit.app.domain.Workout
import com.homefit.app.domain.model.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
private fun dateText(date: LocalDate) =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]).format(date)

@Composable
private fun WorkoutCard(w: Workout, names: List<Exercise>, startOpen: Boolean, actions: @Composable () -> Unit = {}) {
    var open by rememberSaveable(w.template.id) { mutableStateOf(startOpen) }
    val ru = LocalConfiguration.current.locales[0].language == "ru"
    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { open = !open }) {
        Column(Modifier.padding(16.dp)) {
            Text(dateText(w.template.date) + " · %02d:%02d".format(w.template.time.hour, w.template.time.minute),
                style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.plan_minutes, w.template.durationMin))
            if (w.template.status == WorkoutStatus.SKIPPED) Text(stringResource(R.string.skipped))
            if (open) {
                var section: String? = null
                w.entries.forEach { e ->
                    if (e.note != section) {
                        section = e.note
                        if (e.note.isNotEmpty()) Text(
                            stringResource(if (e.note == "warmup") R.string.warmup else R.string.cooldown),
                            Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall,
                        ) else Spacer(Modifier.height(12.dp))
                    }
                    val x = names.firstOrNull { it.id == e.exerciseId }
                    Text((if (ru) x?.nameRu else x?.nameEn) ?: e.exerciseId, Modifier.padding(top = 8.dp))
                    Text(
                        if (e.reps != null) stringResource(R.string.plan_sets, e.sets, e.reps, e.restSec)
                        else stringResource(R.string.plan_timed, e.sets, e.durationSec ?: 0, e.restSec),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                actions()
            }
        }
    }
}

@Composable
fun TodayScreen(onStart: () -> Unit, onPlan: () -> Unit, onStats: () -> Unit, vm: PlanViewModel = hiltViewModel()) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val names by vm.exercises.collectAsStateWithLifecycle()
    // Дата обновляется при каждом открытии экрана
    val today = remember { LocalDate.now() }
    LaunchedEffect(today) { vm.selected.value = today }
    val items = plan.filter { it.template.date == today && it.template.status != WorkoutStatus.SKIPPED }
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text(stringResource(R.string.tab_today), style = MaterialTheme.typography.headlineLarge)
        Text(dateText(today))
        val monday = today.minusDays(today.dayOfWeek.value - 1L)
        val week = plan.filter { it.template.date in monday..monday.plusDays(6) }
        Text(stringResource(R.string.week_progress, week.count { it.template.status == WorkoutStatus.DONE }, week.size))
        FlowRow {
            TextButton(onStats) { Text(stringResource(R.string.diary)) }
            TextButton(onPlan) { Text(stringResource(R.string.calendar)) }
            TextButton(onStats) { Text(stringResource(R.string.tab_stats)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (items.isEmpty()) Text(stringResource(R.string.rest_day))
            items.forEach { WorkoutCard(it, names, startOpen = true) }
        }
        if (items.any { it.template.status != WorkoutStatus.DONE }) Button(onStart, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.start))
        }
    }
}

@Composable
fun PlanScreen(vm: PlanViewModel = hiltViewModel()) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val names by vm.exercises.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val failed by vm.failed.collectAsStateWithLifecycle()
    var split by rememberSaveable { mutableStateOf(SplitChoice.AUTO) }
    val labels = listOf(R.string.split_auto, R.string.split_full, R.string.split_ul, R.string.split_ppl, R.string.split_circuit)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.tab_plan), style = MaterialTheme.typography.headlineLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SplitChoice.entries.zip(labels).forEach { (value, label) ->
                FilterChip(split == value, { split = value }, label = { Text(stringResource(label)) })
            }
        }
        Button({ vm.generate(split) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.generate)) }
        if (failed) Text(stringResource(R.string.plan_empty), color = MaterialTheme.colorScheme.error)
        Calendar(selected, plan.map { it.template.date }.toSet()) { vm.selected.value = it }
        val week = plan.filter { it.template.date in selected..selected.plusDays(6) }
        if (week.isEmpty()) Text(stringResource(R.string.rest_day))
        week.forEach { w ->
            val t = w.template
            WorkoutCard(w, names, startOpen = false) {
                if (t.status == WorkoutStatus.PLANNED || t.status == WorkoutStatus.MOVED) Row {
                    TextButton({ vm.update(t.copy(status = WorkoutStatus.SKIPPED)) }) { Text(stringResource(R.string.skip)) }
                    TextButton({ vm.update(t.copy(date = t.date.plusDays(1), status = WorkoutStatus.MOVED)) }) {
                        Text(stringResource(R.string.move))
                    }
                }
            }
        }
    }
}

/** Месяц по неделям с понедельника; точка отмечает день с тренировкой. */
@Composable
private fun Calendar(selected: LocalDate, marked: Set<LocalDate>, onSelect: (LocalDate) -> Unit) {
    val first = selected.withDayOfMonth(1)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton({ onSelect(first.minusMonths(1)) }) { Text("‹") }
        Text(dateText(selected), Modifier.weight(1f))
        TextButton({ onSelect(first.plusMonths(1)) }) { Text("›") }
    }
    val cells = List<LocalDate?>(first.dayOfWeek.value - 1) { null } +
        (0 until first.lengthOfMonth()).map { first.plusDays(it.toLong()) }
    cells.chunked(7).forEach { week ->
        Row {
            (week + List(7 - week.size) { null }).forEach { date ->
                Box(
                    Modifier.weight(1f).height(48.dp)
                        .then(if (date != null) Modifier.clickable { onSelect(date) } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (date != null) Text(
                        "${date.dayOfMonth}" + if (date in marked) "\n•" else "",
                        color = if (date == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        style = if (date == selected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
